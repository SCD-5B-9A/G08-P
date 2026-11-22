package com.bugtrack.domain.model;

import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;
import java.util.EnumSet;
import java.util.Set;

/**
 * QA tester: reports bugs, sets severity, verifies fixes and closes or reopens bugs.
 */
@Entity
@DiscriminatorValue("QA")
public class QATester extends User {

    private static final Set<Action> ACTIONS = EnumSet.of(
            Action.REPORT_BUG, Action.SET_SEVERITY, Action.VERIFY_FIX,
            Action.CLOSE_BUG, Action.REOPEN_BUG);

    /** Required by Hibernate. */
    protected QATester() {
    }

    /**
     * Creates a QA tester.
     *
     * @param username     unique login name
     * @param passwordHash the hashed password
     * @param fullName     the display name
     * @param email        optional e-mail address
     */
    public QATester(String username, String passwordHash, String fullName, String email) {
        super(username, passwordHash, fullName, email);
    }

    @Override
    public Role getRole() {
        return Role.QA;
    }

    @Override
    protected Set<Action> roleActions() {
        return ACTIONS;
    }
}