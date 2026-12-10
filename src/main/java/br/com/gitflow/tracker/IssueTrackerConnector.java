package br.com.gitflow.tracker;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;

public abstract class IssueTrackerConnector {
    protected final String baseUrl;
    protected final String token;
    protected final HttpClient httpClient;
    protected final Gson gson;

    public IssueTrackerConnector(String baseUrl, String token) {
        this.baseUrl = baseUrl.replaceAll("/+$", "");
        this.token = token;
        this.httpClient = HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
        this.gson = new GsonBuilder().setPrettyPrinting().create();
    }

    public abstract boolean startIssue(String issueId);
    public abstract boolean assignIssue(String issueId, String assignee);
    public abstract boolean closeIssue(String issueNumber, String issueId);
    public abstract IssueResponse getIssue(String issueId);
    public String getUserId(String username) {
        return username;
    }
    /**
     * URL-encodes a single path segment or query value (spaces become %20),
     * so values such as issue keys or user names cannot change the request path.
     */
    protected static String encodePathSegment(String value) {
        if (value == null) return "";
        return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
    }

    public String issueToJson(IssueResponse issue) {
        return gson.toJson(issue);
    }
}
