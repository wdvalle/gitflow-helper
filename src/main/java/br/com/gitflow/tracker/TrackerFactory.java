package br.com.gitflow.tracker;

import com.intellij.openapi.project.Project;
import com.intellij.openapi.util.text.StringUtil;
import com.intellij.tasks.Task;
import com.intellij.tasks.TaskManager;
import com.intellij.tasks.TaskRepository;
import com.intellij.tasks.impl.BaseRepository;
import com.intellij.tasks.redmine.RedmineRepository;

import java.util.Optional;

public class TrackerFactory {

    public static Optional<IssueTrackerConnector> getConnector(Project project, Task task) {
        TaskManager taskManager = TaskManager.getManager(project);
        TaskRepository[] repositories = taskManager.getAllRepositories();

        for (TaskRepository repository : repositories) {
            if (isTaskFromRepository(task, repository)) {
                Optional<IssueTrackerConnector> connector = createConnector(repository, task);
                if (connector.isPresent()) {
                    return connector;
                }
            }
        }
        return Optional.empty();
    }

    static Optional<IssueTrackerConnector> createConnector(TaskRepository repository, Task task) {
        if (repository == null || task == null || repository.getRepositoryType() == null) {
            return Optional.empty();
        }

        String url = repository.getUrl();
        String username = "";
        String token = "";
        if (repository instanceof BaseRepository baseRepo) {
            username = StringUtil.notNullize(baseRepo.getUsername());
            token = StringUtil.notNullize(baseRepo.getPassword());
        }

        String typeName = repository.getRepositoryType().getName();
        if (typeName == null) {
            return Optional.empty();
        }

        try {
            if (typeName.equalsIgnoreCase("GitLab")) {
                // In IntelliJ's GitLab, the URL usually points to the root.
                // The project ID may be embedded or need to be extracted from the task URL.
                String projectId = GitLabConnector.extractGitLabProjectId(task, repository);
                return Optional.of(new GitLabConnector(url, projectId, token));

            } else if (typeName.equalsIgnoreCase("GitHub")) {
                // We need to convert the repository URL (e.g., https://github.com/owner/repo)
                // to the "owner/repo" format
                String repoName = GitHubConnector.extractGitHubRepo(task.getIssueUrl());
                return Optional.of(new GitHubConnector(repoName, token));

            } else if (typeName.equalsIgnoreCase("Redmine")) {
                if (repository instanceof RedmineRepository redmineRepo && !redmineRepo.isUseHttpAuthentication()) {
                    String apiKey = StringUtil.notNullize(redmineRepo.getAPIKey());
                    return Optional.of(RedmineConnector.withApiKey(url, apiKey));
                }
                return Optional.of(new RedmineConnector(url, username, token));

            } else if (typeName.equalsIgnoreCase("Jira")) {
                // Jira requires email (username) + token
                return Optional.of(new JiraConnector(url, username, token));

            } else if (typeName.equalsIgnoreCase("YouTrack")) {
                return Optional.of(new YouTrackConnector(url, token));
            }
        } catch (Exception e) {
            // Silent log or specific plugin handling if extraction fails
            return Optional.empty();
        }

        return Optional.empty();
    }

    private static boolean isTaskFromRepository(Task task, TaskRepository repository) {
        String issueUrl = task.getIssueUrl();
        if (issueUrl == null) return false;
        String repoUrl = repository.getUrl();
        if (repoUrl == null) return false;

        String normalizedIssueUrl = issueUrl.endsWith("/") ? issueUrl.substring(0, issueUrl.length() - 1) : issueUrl;
        String normalizedRepoUrl = repoUrl.endsWith("/") ? repoUrl.substring(0, repoUrl.length() - 1) : repoUrl;

        return normalizedIssueUrl.startsWith(normalizedRepoUrl);
    }
}