package com.bugtrack.repository;

import com.bugtrack.domain.model.BugStatus;
import com.bugtrack.domain.model.Priority;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Report figures for the dashboard (FR-13), computed with parameterized aggregate queries.
 * Every method takes an optional project id; {@code null} means all projects.
 */
public interface ReportRepository {

    /**
     * Counts bugs per status.
     *
     * @param projectId a project id, or {@code null} for all projects
     * @return a count for every status, zero where there are no bugs
     */
    Map<BugStatus, Long> countByStatus(Integer projectId);

    /**
     * Counts bugs per priority. Bugs without a priority are not counted.
     *
     * @param projectId a project id, or {@code null} for all projects
     * @return a count for every priority, zero where there are no bugs
     */
    Map<Priority, Long> countByPriority(Integer projectId);

    /**
     * Counts assigned bugs per developer.
     *
     * @param projectId a project id, or {@code null} for all projects
     * @return developer names with their counts, busiest developer first
     */
    Map<String, Long> countByDeveloper(Integer projectId);

    /**
     * Counts bugs opened and closed per day.
     *
     * @param projectId a project id, or {@code null} for all projects
     * @return one point per day that has any activity, oldest first
     */
    List<TrendPoint> openVersusClosedTrend(Integer projectId);

    /**
     * Works out how long closed bugs took from creation to closing, on average.
     *
     * @param projectId a project id, or {@code null} for all projects
     * @return the average time, or empty if no bug has been closed
     */
    Optional<Duration> averageResolutionTime(Integer projectId);
}