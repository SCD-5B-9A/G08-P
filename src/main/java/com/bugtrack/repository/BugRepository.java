package com.bugtrack.repository;

import com.bugtrack.domain.model.Bug;
import java.util.List;
import java.util.Optional;

/**
 * Stores and finds bugs. Searching with many filters is in {@code BugSearchRepository}.
 */
public interface BugRepository {

    /**
     * Saves a new bug or updates an existing one. Its comments, history and resolutions are
     * saved with it.
     *
     * @param bug the bug to save
     * @return the saved bug
     */
    Bug save(Bug bug);

    /**
     * Finds a bug by id. Comments, history and resolutions are loaded only while the
     * transaction is open; use {@link #findByIdWithDetails(int)} to keep them afterwards.
     *
     * @param id the bug id
     * @return the bug, if present
     */
    Optional<Bug> findById(int id);

    /**
     * Finds a bug and loads its comments, history and resolutions, so they can still be read
     * after the transaction ends.
     *
     * @param id the bug id
     * @return the bug with its details, if present
     */
    Optional<Bug> findByIdWithDetails(int id);

    /**
     * Lists the bugs of a project.
     *
     * @param projectId the project id
     * @return the bugs, newest first
     */
    List<Bug> findByProject(int projectId);

    /**
     * Lists the bugs of a project that are not closed.
     *
     * @param projectId the project id
     * @return the open bugs, newest first
     */
    List<Bug> findOpenByProject(int projectId);

    /**
     * Lists the bugs assigned to a developer.
     *
     * @param userId the developer's user id
     * @return the bugs, newest first
     */
    List<Bug> findByAssignee(int userId);

    /**
     * Finds the bug linked to a GitHub issue.
     *
     * @param projectId   the project id
     * @param issueNumber the GitHub issue number
     * @return the bug, if one is linked to that issue
     */
    Optional<Bug> findByGitHubIssue(int projectId, int issueNumber);

    /**
     * Lists the bugs of a project that are linked to a GitHub issue.
     *
     * @param projectId the project id
     * @return the linked bugs, newest first
     */
    List<Bug> findLinkedToGitHub(int projectId);

    /**
     * Tells whether a GitHub comment was already stored for a bug, so it is not imported twice.
     *
     * @param bugId           the bug id
     * @param githubCommentId the comment id on GitHub
     * @return {@code true} if it is already stored
     */
    boolean hasGitHubComment(int bugId, long githubCommentId);
}