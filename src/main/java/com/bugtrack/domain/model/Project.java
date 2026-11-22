package com.bugtrack.domain.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;

/**
 * A software project whose bugs are tracked. Projects are archived instead of deleted.
 */
@Entity
@Table(name = "projects")
public class Project {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "project_id")
    private Integer projectId;

    @Column(name = "name", nullable = false, unique = true, length = 100)
    private String name;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "is_archived", nullable = false)
    private boolean archived;

    @ManyToOne(optional = false)
    @JoinColumn(name = "created_by", nullable = false)
    private User createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @ManyToMany
    @JoinTable(name = "project_members",
            joinColumns = @JoinColumn(name = "project_id"),
            inverseJoinColumns = @JoinColumn(name = "user_id"))
    private Set<User> members = new HashSet<>();

    /** Required by Hibernate. */
    protected Project() {
    }

    /**
     * Creates an active project.
     *
     * @param name        the unique project name, not blank
     * @param description optional description
     * @param createdBy   the manager who created the project, not {@code null}
     */
    public Project(String name, String description, User createdBy) {
        if (createdBy == null) {
            throw new IllegalArgumentException("createdBy must not be null");
        }
        this.name = requireName(name);
        this.description = description;
        this.createdBy = createdBy;
    }

    private static String requireName(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Project name must not be blank");
        }
        return value.trim();
    }

    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }

    /** Marks the project as archived. Archived projects accept no new work. */
    public void archive() {
        this.archived = true;
    }

    /**
     * Adds a user to the project team.
     *
     * @param user the user to add
     */
    public void addMember(User user) {
        members.add(user);
    }

    /**
     * Removes a user from the project team.
     *
     * @param user the user to remove
     */
    public void removeMember(User user) {
        members.remove(user);
    }

    /** {@return the database id, or {@code null} before the project is saved} */
    public Integer getProjectId() {
        return projectId;
    }

    /** {@return the project name} */
    public String getName() {
        return name;
    }

    /**
     * Renames the project.
     *
     * @param name the new name, not blank
     */
    public void setName(String name) {
        this.name = requireName(name);
    }

    /** {@return the description, possibly {@code null}} */
    public String getDescription() {
        return description;
    }

    /**
     * Changes the description.
     *
     * @param description the new description
     */
    public void setDescription(String description) {
        this.description = description;
    }

    /** {@return whether the project is archived} */
    public boolean isArchived() {
        return archived;
    }

    /** {@return the manager who created the project} */
    public User getCreatedBy() {
        return createdBy;
    }

    /** {@return when the project was created} */
    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    /** {@return the project team members} */
    public Set<User> getMembers() {
        return members;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof Project)) {
            return false;
        }
        Project that = (Project) other;
        return getProjectId() != null && getProjectId().equals(that.getProjectId());
    }

    @Override
    public int hashCode() {
        return Project.class.hashCode();
    }

    @Override
    public String toString() {
        return "Project{" + name + "}";
    }
}