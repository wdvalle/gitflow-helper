package br.com.gitflow.tracker;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

public class RedmineConnectorTest {

    private HttpServer server;
    private String baseUrl;
    private final AtomicReference<String> lastAuthHeader = new AtomicReference<>();
    private final AtomicReference<String> lastApiKeyHeader = new AtomicReference<>();
    private final AtomicReference<String> lastMethod = new AtomicReference<>();
    private final AtomicReference<String> lastPath = new AtomicReference<>();

    @BeforeEach
    public void setUp() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            lastAuthHeader.set(exchange.getRequestHeaders().getFirst("Authorization"));
            lastApiKeyHeader.set(exchange.getRequestHeaders().getFirst("X-Redmine-API-Key"));
            lastMethod.set(exchange.getRequestMethod());
            lastPath.set(exchange.getRequestURI().toString());

            String responseBody;
            if (exchange.getRequestURI().getPath().startsWith("/users.json")) {
                responseBody = "{\"users\":[{\"id\":55}]}";
            } else if ("GET".equals(exchange.getRequestMethod())) {
                responseBody = "{\"issue\":{\"id\":101,\"subject\":\"Fix bug\",\"description\":\"Details\",\"created_on\":\"2026-01-01\",\"status\":{\"name\":\"In Progress\"}}}";
            } else {
                responseBody = "";
            }
            byte[] bytes = responseBody.getBytes(StandardCharsets.UTF_8);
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
    public void basicAuthSendsAuthorizationHeaderAndNotApiKey() {
        RedmineConnector connector = new RedmineConnector(baseUrl, "alice", "s3cr3t");

        assertTrue(connector.startIssue("101"));
        String expected = "Basic " + Base64.getEncoder().encodeToString("alice:s3cr3t".getBytes(StandardCharsets.UTF_8));
        assertEquals("PUT", lastMethod.get());
        assertEquals("/issues/101.json", lastPath.get());
        assertEquals(expected, lastAuthHeader.get());
        assertNull(lastApiKeyHeader.get());

        IssueResponse issue = connector.getIssue("101");
        assertNotNull(issue);
        assertEquals("101", issue.getId());
        assertEquals(expected, lastAuthHeader.get());
        assertNull(lastApiKeyHeader.get());
    }

    @Test
    public void apiKeySendsRedmineApiKeyHeaderAndNotBasicAuth() {
        RedmineConnector connector = RedmineConnector.withApiKey(baseUrl, "my-redmine-api-key");

        assertTrue(connector.startIssue("101"));
        assertEquals("PUT", lastMethod.get());
        assertEquals("/issues/101.json", lastPath.get());
        assertEquals("my-redmine-api-key", lastApiKeyHeader.get());
        assertNull(lastAuthHeader.get());

        assertEquals("55", connector.getUserId("alice"));
        assertEquals("GET", lastMethod.get());
        assertEquals("my-redmine-api-key", lastApiKeyHeader.get());
        assertNull(lastAuthHeader.get());

        IssueResponse issue = connector.getIssue("101");
        assertNotNull(issue);
        assertEquals("Fix bug", issue.getTitle());
        assertEquals("my-redmine-api-key", lastApiKeyHeader.get());
        assertNull(lastAuthHeader.get());
    }
}
