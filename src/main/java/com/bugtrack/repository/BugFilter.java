package com.bugtrack.repository;

import com.bugtrack.domain.model.BugSource;
import com.bugtrack.domain.model.BugStatus;
import com.bugtrack.domain.model.Priority;
import com.bugtrack.domain.model.Severity;
import java.io.Serializable;
import java.time.LocalDate;

/**
 * The conditions of a bug search (FR-12). Every field is optional; {@code null} means "any".
 * Filters are immutable and serializable, so they can be saved with the user's settings
 * (FR-23).
 *
 * @param projectId     only bugs of this project
 * @param status        only bugs in this status
 * @param priority      only bugs with this priority
 * @param severity      only bugs with this severity
 * @param assigneeId    only bugs assigned to this user
 * @param source        only bugs from this source (BugTrack or GitHub)
 * @param createdFrom   only bugs created on or after this day
 * @param createdTo     only bugs created on or before this day
 * @param titleContains only bugs whose title contains this text, ignoring case
 */
public record BugFilter(Integer projectId, BugStatus status, Priority priority, Severity severity,
                        Integer assigneeId, BugSource source, LocalDate createdFrom,
                        LocalDate createdTo, String titleContains) implements Serializable {

    private static final long serialVersionUID = 1L;

    /** {@return a filter that matches every bug} */
    public static BugFilter none() {
        return new BugFilter(null, null, null, null, null, null, null, null, null);
    }

    /** {@return {@code true} if no condition is set} */
    public boolean isEmpty() {
        return projectId == null && status == null && priority == null && severity == null
                && assigneeId == null && source == null && createdFrom == null && createdTo == null
                && (titleContains == null || titleContains.isBlank());
    }

    /**
     * Limits the filter to one project.
     *
     * @param value the project id, or {@code null} for all
     * @return a changed copy
     */
    public BugFilter withProject(Integer value) {
        return new BugFilter(value, status, priority, severity, assigneeId, source, createdFrom, createdTo,
                titleContains);
    }

    /**
     * Limits the filter to one status.
     *
     * @param value the status, or {@code null} for all
     * @return a changed copy
     */
    public BugFilter withStatus(BugStatus value) {
        return new BugFilter(projectId, value, priority, severity, assigneeId, source, createdFrom, createdTo,
                titleContains);
    }

    /**
     * Limits the filter to one priority.
     *
     * @param value the priority, or {@code null} for all
     * @return a changed copy
     */
    public BugFilter withPriority(Priority value) {
        return new BugFilter(projectId, status, value, severity, assigneeId, source, createdFrom, createdTo,
                titleContains);
    }

    /**
     * Limits the filter to one severity.
     *
     * @param value the severity, or {@code null} for all
     * @return a changed copy
     */
    public BugFilter withSeverity(Severity value) {
        return new BugFilter(projectId, status, priority, value, assigneeId, source, createdFrom, createdTo,
                titleContains);
    }

    /**
     * Limits the filter to one assignee.
     *
     * @param value the user id, or {@code null} for all
     * @return a changed copy
     */
    public BugFilter withAssignee(Integer value) {
        return new BugFilter(projectId, status, priority, severity, value, source, createdFrom, createdTo,
                titleContains);
    }

    /**
     * Limits the filter to one source.
     *
     * @param value the source, or {@code null} for all
     * @return a changed copy
     */
    public BugFilter withSource(BugSource value) {
        return new BugFilter(projectId, status, priority, severity, assigneeId, value, createdFrom, createdTo,
                titleContains);
    }

    /**
     * Sets the first day of the creation date range.
     *
     * @param value the first day (included), or {@code null} for no start
     * @return a changed copy
     */
    public BugFilter withCreatedFrom(LocalDate value) {
        return new BugFilter(projectId, status, priority, severity, assigneeId, source, value, createdTo,
                titleContains);
    }

    /**
     * Sets the last day of the creation date range.
     *
     * @param value the last day (included), or {@code null} for no end
     * @return a changed copy
     */
    public BugFilter withCreatedTo(LocalDate value) {
        return new BugFilter(projectId, status, priority, severity, assigneeId, source, createdFrom, value,
                titleContains);
    }

    /**
     * Sets text that the title must contain.
     *
     * @param value the text, or {@code null} for any title
     * @return a changed copy
     */
    public BugFilter withTitleContains(String value) {
        return new BugFilter(projectId, status, priority, severity, assigneeId, source, createdFrom, createdTo,
                value);
    }
}