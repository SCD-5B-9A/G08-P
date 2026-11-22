package com.bugtrack.repository;

import com.bugtrack.domain.model.GitHubLink;
import java.util.List;
import java.util.Optional;

/**
 * Stores and finds the GitHub links of projects.
 */
public interface GitHubLinkRepository {

    /**
     * Saves a new link or updates an existing one.
     *
     * @param link the link to save
     * @return the saved link
     */
    GitHubLink save(GitHubLink link);

    /**
     * Finds the link of a project.
     *
     * @param projectId the project id
     * @return the link, if the project has one
     */
    Optional<GitHubLink> findByProject(int projectId);

    /** {@return the links with synchronization enabled whose project is not archived} */
    List<GitHubLink> findAllSyncEnabled();

    /**
     * Removes a link.
     *
     * @param link the link to remove
     */
    void delete(GitHubLink link);
}