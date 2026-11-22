package com.bugtrack.domain.exception;

import com.bugtrack.domain.model.BugStatus;

/**
 * Thrown when a bug is asked to make a status change that the lifecycle does not allow.
 */
public class IllegalTransitionException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /**
     * Creates an exception for a forbidden move between two statuses.
     *
     * @param from the current status
     * @param to   the requested status
     */
    public IllegalTransitionException(BugStatus from, BugStatus to) {
        super("A bug in status " + from + " cannot move to " + to);
    }

    /**
     * Creates an exception with a custom message.
     *
     * @param message what rule was broken
     */
    public IllegalTransitionException(String message) {
        super(message);
    }
}