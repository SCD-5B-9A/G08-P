package com.bugtrack.integration.gateway;

import com.bugtrack.domain.model.ExternalComment;
import com.bugtrack.domain.model.ExternalIssue;
import java.util.List;

/**
 * The write side of an external issue tracker.
 */
public interface IssueWriter {

    /**
     * Opens a new issue.
     *
     * @param repo   the repository to write to
     * @param title  the issue title
     * @param body   the issue text
     * @param labels the labels to set
     * @return the created issue, including its number and address
     * @throws GatewayException if the tracker cannot be reached or refuses the request
     */
    ExternalIssue createIssue(RepositoryRef repo, String title, String body, List<String> labels);

    /**
     * Closes or reopens an issue.
     *
     * @param repo        the repository to write to
     * @param issueNumber the issue number
     * @param open        {@code true} to reopen, {@code false} to close
     * @throws GatewayException if the tracker cannot be reached or refuses the request
     */
    void setIssueOpen(RepositoryRef repo, int issueNumber, boolean open);

    /**
     * Replaces the labels of an issue.
     *
     * @param repo        the repository to write to
     * @param issueNumber the issue number
     * @param labels      the new labels
     * @throws GatewayException if the tracker cannot be reached or refuses the request
     */
    void setLabels(RepositoryRef repo, int issueNumber, List<String> labels);

    /**
     * Adds a comment to an issue.
     *
     * @param repo        the repository to write to
     * @param issueNumber the issue number
     * @param body        the comment text
     * @return the created comment; its id lets BugTrack recognize it and not import it again
     * @throws GatewayException if the tracker cannot be reached or refuses the request
     */
    ExternalComment addComment(RepositoryRef repo, int issueNumber, String body);
}