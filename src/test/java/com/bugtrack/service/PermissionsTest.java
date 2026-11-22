package com.bugtrack.service;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.bugtrack.domain.exception.PermissionDeniedException;
import com.bugtrack.domain.model.Action;
import com.bugtrack.domain.model.Administrator;
import com.bugtrack.domain.model.Developer;
import com.bugtrack.domain.model.User;
import org.junit.jupiter.api.Test;

class PermissionsTest {

    private final User admin = new Administrator("admin", "hash", "Admin", null);
    private final User developer = new Developer("dev", "hash", "Dev", null);

    @Test
    void allowedActionsPass() {
        assertDoesNotThrow(() -> Permissions.require(admin, Action.MANAGE_USERS));
        assertDoesNotThrow(() -> Permissions.require(developer, Action.ADD_COMMENT));
    }

    @Test
    void forbiddenActionsAreRejected() {
        assertThrows(PermissionDeniedException.class, () -> Permissions.require(developer, Action.MANAGE_USERS));
    }

    @Test
    void aMissingUserIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> Permissions.require(null, Action.VIEW_BUGS));
        assertThrows(IllegalArgumentException.class, () -> Permissions.requireLoggedIn(null));
    }
}