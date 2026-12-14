package br.com.gitflow.tracker;

import com.intellij.tasks.Task;
import com.intellij.tasks.gitlab.GitlabRepository;
import com.intellij.tasks.gitlab.model.GitlabProject;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

public class GitLabConnectorTest {

    private HttpServer server;
    private String baseUrl;
    private final AtomicReference<String> lastRawPath = new AtomicReference<>();
    private final AtomicReference<String> lastTokenHeader = new AtomicReference<>();

    @BeforeEach
    public void setUp() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            lastRawPath.set(exchange.getRequestURI().getRawPath());
            lastTokenHeader.set(exchange.getRequestHeaders().getFirst("PRIVATE-TOKEN"));

            String body = "GET".equals(exchange.getRequestMethod())
                    ? "{\"iid\":12,\"title\":\"GitLab task\",\"description\":\"Desc\",\"web_url\":\"https://gitlab.com/org/repo/-/issues/12\",\"created_at\":\"2026-01-01\",\"state\":\"opened\"}"
                    : "{}";
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, bytes.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(bytes);
            }
        });
        server.start();
        baseUrl = "http://127.0.0.1:" + server.getAddress().getPort();
    }

    @AfterEach
    public void tearDown() {
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    public void extractsNumericProjectIdFromCurrentProjectWhenWebUrlMatches() {
        GitlabRepository repo = new GitlabRepository();
        repo.setUrl("https://gitlab.com");
        GitlabProject project = stubProject(1234, "my-app", "https://gitlab.com/acme/my-app");
        repo.setCurrentProject(project);

        Task task = TrackerFactoryTest.stubTask("https://gitlab.com/acme/my-app/issues/9", "9", "my-app", repo);

        assertEquals("1234", GitLabConnector.extractGitLabProjectId(task, repo));
    }

    @Test
    public void extractsNamespacePathFromUrlWhenCurrentProjectIsUnspecified() {
        GitlabRepository repo = new GitlabRepository();
        repo.setUrl("https://gitlab.com");
        repo.setCurrentProject(GitlabRepository.UNSPECIFIED_PROJECT);

        Task task = TrackerFactoryTest.stubTask("https://gitlab.com/acme/sub-team/my-app/-/issues/42", "42", "my-app", repo);

        assertEquals("acme/sub-team/my-app", GitLabConnector.extractGitLabProjectId(task, repo));
    }

    @Test
    public void avoidsWrongCurrentProjectWhenIssueBelongsToDifferentProjectOnSameHost() {
        GitlabRepository repo = new GitlabRepository();
        repo.setUrl("https://gitlab.com");
        repo.setCurrentProject(stubProject(10, "project-a", "https://gitlab.com/acme/project-a"));

        Task task = TrackerFactoryTest.stubTask("https://gitlab.com/acme/project-b/-/issues/7", "7", "project-b", repo);

        assertEquals("acme/project-b", GitLabConnector.extractGitLabProjectId(task, repo));
    }

    @Test
    public void stripsSubPathForSelfHostedGitLabServer() {
        GitlabRepository repo = new GitlabRepository();
        repo.setUrl("https://git.company.com/gitlab");
        repo.setCurrentProject(GitlabRepository.UNSPECIFIED_PROJECT);

        Task task = TrackerFactoryTest.stubTask("https://git.company.com/gitlab/eng/core/-/issues/88", "88", "core", repo);

        assertEquals("eng/core", GitLabConnector.extractGitLabProjectId(task, repo));
    }

    @Test
    public void fallsBackToDiscoveredProjectsWhenIssueUrlIsMissing() {
        GitlabRepository repo = new GitlabRepository();
        repo.setUrl("https://gitlab.com");
        repo.setCurrentProject(GitlabRepository.UNSPECIFIED_PROJECT);
        repo.setProjects(List.of(
                stubProject(101, "alpha", "https://gitlab.com/acme/alpha"),
                stubProject(202, "beta", "https://gitlab.com/acme/beta")
        ));

        Task task = TrackerFactoryTest.stubTask(null, "12", "beta", repo);

        assertEquals("202", GitLabConnector.extractGitLabProjectId(task, repo));
    }

    @Test
    public void urlEncodesNamespaceProjectIdInApiRequestsAndPreservesNumericId() {
        GitLabConnector pathConnector = new GitLabConnector(baseUrl, "acme/sub-team/my-app", "glpat-1");
        assertTrue(pathConnector.startIssue("12"));
        assertEquals("/api/v4/projects/acme%2Fsub-team%2Fmy-app/issues/12", lastRawPath.get());
        assertEquals("glpat-1", lastTokenHeader.get());

        IssueResponse issue = pathConnector.getIssue("12");
        assertNotNull(issue);
        assertEquals("/api/v4/projects/acme%2Fsub-team%2Fmy-app/issues/12", lastRawPath.get());

        GitLabConnector numericConnector = new GitLabConnector(baseUrl, "1234", "glpat-2");
        assertTrue(numericConnector.closeIssue("12", "999"));
        assertEquals("/api/v4/projects/1234/issues/12", lastRawPath.get());
        assertEquals("glpat-2", lastTokenHeader.get());
    }

    private static GitlabProject stubProject(int id, String name, String webUrl) {
        GitlabProject project = new GitlabProject() {
            @Override
            public String getName() {
                return name;
            }

            @Override
            public String getWebUrl() {
                return webUrl;
            }
        };
        project.setId(id);
        return project;
    }
}
