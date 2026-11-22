package com.bugtrack.domain.exception;

import com.bugtrack.domain.model.Action;
import com.bugtrack.domain.model.User;

/**
 * Thrown when a user tries to do something their role does not allow.
 */
public class PermissionDeniedException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /**
     * Creates an exception for a missing permission.
     *
     * @param actor  the user who tried the action
     * @param action the action that was not allowed
     */
    public PermissionDeniedException(User actor, Action action) {
        super("A " + actor.getRole() + " is not allowed to perform " + action);
    }

    /**
     * Creates an exception with a custom message.
     *
     * @param message why the action was refused
     */
    public PermissionDeniedException(String message) {
        super(message);
    }
}