package com.bugtrack.integration.gateway;

import com.bugtrack.domain.model.ExternalComment;
import com.bugtrack.domain.model.ExternalIssue;
import java.time.Instant;
import java.util.List;

/**
 * The read side of an external issue tracker.
 */
public interface IssueReader {

    /**
     * Lists issues, including pull requests (they are flagged), changed since a point in time.
     *
     * @param repo  the repository to read
     * @param since only issues updated after this moment; {@code null} for all
     * @return the issues
     * @throws GatewayException if the tracker cannot be reached or refuses the request
     */
    List<ExternalIssue> listIssues(RepositoryRef repo, Instant since);

    /**
     * Lists the comments of one issue written since a point in time.
     *
     * @param repo        the repository to read
     * @param issueNumber the issue number
     * @param since       only comments after this moment; {@code null} for all
     * @return the comments
     * @throws GatewayException if the tracker cannot be reached or refuses the request
     */
    List<ExternalComment> listComments(RepositoryRef repo, int issueNumber, Instant since);
}