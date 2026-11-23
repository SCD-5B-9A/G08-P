package com.bugtrack.domain.report;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.bugtrack.domain.model.BugStatus;
import com.bugtrack.domain.model.Priority;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class BugReportTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 23, 10, 0);

    private static BugReport report(Map<BugStatus, Long> byStatus) {
        return new BugReport(NOW, "admin", 1, "BugTrack", byStatus, Map.of(), Map.of(), List.of(), null);
    }

    @Test
    void totalsAndCountsAreDerivedFromTheStatusCounts() {
        Map<BugStatus, Long> counts = new LinkedHashMap<>();
        counts.put(BugStatus.NEW, 2L);
        counts.put(BugStatus.CLOSED, 3L);

        BugReport report = report(counts);

        assertEquals(5, report.totalBugs());
        assertEquals(2, report.count(BugStatus.NEW));
        assertEquals(0, report.count(BugStatus.REOPENED));
    }

    @Test
    void theSnapshotIsACopyThatCannotBeChanged() {
        Map<BugStatus, Long> counts = new LinkedHashMap<>();
        counts.put(BugStatus.NEW, 1L);
        BugReport report = report(counts);

        counts.put(BugStatus.NEW, 99L);

        assertEquals(1, report.count(BugStatus.NEW));
        assertThrows(UnsupportedOperationException.class, () -> report.byStatus().put(BugStatus.NEW, 5L));
        assertThrows(UnsupportedOperationException.class, () -> report.trend().add(null));
    }

    @Test
    void missingCollectionsBecomeEmptyAndRequiredFieldsAreChecked() {
        BugReport report = new BugReport(NOW, "admin", null, null, null, null, null, null, null);
        assertEquals(0, report.totalBugs());
        assertTrue(report.byDeveloper().isEmpty());
        assertTrue(report.trend().isEmpty());

        assertThrows(NullPointerException.class,
                () -> new BugReport(null, "admin", null, null, null, null, null, null, null));
        assertThrows(NullPointerException.class,
                () -> new BugReport(NOW, null, null, null, null, null, null, null, null));
        assertEquals(0, new BugReport(NOW, "admin", 1, "P", Map.of(), Map.of(Priority.HIGH, 1L),
                Map.of(), List.of(), null).totalBugs());
    }
}