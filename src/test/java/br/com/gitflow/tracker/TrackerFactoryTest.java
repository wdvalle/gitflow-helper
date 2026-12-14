package br.com.gitflow.tracker;

import com.intellij.openapi.project.Project;
import com.intellij.tasks.Comment;
import com.intellij.tasks.CustomTaskState;
import com.intellij.tasks.Task;
import com.intellij.tasks.TaskRepository;
import com.intellij.tasks.TaskRepositoryType;
import com.intellij.tasks.TaskType;
import com.intellij.tasks.config.TaskRepositoryEditor;
import com.intellij.tasks.gitlab.GitlabRepository;
import com.intellij.tasks.gitlab.model.GitlabProject;
import com.intellij.tasks.impl.BaseRepository;
import com.intellij.tasks.redmine.RedmineRepository;
import com.intellij.util.Consumer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.Test;

import javax.swing.Icon;
import java.util.Date;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

public class TrackerFactoryTest {

    @Test
    public void createsJiraConnectorFromBaseRepositoryCredentials() {
        StubBaseRepository repo = new StubBaseRepository("Jira", "https://acme.atlassian.net", "dev@acme.com", "jira-secret");
        Task task = stubTask("https://acme.atlassian.net/browse/PROJ-12", "PROJ-12", null, repo);

        Optional<IssueTrackerConnector> connectorOpt = TrackerFactory.createConnector(repo, task);

        assertTrue(connectorOpt.isPresent());
        assertInstanceOf(JiraConnector.class, connectorOpt.get());
        assertEquals("https://acme.atlassian.net", connectorOpt.get().baseUrl);
        assertEquals("jira-secret", connectorOpt.get().token);
    }

    @Test
    public void createsYouTrackConnectorFromBaseRepositoryCredentials() {
        StubBaseRepository repo = new StubBaseRepository("YouTrack", "https://yt.acme.com/", "user", "perm-token");
        Task task = stubTask("https://yt.acme.com/issue/YT-1", "YT-1", null, repo);

        Optional<IssueTrackerConnector> connectorOpt = TrackerFactory.createConnector(repo, task);

        assertTrue(connectorOpt.isPresent());
        assertInstanceOf(YouTrackConnector.class, connectorOpt.get());
        assertEquals("https://yt.acme.com", connectorOpt.get().baseUrl);
        assertEquals("perm-token", connectorOpt.get().token);
    }

    @Test
    public void createsGitHubConnectorFromBaseRepositoryCredentials() {
        StubBaseRepository repo = new StubBaseRepository("GitHub", "https://github.com", "", "ghp_12345");
        Task task = stubTask("https://github.com/octo/repo/issues/42", "42", null, repo);

        Optional<IssueTrackerConnector> connectorOpt = TrackerFactory.createConnector(repo, task);

        assertTrue(connectorOpt.isPresent());
        assertInstanceOf(GitHubConnector.class, connectorOpt.get());
        assertEquals("ghp_12345", connectorOpt.get().token);
    }

    @Test
    public void createsGitLabConnectorWithNumericProjectIdFromGitlabRepository() {
        StubGitlabRepository repo = new StubGitlabRepository("https://gitlab.com", "glpat-secret");
        GitlabProject project = new GitlabProject() {
            @Override
            public String getName() {
                return "demo";
            }

            @Override
            public String getWebUrl() {
                return "https://gitlab.com/acme/demo";
            }
        };
        project.setId(777);
        repo.setCurrentProject(project);

        Task task = stubTask("https://gitlab.com/acme/demo/issues/15", "15", "demo", repo);

        Optional<IssueTrackerConnector> connectorOpt = TrackerFactory.createConnector(repo, task);

        assertTrue(connectorOpt.isPresent());
        GitLabConnector connector = assertInstanceOf(GitLabConnector.class, connectorOpt.get());
        assertEquals("777", connector.getProjectId());
        assertEquals("glpat-secret", connector.token);
    }

    @Test
    public void createsRedmineConnectorWithBasicAuthWhenHttpAuthEnabled() {
        StubRedmineRepository repo = new StubRedmineRepository("https://redmine.acme.com", "alice", "secret", "", true);
        Task task = stubTask("https://redmine.acme.com/issues/99", "99", null, repo);

        Optional<IssueTrackerConnector> connectorOpt = TrackerFactory.createConnector(repo, task);

        assertTrue(connectorOpt.isPresent());
        RedmineConnector connector = assertInstanceOf(RedmineConnector.class, connectorOpt.get());
        assertFalse(connector.isUsingApiKey());
        assertNull(connector.token);
    }

    @Test
    public void createsRedmineConnectorWithApiKeyWhenHttpAuthDisabled() {
        StubRedmineRepository repo = new StubRedmineRepository("https://redmine.acme.com", "", "", "redmine-api-key-123", false);
        Task task = stubTask("https://redmine.acme.com/issues/99", "99", null, repo);

        Optional<IssueTrackerConnector> connectorOpt = TrackerFactory.createConnector(repo, task);

        assertTrue(connectorOpt.isPresent());
        RedmineConnector connector = assertInstanceOf(RedmineConnector.class, connectorOpt.get());
        assertTrue(connector.isUsingApiKey());
        assertEquals("redmine-api-key-123", connector.token);
    }

    @Test
    public void handlesNullCredentialsGracefullyWithoutThrowing() {
        StubBaseRepository repo = new StubBaseRepository("YouTrack", "https://yt.acme.com", null, null);
        Task task = stubTask("https://yt.acme.com/issue/YT-9", "YT-9", null, repo);

        Optional<IssueTrackerConnector> connectorOpt = TrackerFactory.createConnector(repo, task);

        assertTrue(connectorOpt.isPresent());
        assertEquals("", connectorOpt.get().token);
    }

    @Test
    public void handlesCustomNonBaseRepositorySafely() {
        NonBaseTaskRepository repo = new NonBaseTaskRepository("YouTrack", "https://yt.acme.com");
        Task task = stubTask("https://yt.acme.com/issue/YT-9", "YT-9", null, repo);

        Optional<IssueTrackerConnector> connectorOpt = TrackerFactory.createConnector(repo, task);

        assertTrue(connectorOpt.isPresent());
        assertEquals("", connectorOpt.get().token);
    }

    @Test
    public void returnsEmptyForUnsupportedRepositoryType() {
        StubBaseRepository repo = new StubBaseRepository("Bugzilla", "https://bugs.acme.com", "u", "p");
        Task task = stubTask("https://bugs.acme.com/show_bug.cgi?id=1", "1", null, repo);

        assertTrue(TrackerFactory.createConnector(repo, task).isEmpty());
    }

    // -------------------------------------------------------------------------
    // Test stubs
    // -------------------------------------------------------------------------

    private static TaskRepositoryType<TaskRepository> stubType(String name) {
        return new TaskRepositoryType<>() {
            @Override
            public @NotNull String getName() {
                return name;
            }

            @Override
            public @NotNull Icon getIcon() {
                throw new UnsupportedOperationException();
            }

            @Override
            public @NotNull TaskRepositoryEditor createEditor(TaskRepository repository, Project project, Consumer<? super TaskRepository> changeListener) {
                throw new UnsupportedOperationException();
            }

            @Override
            public @NotNull TaskRepository createRepository() {
                throw new UnsupportedOperationException();
            }

            @Override
            public Class<TaskRepository> getRepositoryClass() {
                return TaskRepository.class;
            }
        };
    }

    private static class StubBaseRepository extends BaseRepository {
        StubBaseRepository(String typeName, String url, String username, String password) {
            super(stubType(typeName));
            this.myPasswordLoaded = true; // bypass PasswordSafe in unit tests
            setUrl(url);
            setUsername(username);
            setPassword(password);
        }

        @Override
        public @Nullable Task findTask(@NotNull String id) {
            return null;
        }

        @Override
        public @NotNull BaseRepository clone() {
            return this;
        }
    }

    private static class StubRedmineRepository extends RedmineRepository {
        StubRedmineRepository(String url, String username, String password, String apiKey, boolean useHttpAuth) {
            super();
            setRepositoryType(stubType("Redmine"));
            this.myPasswordLoaded = true; // bypass PasswordSafe in unit tests
            setUrl(url);
            setUsername(username);
            setPassword(password);
            setAPIKey(apiKey);
            setUseHttpAuthentication(useHttpAuth);
        }
    }

    private static class StubGitlabRepository extends GitlabRepository {
        StubGitlabRepository(String url, String token) {
            super(stubType("GitLab"));
            this.myPasswordLoaded = true; // bypass PasswordSafe in unit tests
            setUrl(url);
            setPassword(token);
        }
    }

    private static class NonBaseTaskRepository extends TaskRepository {
        NonBaseTaskRepository(String typeName, String url) {
            super(stubType(typeName));
            setUrl(url);
        }

        @Override
        public void setPreferredOpenTaskState(@Nullable CustomTaskState state) {
        }

        @Override
        public @Nullable CustomTaskState getPreferredOpenTaskState() {
            return null;
        }

        @Override
        public void setPreferredCloseTaskState(@Nullable CustomTaskState state) {
        }

        @Override
        public @Nullable CustomTaskState getPreferredCloseTaskState() {
            return null;
        }

        @Override
        public @Nullable Task findTask(@NotNull String id) {
            return null;
        }

        @Override
        public @NotNull TaskRepository clone() {
            return this;
        }

        @Override
        public @Nullable String extractId(@NotNull String taskName) {
            return null;
        }
    }

    static Task stubTask(String issueUrl, String id, String projectName, TaskRepository repository) {
        return new Task() {
            @Override
            public @NotNull String getId() {
                return id;
            }

            @Override
            public @NotNull String getSummary() {
                return "Test task";
            }

            @Override
            public @Nullable String getDescription() {
                return null;
            }

            @Override
            public Comment @NotNull [] getComments() {
                return Comment.EMPTY_ARRAY;
            }

            @Override
            public @NotNull Icon getIcon() {
                throw new UnsupportedOperationException();
            }

            @Override
            public @NotNull TaskType getType() {
                return TaskType.OTHER;
            }

            @Override
            public @Nullable Date getUpdated() {
                return null;
            }

            @Override
            public @Nullable Date getCreated() {
                return null;
            }

            @Override
            public boolean isClosed() {
                return false;
            }

            @Override
            public boolean isIssue() {
                return true;
            }

            @Override
            public @Nullable String getIssueUrl() {
                return issueUrl;
            }

            @Override
            public @Nullable String getProject() {
                return projectName;
            }

            @Override
            public @Nullable TaskRepository getRepository() {
                return repository;
            }
        };
    }
}
