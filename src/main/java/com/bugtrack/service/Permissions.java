package com.bugtrack.service;

import com.bugtrack.domain.exception.PermissionDeniedException;
import com.bugtrack.domain.model.Action;
import com.bugtrack.domain.model.User;

/**
 * Checks that the acting user may do something. Services call it before they change anything.
 */
public final class Permissions {

    private Permissions() {
    }

    /**
     * Checks that someone is acting.
     *
     * @param actor the acting user
     * @throws IllegalArgumentException if there is no acting user
     */
    public static void requireLoggedIn(User actor) {
        if (actor == null) {
            throw new IllegalArgumentException("A logged-in user is required");
        }
    }

    /**
     * Checks that the acting user's role allows an action.
     *
     * @param actor  the acting user
     * @param action the action to check
     * @throws IllegalArgumentException  if there is no acting user
     * @throws PermissionDeniedException if the role does not allow the action
     */
    public static void require(User actor, Action action) {
        requireLoggedIn(actor);
        if (!actor.canPerform(action)) {
            throw new PermissionDeniedException(actor, action);
        }
    }
}