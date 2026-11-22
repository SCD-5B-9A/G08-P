package com.bugtrack.repository;

import com.bugtrack.domain.model.Project;
import com.bugtrack.domain.model.User;
import java.util.List;
import java.util.Optional;

/**
 * Stores and finds projects.
 */
public interface ProjectRepository {

    /**
     * Saves a new project or updates an existing one.
     *
     * @param project the project to save
     * @return the saved project
     */
    Project save(Project project);

    /**
     * Finds a project by id.
     *
     * @param id the project id
     * @return the project, if present
     */
    Optional<Project> findById(int id);

    /**
     * Finds a project by its unique name.
     *
     * @param name the project name
     * @return the project, if present
     */
    Optional<Project> findByName(String name);

    /** {@return all projects, archived ones included, ordered by name} */
    List<Project> findAll();

    /** {@return the projects that are not archived, ordered by name} */
    List<Project> findActive();

    /**
     * Finds the active projects a user is a team member of.
     *
     * @param userId the user id
     * @return the user's projects, ordered by name
     */
    List<Project> findForUser(int userId);

    /**
     * Lists the team of a project.
     *
     * @param projectId the project id
     * @return the members, ordered by full name
     */
    List<User> findMembers(int projectId);
}