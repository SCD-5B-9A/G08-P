package com.bugtrack.service.project;

import com.bugtrack.domain.model.Action;
import com.bugtrack.domain.model.Project;
import com.bugtrack.domain.model.Role;
import com.bugtrack.domain.model.User;
import com.bugtrack.repository.ProjectRepository;
import com.bugtrack.repository.TransactionManager;
import com.bugtrack.repository.UserRepository;
import com.bugtrack.service.DuplicateException;
import com.bugtrack.service.NotFoundException;
import com.bugtrack.service.Permissions;
import java.util.List;

/**
 * Creates, edits and archives projects and manages their teams (FR-4). Projects are archived
 * and never deleted, so their bugs and history are kept.
 */
public class ProjectService {

    private final TransactionManager transactions;
    private final ProjectRepository projects;
    private final UserRepository users;

    /**
     * Creates the service.
     *
     * @param transactions the transaction manager
     * @param projects     the project repository
     * @param users        the user repository
     */
    public ProjectService(TransactionManager transactions, ProjectRepository projects, UserRepository users) {
        this.transactions = transactions;
        this.projects = projects;
        this.users = users;
    }

    /**
     * Creates a project.
     *
     * @param actor       the manager creating it
     * @param name        the unique project name
     * @param description optional description
     * @return the new project
     * @throws DuplicateException if the name is taken
     */
    public Project createProject(User actor, String name, String description) {
        Permissions.require(actor, Action.MANAGE_PROJECTS);
        return transactions.execute(() -> {
            User creator = users.findById(actor.getUserId())
                    .orElseThrow(() -> new NotFoundException("User not found: " + actor.getUserId()));
            Project project = new Project(name, description, creator);
            if (projects.findByName(project.getName()).isPresent()) {
                throw new DuplicateException("Project name already taken: " + project.getName());
            }
            return projects.save(project);
        });
    }

    /**
     * Changes the name and description of a project.
     *
     * @param actor       the manager making the change
     * @param projectId   the project to change
     * @param name        the new name
     * @param description the new description
     * @return the changed project
     * @throws DuplicateException if another project has the new name
     * @throws IllegalStateException if the project is archived
     */
    public Project editProject(User actor, int projectId, String name, String description) {
        Permissions.require(actor, Action.MANAGE_PROJECTS);
        return transactions.execute(() -> {
            Project project = find(projectId);
            requireNotArchived(project);
            String newName = name == null ? "" : name.trim();
            boolean takenByAnother = projects.findByName(newName)
                    .filter(found -> found != project).isPresent();
            if (takenByAnother) {
                throw new DuplicateException("Project name already taken: " + newName);
            }
            project.setName(name);
            project.setDescription(description);
            return project;
        });
    }

    /**
     * Archives a project. Archiving an archived project does nothing.
     *
     * @param actor     the manager archiving it
     * @param projectId the project to archive
     */
    public void archiveProject(User actor, int projectId) {
        Permissions.require(actor, Action.MANAGE_PROJECTS);
        transactions.run(() -> find(projectId).archive());
    }

    /**
     * Adds a user to a project team.
     *
     * @param actor     the manager making the change
     * @param projectId the project
     * @param userId    the user to add, who must be active
     * @throws IllegalArgumentException if the user is inactive
     * @throws IllegalStateException    if the project is archived
     */
    public void addMember(User actor, int projectId, int userId) {
        Permissions.require(actor, Action.MANAGE_PROJECTS);
        transactions.run(() -> {
            Project project = find(projectId);
            requireNotArchived(project);
            User user = users.findById(userId)
                    .orElseThrow(() -> new NotFoundException("User not found: " + userId));
            if (!user.isActive()) {
                throw new IllegalArgumentException("Inactive users cannot join a project");
            }
            project.addMember(user);
        });
    }

    /**
     * Removes a user from a project team.
     *
     * @param actor     the manager making the change
     * @param projectId the project
     * @param userId    the user to remove
     */
    public void removeMember(User actor, int projectId, int userId) {
        Permissions.require(actor, Action.MANAGE_PROJECTS);
        transactions.run(() -> {
            Project project = find(projectId);
            users.findById(userId).ifPresent(project::removeMember);
        });
    }

    /**
     * Lists the projects a user can work in: managers see every active project, everyone else
     * sees the active projects they are a team member of.
     *
     * @param user the user
     * @return the visible projects, ordered by name
     */
    public List<Project> listVisibleProjects(User user) {
        Permissions.requireLoggedIn(user);
        return transactions.execute(() -> user.getRole() == Role.ADMIN
                ? projects.findActive()
                : projects.findForUser(user.getUserId()));
    }

    /**
     * Lists every project, archived ones included, for the management screen.
     *
     * @param actor the manager asking
     * @return all projects, ordered by name
     */
    public List<Project> listAllProjects(User actor) {
        Permissions.require(actor, Action.MANAGE_PROJECTS);
        return transactions.execute(projects::findAll);
    }

    /**
     * Finds a project.
     *
     * @param projectId the project id
     * @return the project
     * @throws NotFoundException if the project does not exist
     */
    public Project getProject(int projectId) {
        return transactions.execute(() -> find(projectId));
    }

    /**
     * Lists the team of a project.
     *
     * @param projectId the project id
     * @return the members, ordered by name
     */
    public List<User> getMembers(int projectId) {
        return transactions.execute(() -> projects.findMembers(projectId));
    }

    private Project find(int projectId) {
        return projects.findById(projectId)
                .orElseThrow(() -> new NotFoundException("Project not found: " + projectId));
    }

    private static void requireNotArchived(Project project) {
        if (project.isArchived()) {
            throw new IllegalStateException("Project is archived: " + project.getName());
        }
    }
}