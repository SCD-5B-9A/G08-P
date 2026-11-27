package com.bugtrack.controller.support;

import com.bugtrack.domain.report.BugReport;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

/** Groups the daily opened/closed counts of a report into weeks for the trend chart. */
public final class TrendBuckets {

    private TrendBuckets() {
    }

    /**
     * Adds the daily counts up per week.
     *
     * @param entries the daily counts
     * @param today   the last day of the newest week
     * @param weeks   how many weeks to show
     * @return two arrays of that length: opened, then closed, oldest week first; the last slot is
     *         the 7 days ending today
     */
    public static long[][] weekly(List<BugReport.TrendEntry> entries, LocalDate today, int weeks) {
        long[] opened = new long[weeks];
        long[] closed = new long[weeks];
        for (BugReport.TrendEntry entry : entries) {
            long weeksAgo = ChronoUnit.DAYS.between(entry.date(), today) / 7;
            if (entry.date().isAfter(today) || weeksAgo >= weeks) {
                continue;
            }
            int slot = weeks - 1 - (int) weeksAgo;
            opened[slot] += entry.opened();
            closed[slot] += entry.closed();
        }
        return new long[][] {opened, closed};
    }
}