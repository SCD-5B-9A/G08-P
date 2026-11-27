package com.bugtrack.controller.support;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.bugtrack.domain.report.BugReport;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class TrendBucketsTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 11, 26);

    @Test
    void daysAreGroupedIntoSevenDayWeeks() {
        List<BugReport.TrendEntry> entries = List.of(
                new BugReport.TrendEntry(TODAY, 2, 1),
                new BugReport.TrendEntry(TODAY.minusDays(6), 1, 0),
                new BugReport.TrendEntry(TODAY.minusDays(7), 4, 2));

        long[][] weeks = TrendBuckets.weekly(entries, TODAY, 7);

        assertEquals(3, weeks[0][6]);
        assertEquals(1, weeks[1][6]);
        assertEquals(4, weeks[0][5]);
        assertEquals(2, weeks[1][5]);
    }

    @Test
    void oldAndFutureDaysAreIgnored() {
        List<BugReport.TrendEntry> entries = List.of(
                new BugReport.TrendEntry(TODAY.minusDays(100), 9, 9),
                new BugReport.TrendEntry(TODAY.plusDays(1), 9, 9));

        long[][] weeks = TrendBuckets.weekly(entries, TODAY, 7);

        for (int i = 0; i < 7; i++) {
            assertEquals(0, weeks[0][i]);
            assertEquals(0, weeks[1][i]);
        }
    }
}