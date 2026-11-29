package com.bugtrack.domain.report;

import com.bugtrack.domain.model.BugStatus;
import com.bugtrack.domain.model.Priority;
import com.bugtrack.domain.model.Severity;
import java.io.Serializable;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * A snapshot of the bug statistics and the bug list of one project, or of all projects, at a moment
 * in time (FR-13, FR-22). It is immutable and serializable so it can be saved and loaded again. It
 * holds only counts, names and plain values, never entities, so nothing sensitive such as a password
 * hash can end up in a saved file.
 *
 * @param generatedAt       when the snapshot was made
 * @param generatedBy       the username of the user who made it
 * @param projectId         the project, or {@code null} for all projects
 * @param projectName       the project name, or {@code null} for all projects
 * @param byStatus          the number of bugs per status, in status order
 * @param byPriority        the number of bugs per priority, in priority order
 * @param byDeveloper       the number of bugs assigned to each developer
 * @param trend             how many bugs were opened and closed on each day
 * @param averageResolution the average time to resolve a bug, or {@code null} if no bug has been resolved
 * @param bugs              the bugs that matched the filter when the snapshot was made, newest first
 */
public record BugReport(LocalDateTime generatedAt, String generatedBy, Integer projectId, String projectName,
                        Map<BugStatus, Long> byStatus, Map<Priority, Long> byPriority,
                        Map<String, Long> byDeveloper, List<TrendEntry> trend,
                        Duration averageResolution, List<BugLine> bugs) implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * Creates a snapshot. The maps and the list are copied, so later changes to the originals do
     * not change the snapshot.
     */
    public BugReport {
        Objects.requireNonNull(generatedAt, "generatedAt");
        Objects.requireNonNull(generatedBy, "generatedBy");
        byStatus = copy(byStatus);
        byPriority = copy(byPriority);
        byDeveloper = copy(byDeveloper);
        trend = trend == null ? List.of() : List.copyOf(trend);
        bugs = bugs == null ? List.of() : List.copyOf(bugs);
    }

    /**
     * Creates a snapshot that has statistics only and an empty bug list.
     *
     * @param generatedAt       when the snapshot was made
     * @param generatedBy       the username of the user who made it
     * @param projectId         the project, or {@code null} for all projects
     * @param projectName       the project name, or {@code null} for all projects
     * @param byStatus          the number of bugs per status
     * @param byPriority        the number of bugs per priority
     * @param byDeveloper       the number of bugs assigned to each developer
     * @param trend             how many bugs were opened and closed on each day
     * @param averageResolution the average time to resolve a bug, or {@code null}
     */
    public BugReport(LocalDateTime generatedAt, String generatedBy, Integer projectId, String projectName,
                     Map<BugStatus, Long> byStatus, Map<Priority, Long> byPriority,
                     Map<String, Long> byDeveloper, List<TrendEntry> trend, Duration averageResolution) {
        this(generatedAt, generatedBy, projectId, projectName, byStatus, byPriority, byDeveloper, trend,
                averageResolution, List.of());
    }

    /**
     * The number of bugs with a status.
     *
     * @param status the status
     * @return the count, 0 if there is none
     */
    public long count(BugStatus status) {
        return byStatus.getOrDefault(status, 0L);
    }

    /** {@return the total number of bugs in the snapshot} */
    public long totalBugs() {
        return byStatus.values().stream().mapToLong(Long::longValue).sum();
    }

    private static <K> Map<K, Long> copy(Map<K, Long> source) {
        return Collections.unmodifiableMap(source == null ? new LinkedHashMap<>() : new LinkedHashMap<>(source));
    }

    /**
     * One day of the open-versus-closed trend.
     *
     * @param date   the day
     * @param opened how many bugs were opened that day
     * @param closed how many bugs were closed that day
     */
    public record TrendEntry(LocalDate date, long opened, long closed) implements Serializable {

        private static final long serialVersionUID = 1L;
    }

    /**
     * One bug of the saved bug list. It holds plain values only, so a snapshot never contains an entity.
     *
     * @param bugId     the bug number
     * @param title     the title
     * @param status    the status when the snapshot was made
     * @param priority  the priority, or {@code null} if none was set
     * @param severity  the severity
     * @param assignee  the username of the assigned developer, or {@code null} if unassigned
     * @param createdAt when the bug was reported
     */
    public record BugLine(int bugId, String title, BugStatus status, Priority priority, Severity severity,
                          String assignee, LocalDateTime createdAt) implements Serializable {

        private static final long serialVersionUID = 1L;
    }
}
