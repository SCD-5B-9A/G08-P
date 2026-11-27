package com.bugtrack.controller;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.bugtrack.domain.model.Administrator;
import com.bugtrack.domain.model.Developer;
import com.bugtrack.domain.model.QATester;
import com.bugtrack.domain.model.User;
import org.junit.jupiter.api.Test;

class ScreenTest {

    private final User manager = new Administrator("m", "hash", "Manager", null);
    private final User developer = new Developer("d", "hash", "Developer", null);
    private final User tester = new QATester("q", "hash", "Tester", null);

    @Test
    void managersSeeManagementScreensButCannotReportBugs() {
        assertTrue(Screen.BOARD.isAvailableTo(manager));
        assertTrue(Screen.REPORTS.isAvailableTo(manager));
        assertTrue(Screen.GITHUB_SYNC.isAvailableTo(manager));
        assertTrue(Screen.PROJECTS.isAvailableTo(manager));
        assertTrue(Screen.USERS.isAvailableTo(manager));
        assertFalse(Screen.REPORT_BUG.isAvailableTo(manager));
    }

    @Test
    void testersCanReportBugsButNotManage() {
        assertTrue(Screen.BOARD.isAvailableTo(tester));
        assertTrue(Screen.REPORT_BUG.isAvailableTo(tester));
        assertFalse(Screen.REPORTS.isAvailableTo(tester));
        assertFalse(Screen.GITHUB_SYNC.isAvailableTo(tester));
        assertFalse(Screen.PROJECTS.isAvailableTo(tester));
        assertFalse(Screen.USERS.isAvailableTo(tester));
    }

    @Test
    void developersOnlySeeTheBoard() {
        assertTrue(Screen.BOARD.isAvailableTo(developer));
        assertFalse(Screen.REPORT_BUG.isAvailableTo(developer));
        assertFalse(Screen.REPORTS.isAvailableTo(developer));
        assertFalse(Screen.PROJECTS.isAvailableTo(developer));
    }
}