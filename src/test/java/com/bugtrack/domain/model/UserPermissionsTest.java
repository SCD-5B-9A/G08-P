package com.bugtrack.domain.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class UserPermissionsTest {

    private final User admin = new Administrator("admin", "hash", "Admin User", "admin@example.com");
    private final User developer = new Developer("dev", "hash", "Dev User", null);
    private final User tester = new QATester("qa", "hash", "QA User", null);

    @Test
    void eachSubclassReportsItsRole() {
        assertEquals(Role.ADMIN, admin.getRole());
        assertEquals(Role.DEVELOPER, developer.getRole());
        assertEquals(Role.QA, tester.getRole());
    }

    @Test
    void everyoneCanSearchAndComment() {
        for (User user : List.of(admin, developer, tester)) {
            assertTrue(user.canPerform(Action.SEARCH_BUGS));
            assertTrue(user.canPerform(Action.ADD_COMMENT));
            assertTrue(user.canPerform(Action.VIEW_BUGS));
        }
    }

    @Test
    void onlyAdminsManageProjectsUsersAndGitHub() {
        assertTrue(admin.canPerform(Action.MANAGE_PROJECTS));
        assertTrue(admin.canPerform(Action.MANAGE_USERS));
        assertTrue(admin.canPerform(Action.LINK_GITHUB));
        assertTrue(admin.canPerform(Action.VIEW_REPORTS));
        assertFalse(developer.canPerform(Action.MANAGE_PROJECTS));
        assertFalse(tester.canPerform(Action.LINK_GITHUB));
        assertFalse(developer.canPerform(Action.VIEW_REPORTS));
    }

    @Test
    void onlyAdminsAssignBugsAndSetPriority() {
        assertTrue(admin.canPerform(Action.ASSIGN_BUG));
        assertTrue(admin.canPerform(Action.SET_PRIORITY));
        assertFalse(tester.canPerform(Action.ASSIGN_BUG));
        assertFalse(developer.canPerform(Action.SET_PRIORITY));
    }

    @Test
    void onlyDevelopersStartWorkAndSubmitForQa() {
        assertTrue(developer.canPerform(Action.START_WORK));
        assertTrue(developer.canPerform(Action.RECORD_RESOLUTION));
        assertTrue(developer.canPerform(Action.SUBMIT_FOR_QA));
        assertFalse(tester.canPerform(Action.START_WORK));
        assertFalse(admin.canPerform(Action.SUBMIT_FOR_QA));
    }

    @Test
    void onlyTestersReportVerifyCloseAndReopen() {
        assertTrue(tester.canPerform(Action.REPORT_BUG));
        assertTrue(tester.canPerform(Action.SET_SEVERITY));
        assertTrue(tester.canPerform(Action.VERIFY_FIX));
        assertTrue(tester.canPerform(Action.CLOSE_BUG));
        assertTrue(tester.canPerform(Action.REOPEN_BUG));
        assertFalse(developer.canPerform(Action.CLOSE_BUG));
        assertFalse(admin.canPerform(Action.CLOSE_BUG));
        assertFalse(developer.canPerform(Action.VERIFY_FIX));
    }

    @Test
    void newUsersAreActive() {
        assertTrue(admin.isActive());
    }

    @Test
    void blankRequiredFieldsAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> new Developer(" ", "hash", "Name", null));
        assertThrows(IllegalArgumentException.class, () -> new Developer("dev", "", "Name", null));
        assertThrows(IllegalArgumentException.class, () -> new Developer("dev", "hash", null, null));
    }

    @Test
    void usersWithoutIdsAreOnlyEqualToThemselves() {
        assertEquals(admin, admin);
        assertFalse(admin.equals(new Administrator("admin", "hash", "Admin User", null)));
    }
}