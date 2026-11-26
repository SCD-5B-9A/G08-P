package com.bugtrack.integration.github;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.bugtrack.domain.model.ExternalComment;
import com.bugtrack.domain.model.ExternalIssue;
import com.bugtrack.integration.gateway.GatewayException;
import com.bugtrack.integration.gateway.RepositoryRef;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Tests the GitHub adapter against a local fake server, so no network or real token is needed.
 */
class GitHubRestAdapterTest {

    private static final String TOKEN = "ghp_secret_token_value";

    private record Seen(String method, String path, String query, String body,
                        String authorization, String accept) {
    }

    private record Reply(int status, String body, Map<String, String> headers) {
    }

    private final List<Seen> seen = new CopyOnWriteArrayList<>();
    private final Queue<Reply> replies = new ConcurrentLinkedQueue<>();
    private final RepositoryRef repo = new RepositoryRef("octo", "hello", TOKEN);
    private HttpServer server;
    private GitHubRestAdapter adapter;

    @BeforeEach
    void setUp() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            seen.add(new Seen(exchange.getRequestMethod(), exchange.getRequestURI().getRawPath(),
                    exchange.getRequestURI().getRawQuery(), body,
                    exchange.getRequestHeaders().getFirst("Authorization"),
                    exchange.getRequestHeaders().getFirst("Accept")));
            Reply reply = replies.poll();
            if (reply == null) {
                reply = new Reply(500, "{\"message\":\"no reply queued\"}", Map.of());
            }
            byte[] bytes = reply.body().getBytes(StandardCharsets.UTF_8);
            reply.headers().forEach((key, value) -> exchange.getResponseHeaders().add(key, value));
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(reply.status(), bytes.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(bytes);
            }
        });
        server.start();
        adapter = new GitHubRestAdapter(
                HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build(),
                "http://127.0.0.1:" + server.getAddress().getPort());
    }

    @AfterEach
    void tearDown() {
        server.stop(0);
    }

    private void reply(int status, String body) {
        replies.add(new Reply(status, body, Map.of()));
    }

    private static String issueJson(int number, String state, boolean pullRequest) {
        return "{\"number\":" + number + ",\"title\":\"Issue " + number + "\",\"body\":\"Body\","
                + "\"html_url\":\"https://github.com/octo/hello/issues/" + number + "\","
                + "\"state\":\"" + state + "\",\"labels\":[{\"name\":\"bug\"},{\"name\":\"critical\"}],"
                + "\"updated_at\":\"2026-11-20T10:15:30Z\""
                + (pullRequest ? ",\"pull_request\":{}" : "") + "}";
    }

    private GatewayException failureFor(int status, Map<String, String> headers) {
        replies.add(new Reply(status, "{\"message\":\"Nope\"}", headers));
        return assertThrows(GatewayException.class, () -> adapter.listIssues(repo, null));
    }

    @Test
    void listIssuesMapsFieldsAndFlagsPullRequests() {
        reply(200, "[" + issueJson(5, "open", false) + "," + issueJson(6, "closed", true) + "]");

        List<ExternalIssue> issues = adapter.listIssues(repo, null);

        assertEquals(2, issues.size());
        ExternalIssue issue = issues.get(0);
        assertEquals(5, issue.number());
        assertEquals("Issue 5", issue.title());
        assertEquals("Body", issue.body());
        assertEquals("https://github.com/octo/hello/issues/5", issue.url());
        assertEquals(List.of("bug", "critical"), issue.labels());
        assertTrue(issue.open());
        assertFalse(issue.pullRequest());
        assertEquals(Instant.parse("2026-11-20T10:15:30Z"), issue.updatedAt());
        assertTrue(issues.get(1).pullRequest());
        assertFalse(issues.get(1).open());

        Seen request = seen.get(0);
        assertEquals("GET", request.method());
        assertEquals("/repos/octo/hello/issues", request.path());
        assertTrue(request.query().contains("state=all"));
        assertTrue(request.query().contains("per_page=100"));
        assertTrue(request.query().contains("page=1"));
        assertEquals("Bearer " + TOKEN, request.authorization());
        assertEquals("application/vnd.github+json", request.accept());
    }

    @Test
    void listIssuesFollowsPagination() {
        StringBuilder first = new StringBuilder("[");
        for (int i = 1; i <= GitHubRestAdapter.PAGE_SIZE; i++) {
            if (i > 1) {
                first.append(',');
            }
            first.append(issueJson(i, "open", false));
        }
        first.append(']');
        reply(200, first.toString());
        reply(200, "[" + issueJson(101, "open", false) + "]");

        List<ExternalIssue> issues = adapter.listIssues(repo, null);

        assertEquals(101, issues.size());
        assertEquals(2, seen.size());
        assertTrue(seen.get(0).query().contains("page=1"));
        assertTrue(seen.get(1).query().contains("page=2"));
    }

    @Test
    void listIssuesSendsTheSinceTime() {
        reply(200, "[]");

        adapter.listIssues(repo, Instant.parse("2026-01-01T00:00:00Z"));

        assertTrue(seen.get(0).query().contains("since=2026-01-01T00%3A00%3A00Z"));
    }

    @Test
    void listCommentsMapsFieldsAndNamesMissingAuthorsGhost() {
        reply(200, "[{\"id\":9001,\"user\":{\"login\":\"octocat\"},\"body\":\"Hi\","
                + "\"created_at\":\"2026-11-21T08:00:00Z\"},"
                + "{\"id\":9002,\"user\":null,\"body\":\"Anon\",\"created_at\":\"2026-11-21T09:00:00Z\"}]");

        List<ExternalComment> comments = adapter.listComments(repo, 5, null);

        assertEquals(2, comments.size());
        assertEquals(9001L, comments.get(0).id());
        assertEquals("octocat", comments.get(0).author());
        assertEquals("Hi", comments.get(0).body());
        assertEquals("ghost", comments.get(1).author());
        assertEquals("/repos/octo/hello/issues/5/comments", seen.get(0).path());
    }

    @Test
    void createIssuePostsTheIssueAndReadsTheAnswer() {
        reply(201, issueJson(12, "open", false));

        ExternalIssue created = adapter.createIssue(repo, "Crash", "It crashes",
                List.of("bugtrack", "severity:major"));

        assertEquals(12, created.number());
        Seen request = seen.get(0);
        assertEquals("POST", request.method());
        assertEquals("/repos/octo/hello/issues", request.path());
        JsonObject sent = JsonParser.parseString(request.body()).getAsJsonObject();
        assertEquals("Crash", sent.get("title").getAsString());
        assertEquals("It crashes", sent.get("body").getAsString());
        assertEquals(2, sent.getAsJsonArray("labels").size());
    }

    @Test
    void setIssueOpenPatchesTheState() {
        reply(200, issueJson(5, "closed", false));
        reply(200, issueJson(5, "open", false));

        adapter.setIssueOpen(repo, 5, false);
        adapter.setIssueOpen(repo, 5, true);

        assertEquals("PATCH", seen.get(0).method());
        assertEquals("/repos/octo/hello/issues/5", seen.get(0).path());
        assertEquals("closed", JsonParser.parseString(seen.get(0).body())
                .getAsJsonObject().get("state").getAsString());
        assertEquals("open", JsonParser.parseString(seen.get(1).body())
                .getAsJsonObject().get("state").getAsString());
    }

    @Test
    void setLabelsReplacesTheLabels() {
        reply(200, "[]");

        adapter.setLabels(repo, 5, List.of("bugtrack", "status:resolved"));

        assertEquals("PUT", seen.get(0).method());
        assertEquals("/repos/octo/hello/issues/5/labels", seen.get(0).path());
        assertEquals(2, JsonParser.parseString(seen.get(0).body())
                .getAsJsonObject().getAsJsonArray("labels").size());
    }

    @Test
    void addCommentPostsTheBodyAndReturnsTheGitHubId() {
        reply(201, "{\"id\":777,\"user\":{\"login\":\"bot\"},\"body\":\"Hello\","
                + "\"created_at\":\"2026-11-22T10:00:00Z\"}");

        ExternalComment comment = adapter.addComment(repo, 5, "Hello");

        assertEquals(777L, comment.id());
        assertEquals("POST", seen.get(0).method());
        assertEquals("/repos/octo/hello/issues/5/comments", seen.get(0).path());
        assertEquals("Hello", JsonParser.parseString(seen.get(0).body())
                .getAsJsonObject().get("body").getAsString());
    }

    @Test
    void serverErrorsAreRetryable() {
        assertTrue(failureFor(500, Map.of()).isRetryable());
        assertTrue(failureFor(503, Map.of()).isRetryable());
    }

    @Test
    void rateLimitingIsRetryable() {
        assertTrue(failureFor(429, Map.of()).isRetryable());
        assertTrue(failureFor(403, Map.of("X-RateLimit-Remaining", "0")).isRetryable());
        assertTrue(failureFor(403, Map.of("Retry-After", "30")).isRetryable());
    }

    @Test
    void clientErrorsAreNotRetryable() {
        assertFalse(failureFor(401, Map.of()).isRetryable());
        assertFalse(failureFor(403, Map.of()).isRetryable());
        assertFalse(failureFor(404, Map.of()).isRetryable());
        assertFalse(failureFor(422, Map.of()).isRetryable());
    }

    @Test
    void errorMessagesNeverContainTheToken() {
        GatewayException error = failureFor(401, Map.of());

        assertTrue(error.getMessage().contains("401"));
        assertTrue(error.getMessage().contains("octo/hello"));
        assertFalse(error.getMessage().contains(TOKEN));
    }

    @Test
    void unreadableAnswersAreNotRetryable() {
        reply(200, "this is not json");
        assertFalse(assertThrows(GatewayException.class, () -> adapter.listIssues(repo, null)).isRetryable());

        reply(200, "{}");
        assertFalse(assertThrows(GatewayException.class, () -> adapter.listIssues(repo, null)).isRetryable());

        reply(200, "[{\"title\":\"no number\"}]");
        assertFalse(assertThrows(GatewayException.class, () -> adapter.listIssues(repo, null)).isRetryable());
    }

    @Test
    void anUnreachableServerIsRetryable() {
        GitHubRestAdapter offline = new GitHubRestAdapter(HttpClient.newHttpClient(), "http://127.0.0.1:1");

        GatewayException error = assertThrows(GatewayException.class, () -> offline.listIssues(repo, null));

        assertTrue(error.isRetryable());
        assertFalse(error.getMessage().contains(TOKEN));
    }

    @Test
    void aBlankTokenSendsNoAuthorizationHeader() {
        reply(200, "[]");

        adapter.listIssues(new RepositoryRef("octo", "hello", ""), null);

        assertNull(seen.get(0).authorization());
    }
}