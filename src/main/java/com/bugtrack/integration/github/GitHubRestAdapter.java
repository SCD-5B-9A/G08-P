package com.bugtrack.integration.github;

import com.bugtrack.domain.model.ExternalComment;
import com.bugtrack.domain.model.ExternalIssue;
import com.bugtrack.integration.gateway.GatewayException;
import com.bugtrack.integration.gateway.IssueTrackerGateway;
import com.bugtrack.integration.gateway.RepositoryRef;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;

/**
 * The Adapter between BugTrack and the GitHub REST API. It uses the JDK {@link HttpClient} and
 * Gson, and hides GitHub's addresses, headers, paging and error codes behind
 * {@link IssueTrackerGateway}. Every failure becomes a {@link GatewayException}. The token is
 * sent only in the request header and never appears in an exception message.
 */
public class GitHubRestAdapter implements IssueTrackerGateway {

    /** The address of the public GitHub REST API. */
    public static final String DEFAULT_BASE_URL = "https://api.github.com";

    /** How many items are requested per page; GitHub allows at most 100. */
    static final int PAGE_SIZE = 100;

    private static final int MAX_PAGES = 100;
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(30);
    private static final String UNREADABLE = "GitHub sent a response that BugTrack could not understand";

    private final HttpClient client;
    private final String baseUrl;

    /** Creates an adapter for the public GitHub API. */
    public GitHubRestAdapter() {
        this(HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.NORMAL)
                .connectTimeout(Duration.ofSeconds(15))
                .build(), DEFAULT_BASE_URL);
    }

    /**
     * Creates an adapter for any GitHub-compatible address, which lets tests use a local server.
     *
     * @param client  the HTTP client that sends the requests
     * @param baseUrl the API address, for example {@code https://api.github.com}
     */
    public GitHubRestAdapter(HttpClient client, String baseUrl) {
        this.client = Objects.requireNonNull(client, "client");
        String url = Objects.requireNonNull(baseUrl, "baseUrl");
        this.baseUrl = url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }

    @Override
    public List<ExternalIssue> listIssues(RepositoryRef repo, Instant since) {
        List<ExternalIssue> result = new ArrayList<>();
        for (int page = 1; page <= MAX_PAGES; page++) {
            StringBuilder query = new StringBuilder("state=all&sort=updated&direction=asc&per_page=")
                    .append(PAGE_SIZE).append("&page=").append(page);
            appendSince(query, since);
            JsonArray items = array(send(repo, "GET", repoPath(repo) + "/issues?" + query, null));
            for (JsonElement item : items) {
                result.add(read(item, GitHubRestAdapter::toIssue));
            }
            if (items.size() < PAGE_SIZE) {
                break;
            }
        }
        return result;
    }

    @Override
    public List<ExternalComment> listComments(RepositoryRef repo, int issueNumber, Instant since) {
        List<ExternalComment> result = new ArrayList<>();
        for (int page = 1; page <= MAX_PAGES; page++) {
            StringBuilder query = new StringBuilder("per_page=").append(PAGE_SIZE)
                    .append("&page=").append(page);
            appendSince(query, since);
            JsonArray items = array(send(repo, "GET",
                    issuePath(repo, issueNumber) + "/comments?" + query, null));
            for (JsonElement item : items) {
                result.add(read(item, GitHubRestAdapter::toComment));
            }
            if (items.size() < PAGE_SIZE) {
                break;
            }
        }
        return result;
    }

    @Override
    public ExternalIssue createIssue(RepositoryRef repo, String title, String body, List<String> labels) {
        JsonObject payload = new JsonObject();
        payload.addProperty("title", title);
        payload.addProperty("body", body == null ? "" : body);
        payload.add("labels", toArray(labels));
        return read(send(repo, "POST", repoPath(repo) + "/issues", payload), GitHubRestAdapter::toIssue);
    }

    @Override
    public void setIssueOpen(RepositoryRef repo, int issueNumber, boolean open) {
        JsonObject payload = new JsonObject();
        payload.addProperty("state", open ? "open" : "closed");
        send(repo, "PATCH", issuePath(repo, issueNumber), payload);
    }

    @Override
    public void setLabels(RepositoryRef repo, int issueNumber, List<String> labels) {
        JsonObject payload = new JsonObject();
        payload.add("labels", toArray(labels));
        send(repo, "PUT", issuePath(repo, issueNumber) + "/labels", payload);
    }

    @Override
    public ExternalComment addComment(RepositoryRef repo, int issueNumber, String body) {
        JsonObject payload = new JsonObject();
        payload.addProperty("body", body == null ? "" : body);
        return read(send(repo, "POST", issuePath(repo, issueNumber) + "/comments", payload),
                GitHubRestAdapter::toComment);
    }

    private JsonElement send(RepositoryRef repo, String method, String pathAndQuery, JsonObject body) {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(baseUrl + pathAndQuery))
                .timeout(REQUEST_TIMEOUT)
                .header("Accept", "application/vnd.github+json")
                .header("X-GitHub-Api-Version", "2022-11-28")
                .header("User-Agent", "BugTrack");
        if (!repo.token().isBlank()) {
            builder.header("Authorization", "Bearer " + repo.token());
        }
        if (body == null) {
            builder.method(method, HttpRequest.BodyPublishers.noBody());
        } else {
            builder.header("Content-Type", "application/json")
                    .method(method, HttpRequest.BodyPublishers.ofString(body.toString()));
        }
        HttpResponse<String> response;
        try {
            response = client.send(builder.build(),
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new GatewayException("Could not reach GitHub for " + repo.fullName(), true, e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new GatewayException("The GitHub request was interrupted", true, e);
        }
        int status = response.statusCode();
        if (status < 200 || status > 299) {
            throw failure(repo, method, response);
        }
        return parse(response.body());
    }

    private static GatewayException failure(RepositoryRef repo, String method, HttpResponse<String> response) {
        int status = response.statusCode();
        boolean rateLimited = status == 429
                || (status == 403
                && (response.headers().firstValue("X-RateLimit-Remaining").filter("0"::equals).isPresent()
                || response.headers().firstValue("Retry-After").isPresent()));
        boolean retryable = status >= 500 || rateLimited;
        String reason = rateLimited ? " (rate limit reached)" : "";
        return new GatewayException("GitHub answered " + status + reason + " to " + method + " on "
                + repo.fullName() + detail(response.body()), retryable);
    }

    private static String detail(String body) {
        try {
            JsonElement parsed = JsonParser.parseString(body);
            if (parsed.isJsonObject() && parsed.getAsJsonObject().has("message")) {
                String message = parsed.getAsJsonObject().get("message").getAsString();
                return ": " + (message.length() > 200 ? message.substring(0, 200) : message);
            }
        } catch (RuntimeException e) {
            // The body is not JSON; the status code alone is enough.
        }
        return "";
    }

    private static JsonElement parse(String body) {
        if (body == null || body.isBlank()) {
            return JsonNull.INSTANCE;
        }
        try {
            return JsonParser.parseString(body);
        } catch (JsonParseException e) {
            throw new GatewayException(UNREADABLE, false, e);
        }
    }

    private static JsonArray array(JsonElement element) {
        if (!element.isJsonArray()) {
            throw new GatewayException(UNREADABLE, false);
        }
        return element.getAsJsonArray();
    }

    private static <T> T read(JsonElement element, Function<JsonObject, T> mapper) {
        try {
            return mapper.apply(element.getAsJsonObject());
        } catch (RuntimeException e) {
            throw new GatewayException(UNREADABLE, false, e);
        }
    }

    private static ExternalIssue toIssue(JsonObject object) {
        List<String> labels = new ArrayList<>();
        if (object.has("labels") && object.get("labels").isJsonArray()) {
            for (JsonElement label : object.getAsJsonArray("labels")) {
                String name = label.isJsonObject() ? text(label.getAsJsonObject(), "name") : label.getAsString();
                if (!name.isEmpty()) {
                    labels.add(name);
                }
            }
        }
        return new ExternalIssue(object.get("number").getAsInt(), text(object, "title"),
                text(object, "body"), text(object, "html_url"), labels,
                object.has("pull_request"), "open".equals(text(object, "state")),
                instant(object, "updated_at"));
    }

    private static ExternalComment toComment(JsonObject object) {
        String author = "ghost";
        JsonElement user = object.get("user");
        if (user != null && user.isJsonObject()) {
            String login = text(user.getAsJsonObject(), "login");
            if (!login.isEmpty()) {
                author = login;
            }
        }
        return new ExternalComment(object.get("id").getAsLong(), author, text(object, "body"),
                instant(object, "created_at"));
    }

    private static String text(JsonObject object, String key) {
        JsonElement value = object.get(key);
        return value == null || value.isJsonNull() ? "" : value.getAsString();
    }

    private static Instant instant(JsonObject object, String key) {
        String value = text(object, key);
        return value.isEmpty() ? Instant.EPOCH : Instant.parse(value);
    }

    private static JsonArray toArray(List<String> values) {
        JsonArray array = new JsonArray();
        if (values != null) {
            values.forEach(array::add);
        }
        return array;
    }

    private static void appendSince(StringBuilder query, Instant since) {
        if (since != null) {
            query.append("&since=").append(encode(since.truncatedTo(ChronoUnit.SECONDS).toString()));
        }
    }

    private static String repoPath(RepositoryRef repo) {
        return "/repos/" + encode(repo.owner()) + "/" + encode(repo.name());
    }

    private static String issuePath(RepositoryRef repo, int issueNumber) {
        return repoPath(repo) + "/issues/" + issueNumber;
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
    }
}