package br.com.gitflow.tracker;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.intellij.tasks.Task;
import com.intellij.tasks.TaskRepository;
import com.intellij.tasks.gitlab.GitlabRepository;
import com.intellij.tasks.gitlab.model.GitlabProject;
import java.net.URI;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;

public class GitLabConnector extends IssueTrackerConnector {
    private final String projectId;

    public GitLabConnector(String baseUrl, String projectId, String token) {
        super(baseUrl, token);
        this.projectId = projectId;
    }

    String getProjectId() {
        return projectId;
    }

    private String encodedProjectId() {
        return encodePathSegment(this.projectId);
    }

    @Override
    public boolean startIssue(String issueId) {
        return putRequest("/api/v4/projects/" + encodedProjectId() + "/issues/" + encodePathSegment(issueId), "{\"add_labels\":\"Doing\"}");
    }

    @Override
    public boolean assignIssue(String issueId, String username) {
        String userId = getUserId(username);
        if (userId == null || !userId.matches("\\d+")) return false;
        JsonArray ids = new JsonArray();
        ids.add(Long.parseLong(userId));
        JsonObject body = new JsonObject();
        body.add("assignee_ids", ids);
        return putRequest("/api/v4/projects/" + encodedProjectId() + "/issues/" + encodePathSegment(issueId), gson.toJson(body));
    }

    @Override
    public boolean closeIssue(String issueNumber, String issueId) {
        return putRequest("/api/v4/projects/" + encodedProjectId() + "/issues/" + encodePathSegment(issueNumber), "{\"state_event\":\"close\", \"remove_labels\":\"Doing\"}");
    }

    @Override
    public String getUserId(String username) {
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(this.baseUrl + "/api/v4/users?username=" + encodePathSegment(username)))
                    .header("PRIVATE-TOKEN", this.token)
                    .GET()
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) return null;

            JsonElement jsonElement = JsonParser.parseString(response.body());
            if (jsonElement.isJsonArray() && !jsonElement.getAsJsonArray().isEmpty()) {
                return jsonElement.getAsJsonArray().get(0).getAsJsonObject().get("id").getAsString();
            }
        } catch (Exception e) {
            return null;
        }
        return null;
    }

    @Override
    public IssueResponse getIssue(String issueId) {
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(this.baseUrl + "/api/v4/projects/" + encodedProjectId() + "/issues/" + encodePathSegment(issueId)))
                    .header("PRIVATE-TOKEN", this.token)
                    .GET()
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) return null;

            JsonObject root = JsonParser.parseString(response.body()).getAsJsonObject();
            String id = root.get("iid").getAsString();
            String title = root.get("title").getAsString();
            String desc = root.has("description") && !root.get("description").isJsonNull() ? root.get("description").getAsString() : "";
            String url = root.get("web_url").getAsString();
            String createdAt = root.get("created_at").getAsString();
            String state = root.get("state").getAsString();

            List<String> assignees = new ArrayList<>();
            if (root.has("assignees") && !root.get("assignees").isJsonNull()) {
                for (JsonElement el : root.getAsJsonArray("assignees")) {
                    assignees.add(el.getAsJsonObject().get("username").getAsString());
                }
            }
            return new IssueResponse(id, title, desc, assignees, url, createdAt, state);
        } catch (Exception e) {
            return null;
        }
    }

    private boolean putRequest(String path, String jsonBody) {
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(this.baseUrl + path))
                    .header("PRIVATE-TOKEN", this.token)
                    .header("Content-Type", "application/json")
                    .PUT(HttpRequest.BodyPublishers.ofString(jsonBody))
                    .build();
            var httpCode = httpClient.send(request, HttpResponse.BodyHandlers.ofString()).statusCode();
            return httpCode == 200;
        } catch (Exception e) {
            return false;
        }
    }

    public static String extractGitLabProjectId(Task task) {
        return extractGitLabProjectId(task, task != null ? task.getRepository() : null);
    }

    public static String extractGitLabProjectId(Task task, TaskRepository repository) {
        if (task == null) return "";
        try {
            TaskRepository effectiveRepo = repository != null ? repository : task.getRepository();
            String taskUrl = task.getIssueUrl();

            // 1. Official GitlabRepository API: use currentProject numeric ID when it unambiguously matches
            GitlabProject currentProject = null;
            if (effectiveRepo instanceof GitlabRepository gitlabRepo) {
                currentProject = gitlabRepo.getCurrentProject();
                if (isConcreteProject(currentProject)) {
                    String projectWebUrl = currentProject.getWebUrl();
                    if (taskUrl == null || taskUrl.isBlank() || matchesProjectWebUrl(taskUrl, projectWebUrl)) {
                        return String.valueOf(currentProject.getId());
                    }
                }
            }

            // 2. Extract "namespace/project" from the issue URL (encoded automatically in API requests)
            String pathFromUrl = extractProjectPathFromUrl(taskUrl, effectiveRepo != null ? effectiveRepo.getUrl() : null);
            if (!pathFromUrl.isEmpty()) {
                return pathFromUrl;
            }

            // 3. Fallback to GitlabRepository metadata when the issue URL is missing or non-standard
            if (effectiveRepo instanceof GitlabRepository gitlabRepo) {
                if (isConcreteProject(currentProject)) {
                    return String.valueOf(currentProject.getId());
                }
                List<GitlabProject> projects = gitlabRepo.getProjects();
                String byUrl = findProjectIdByUrl(projects, taskUrl);
                if (byUrl != null) {
                    return byUrl;
                }
                String byName = findProjectIdByName(projects, task.getProject());
                if (byName != null) {
                    return byName;
                }
            }

            return "";
        } catch (Exception e) {
            return "";
        }
    }

    private static boolean isConcreteProject(GitlabProject project) {
        return project != null
                && project != GitlabRepository.UNSPECIFIED_PROJECT
                && project.getId() > 0;
    }

    private static boolean matchesProjectWebUrl(String issueUrl, String projectWebUrl) {
        if (issueUrl == null || projectWebUrl == null || projectWebUrl.isBlank()) {
            return false;
        }
        String normalizedProjectUrl = stripTrailingSlashes(projectWebUrl);
        return issueUrl.startsWith(normalizedProjectUrl + "/");
    }

    private static String findProjectIdByUrl(List<GitlabProject> projects, String issueUrl) {
        if (projects == null || issueUrl == null || issueUrl.isBlank()) {
            return null;
        }
        for (GitlabProject project : projects) {
            if (isConcreteProject(project) && matchesProjectWebUrl(issueUrl, project.getWebUrl())) {
                return String.valueOf(project.getId());
            }
        }
        return null;
    }

    private static String findProjectIdByName(List<GitlabProject> projects, String projectName) {
        if (projects == null || projectName == null || projectName.isBlank()) {
            return null;
        }
        String matchedId = null;
        for (GitlabProject project : projects) {
            if (isConcreteProject(project) && projectName.equals(project.getName())) {
                if (matchedId != null) {
                    return null; // ambiguous name across multiple groups
                }
                matchedId = String.valueOf(project.getId());
            }
        }
        return matchedId;
    }

    static String extractProjectPathFromUrl(String issueUrl, String serverUrl) {
        if (issueUrl == null || issueUrl.isBlank()) return "";
        try {
            URI issueUri = new URI(issueUrl);
            String path = issueUri.getPath();
            if (path == null || path.isBlank()) return "";

            // Strip optional sub-path prefix for self-hosted GitLab instances (e.g., https://host/gitlab)
            if (serverUrl != null && !serverUrl.isBlank()) {
                try {
                    String basePath = stripTrailingSlashes(new URI(serverUrl).getPath());
                    if (!basePath.isEmpty() && path.startsWith(basePath + "/")) {
                        path = path.substring(basePath.length());
                    }
                } catch (Exception ignored) {
                }
            }

            if (path.contains("/-/issues/")) {
                path = path.substring(0, path.indexOf("/-/issues/"));
            } else if (path.contains("/issues/")) {
                path = path.substring(0, path.indexOf("/issues/"));
            } else {
                return "";
            }

            while (path.startsWith("/")) {
                path = path.substring(1);
            }
            return stripTrailingSlashes(path);
        } catch (Exception e) {
            return "";
        }
    }

    private static String stripTrailingSlashes(String value) {
        if (value == null) return "";
        int end = value.length();
        while (end > 0 && value.charAt(end - 1) == '/') {
            end--;
        }
        return value.substring(0, end);
    }
}
