package com.bugtrack.domain.model;

import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;
import java.util.EnumSet;
import java.util.Set;

/**
 * Administrator / project manager: manages projects, users, assignments, priorities,
 * reports and the GitHub link of each project.
 */
@Entity
@DiscriminatorValue("ADMIN")
public class Administrator extends User {

    private static final Set<Action> ACTIONS = EnumSet.of(
            Action.MANAGE_PROJECTS, Action.MANAGE_USERS, Action.ASSIGN_BUG,
            Action.SET_PRIORITY, Action.LINK_GITHUB, Action.PUSH_TO_GITHUB,
            Action.SYNC_GITHUB, Action.VIEW_REPORTS, Action.EXPORT_REPORT);

    /** Required by Hibernate. */
    protected Administrator() {
    }

    /**
     * Creates an administrator.
     *
     * @param username     unique login name
     * @param passwordHash the hashed password
     * @param fullName     the display name
     * @param email        optional e-mail address
     */
    public Administrator(String username, String passwordHash, String fullName, String email) {
        super(username, passwordHash, fullName, email);
    }

    @Override
    public Role getRole() {
        return Role.ADMIN;
    }

    @Override
    protected Set<Action> roleActions() {
        return ACTIONS;
    }
}