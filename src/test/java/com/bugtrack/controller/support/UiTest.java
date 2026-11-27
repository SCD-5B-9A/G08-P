package com.bugtrack.controller.support;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.bugtrack.domain.model.BugStatus;
import com.bugtrack.domain.model.Priority;
import com.bugtrack.domain.model.Role;
import java.time.Duration;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

class UiTest {

    @Test
    void statusesUseTheMockupWording() {
        assertEquals("READY FOR QA", Ui.statusText(BugStatus.RESOLVED));
        assertEquals("IN PROGRESS", Ui.statusText(BugStatus.IN_PROGRESS));
        assertEquals("NEW", Ui.statusText(BugStatus.NEW));
    }

    @Test
    void rolesAndPrioritiesHaveReadableText() {
        assertEquals("MANAGER", Ui.roleText(Role.ADMIN));
        assertEquals("QA TESTER", Ui.roleText(Role.QA));
        assertEquals("-", Ui.priorityText(null));
        assertEquals("HIGH", Ui.priorityText(Priority.HIGH));
    }

    @Test
    void agoUsesTheShortestUnit() {
        LocalDateTime now = LocalDateTime.now();
        assertEquals("now", Ui.ago(now));
        assertEquals("5m", Ui.ago(now.minusMinutes(5).minusSeconds(5)));
        assertEquals("2h", Ui.ago(now.minusHours(2).minusSeconds(5)));
        assertEquals("3d", Ui.ago(now.minusDays(3).minusSeconds(5)));
        assertEquals("-", Ui.ago(null));
    }

    @Test
    void durationsAreShownInHoursOrDays() {
        assertEquals("6.0h", Ui.duration(Duration.ofHours(6)));
        assertEquals("2.0d", Ui.duration(Duration.ofHours(48)));
        assertEquals("n/a", Ui.duration(null));
        assertEquals("n/a", Ui.duration(Duration.ZERO));
    }
}