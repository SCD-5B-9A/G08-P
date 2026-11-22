package com.bugtrack.domain.model;

import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;
import java.util.EnumSet;
import java.util.Set;

/**
 * Developer: investigates assigned bugs, records how they were fixed and submits them for QA.
 */
@Entity
@DiscriminatorValue("DEVELOPER")
public class Developer extends User {

    private static final Set<Action> ACTIONS = EnumSet.of(
            Action.START_WORK, Action.RECORD_RESOLUTION, Action.SUBMIT_FOR_QA);

    /** Required by Hibernate. */
    protected Developer() {
    }

    /**
     * Creates a developer.
     *
     * @param username     unique login name
     * @param passwordHash the hashed password
     * @param fullName     the display name
     * @param email        optional e-mail address
     */
    public Developer(String username, String passwordHash, String fullName, String email) {
        super(username, passwordHash, fullName, email);
    }

    @Override
    public Role getRole() {
        return Role.DEVELOPER;
    }

    @Override
    protected Set<Action> roleActions() {
        return ACTIONS;
    }
}