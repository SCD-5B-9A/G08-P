package com.bugtrack.testsupport;

import com.bugtrack.domain.model.ExternalComment;
import com.bugtrack.domain.model.ExternalIssue;
import com.bugtrack.integration.gateway.GatewayException;
import com.bugtrack.integration.gateway.IssueTrackerGateway;
import com.bugtrack.integration.gateway.RepositoryRef;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * An in-memory GitHub for tests. It keeps issues and comments, records every call, and can be
 * told to fail the next call. {@code listIssues} ignores the {@code since} time, so tests can
 * poll repeatedly and prove that nothing is imported twice.
 */
public class MockIssueTrackerGateway implements IssueTrackerGateway {

    /**
     * One call that reached the mock.
     *
     * @param name        the method name
     * @param issueNumber the issue number, or 0
     * @param detail      extra text about the call
     */
    public record Call(String name, int issueNumber, String detail) {
    }

    private final Map<Integer, ExternalIssue> issues = new TreeMap<>();
    private final Map<Integer, List<ExternalComment>> comments = new HashMap<>();
    private final List<Call> calls = new ArrayList<>();
    private final Deque<GatewayException> failures = new ArrayDeque<>();
    private int nextIssue = 1;
    private long nextComment = 1000;

    /**
     * Adds an open issue as if someone opened it on GitHub.
     *
     * @param title  the title
     * @param body   the description
     * @param labels the labels
     * @return the new issue
     */
    public ExternalIssue addIssue(String title, String body, List<String> labels) {
        return store(title, body, labels, false);
    }

    /**
     * Adds a pull request, which GitHub lists among the issues.
     *
     * @param title the title
     * @return the new pull request
     */
    public ExternalIssue addPullRequest(String title) {
        return store(title, "", List.of(), true);
    }

    /**
     * Closes an issue as if someone closed it on GitHub.
     *
     * @param number the issue number
     */
    public void closeIssue(int number) {
        replace(number, false, issues.get(number).labels());
    }

    /**
     * Reopens an issue as if someone reopened it on GitHub.
     *
     * @param number the issue number
     */
    public void reopenIssue(int number) {
        replace(number, true, issues.get(number).labels());
    }

    /**
     * Adds a comment as if someone wrote it on GitHub.
     *
     * @param issueNumber the issue
     * @param author      the GitHub user name
     * @param body        the comment text
     * @return the new comment
     */
    public ExternalComment addExternalComment(int issueNumber, String author, String body) {
        return storeComment(issueNumber, author, body);
    }

    /**
     * Makes the next gateway call throw the given error.
     *
     * @param failure the error to throw
     */
    public void failNext(GatewayException failure) {
        failures.add(failure);
    }

    /** {@return every call that reached the mock, oldest first} */
    public List<Call> calls() {
        return List.copyOf(calls);
    }

    /**
     * Counts the calls to one method.
     *
     * @param name the method name, for example {@code createIssue}
     * @return how many times it was called
     */
    public long count(String name) {
        return calls.stream().filter(call -> call.name().equals(name)).count();
    }

    /**
     * Returns an issue.
     *
     * @param number the issue number
     * @return the issue as GitHub holds it now
     */
    public ExternalIssue issue(int number) {
        return issues.get(number);
    }

    /**
     * Returns the comments of an issue.
     *
     * @param number the issue number
     * @return the comments, oldest first
     */
    public List<ExternalComment> commentsOf(int number) {
        return List.copyOf(comments.getOrDefault(number, List.of()));
    }

    @Override
    public List<ExternalIssue> listIssues(RepositoryRef repo, Instant since) {
        enter("listIssues", 0, "");
        return new ArrayList<>(issues.values());
    }

    @Override
    public List<ExternalComment> listComments(RepositoryRef repo, int issueNumber, Instant since) {
        enter("listComments", issueNumber, "");
        return new ArrayList<>(comments.getOrDefault(issueNumber, List.of()));
    }

    @Override
    public ExternalIssue createIssue(RepositoryRef repo, String title, String body, List<String> labels) {
        enter("createIssue", 0, title);
        return store(title, body, labels, false);
    }

    @Override
    public void setIssueOpen(RepositoryRef repo, int issueNumber, boolean open) {
        enter("setIssueOpen", issueNumber, open ? "open" : "closed");
        replace(issueNumber, open, issues.get(issueNumber).labels());
    }

    @Override
    public void setLabels(RepositoryRef repo, int issueNumber, List<String> labels) {
        enter("setLabels", issueNumber, String.join(",", labels));
        replace(issueNumber, issues.get(issueNumber).open(), List.copyOf(labels));
    }

    @Override
    public ExternalComment addComment(RepositoryRef repo, int issueNumber, String body) {
        enter("addComment", issueNumber, body);
        return storeComment(issueNumber, "bugtrack-bot", body);
    }

    private void enter(String name, int issueNumber, String detail) {
        calls.add(new Call(name, issueNumber, detail));
        GatewayException failure = failures.poll();
        if (failure != null) {
            throw failure;
        }
    }

    private ExternalIssue store(String title, String body, List<String> labels, boolean pullRequest) {
        int number = nextIssue++;
        ExternalIssue issue = new ExternalIssue(number, title, body,
                "https://github.com/octo/hello/issues/" + number, List.copyOf(labels), pullRequest, true,
                Instant.now());
        issues.put(number, issue);
        return issue;
    }

    private void replace(int number, boolean open, List<String> labels) {
        ExternalIssue old = issues.get(number);
        issues.put(number, new ExternalIssue(old.number(), old.title(), old.body(), old.url(), labels,
                old.pullRequest(), open, Instant.now()));
    }

    private ExternalComment storeComment(int issueNumber, String author, String body) {
        ExternalComment comment = new ExternalComment(nextComment++, author, body, Instant.now());
        comments.computeIfAbsent(issueNumber, key -> new ArrayList<>()).add(comment);
        return comment;
    }
}