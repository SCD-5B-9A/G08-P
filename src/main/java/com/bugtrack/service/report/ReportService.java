package com.bugtrack.service.report;

import com.bugtrack.domain.model.Action;
import com.bugtrack.domain.model.Bug;
import com.bugtrack.domain.model.BugStatus;
import com.bugtrack.domain.model.Priority;
import com.bugtrack.domain.model.User;
import com.bugtrack.domain.report.BugReport;
import com.bugtrack.domain.strategy.ExportStrategy;
import com.bugtrack.repository.BugFilter;
import com.bugtrack.repository.BugSearchRepository;
import com.bugtrack.repository.ProjectRepository;
import com.bugtrack.repository.ReportRepository;
import com.bugtrack.repository.TransactionManager;
import com.bugtrack.service.NotFoundException;
import com.bugtrack.service.Permissions;
import com.bugtrack.util.SerializedFiles;
import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Builds report snapshots, with statistics and a bug list, from the database (FR-13, FR-22), writes them in any export format
 * (FR-22, FR-24) and loads saved snapshots again (FR-22).
 */
public class ReportService {

    private static final String ALLOWED_SNAPSHOT_CLASSES = SerializedFiles.JAVA_BASICS + ";com.bugtrack.domain.**";

    private final TransactionManager transactions;
    private final ReportRepository reports;
    private final ProjectRepository projects;
    private final BugSearchRepository search;
    private final Clock clock;

    /**
     * Creates the service, using the system clock.
     *
     * @param transactions the transaction manager
     * @param reports      the report queries
     * @param projects     the project repository
     */
    public ReportService(TransactionManager transactions, ReportRepository reports, ProjectRepository projects) {
        this(transactions, reports, projects, Clock.systemDefaultZone());
    }

    /**
     * Creates the service with a given clock, so tests can fix the time. Reports made by this service
     * have an empty bug list.
     *
     * @param transactions the transaction manager
     * @param reports      the report queries
     * @param projects     the project repository
     * @param clock        the clock that stamps each report
     */
    public ReportService(TransactionManager transactions, ReportRepository reports,
                         ProjectRepository projects, Clock clock) {
        this(transactions, reports, projects, null, clock);
    }

    /**
     * Creates the service with the search that fills the bug list of each report (FR-22).
     *
     * @param transactions the transaction manager
     * @param reports      the report queries
     * @param projects     the project repository
     * @param search       the bug search used for the bug list; {@code null} leaves the list empty
     */
    public ReportService(TransactionManager transactions, ReportRepository reports,
                         ProjectRepository projects, BugSearchRepository search) {
        this(transactions, reports, projects, search, Clock.systemDefaultZone());
    }

    /**
     * Creates the service with every collaborator, so tests can fix the time.
     *
     * @param transactions the transaction manager
     * @param reports      the report queries
     * @param projects     the project repository
     * @param search       the bug search used for the bug list; {@code null} leaves the list empty
     * @param clock        the clock that stamps each report
     */
    public ReportService(TransactionManager transactions, ReportRepository reports,
                         ProjectRepository projects, BugSearchRepository search, Clock clock) {
        this.transactions = transactions;
        this.reports = reports;
        this.projects = projects;
        this.search = search;
        this.clock = clock;
    }

    /**
     * Builds a report. Every status and priority appears in it, with 0 where there are no bugs. The
     * bug list holds every bug of the project, or of all projects.
     *
     * @param actor     the user asking
     * @param projectId the project, or {@code null} for all projects
     * @return the report snapshot
     * @throws NotFoundException if the project does not exist
     */
    public BugReport generateReport(User actor, Integer projectId) {
        return generateReport(actor, projectId, null);
    }

    /**
     * Builds a report whose bug list holds only the bugs that match a filter (FR-22). The counts
     * still cover the whole project, as on the dashboard.
     *
     * @param actor     the user asking
     * @param projectId the project, or {@code null} for all projects
     * @param filter    the conditions the listed bugs must meet, or {@code null} for no extra conditions
     * @return the report snapshot
     * @throws NotFoundException if the project does not exist
     */
    public BugReport generateReport(User actor, Integer projectId, BugFilter filter) {
        Permissions.require(actor, Action.VIEW_REPORTS);
        return transactions.execute(() -> {
            String projectName = null;
            if (projectId != null) {
                projectName = projects.findById(projectId)
                        .orElseThrow(() -> new NotFoundException("Project not found: " + projectId))
                        .getName();
            }
            List<BugReport.TrendEntry> trend = reports.openVersusClosedTrend(projectId).stream()
                    .map(point -> new BugReport.TrendEntry(point.date(), point.opened(), point.closed()))
                    .toList();
            return new BugReport(LocalDateTime.now(clock), actor.getUsername(), projectId, projectName,
                    complete(reports.countByStatus(projectId), BugStatus.class),
                    complete(reports.countByPriority(projectId), Priority.class),
                    reports.countByDeveloper(projectId), trend,
                    reports.averageResolutionTime(projectId).orElse(null),
                    listBugs(projectId, filter));
        });
    }

    private List<BugReport.BugLine> listBugs(Integer projectId, BugFilter filter) {
        if (search == null) {
            return List.of();
        }
        BugFilter base = filter == null ? BugFilter.none() : filter;
        List<Bug> found = search.search(projectId == null ? base : base.withProject(projectId));
        return found.stream()
                .map(bug -> new BugReport.BugLine(bug.getBugId(), bug.getTitle(), bug.getStatus(),
                        bug.getPriority(), bug.getSeverity(),
                        bug.getAssignee() == null ? null : bug.getAssignee().getUsername(),
                        bug.getCreatedAt()))
                .toList();
    }

    /**
     * Writes a report to a file in the format of a strategy.
     *
     * @param actor    the user exporting
     * @param report   the report to write
     * @param strategy the file format
     * @param file     the target file; missing folders are created and an existing file is replaced
     * @return the file that was written
     * @throws UncheckedIOException if the file cannot be written
     */
    public Path export(User actor, BugReport report, ExportStrategy strategy, Path file) {
        Permissions.require(actor, Action.EXPORT_REPORT);
        Objects.requireNonNull(report, "report");
        Objects.requireNonNull(strategy, "strategy");
        Objects.requireNonNull(file, "file");
        try {
            Path folder = file.toAbsolutePath().getParent();
            Files.createDirectories(folder);
            try (OutputStream out = Files.newOutputStream(file)) {
                strategy.export(report, out);
            }
            return file;
        } catch (IOException e) {
            throw new UncheckedIOException("Could not export the report to " + file, e);
        }
    }

    /**
     * Loads a report saved with the serialized export format.
     *
     * @param actor the user loading it
     * @param file  the snapshot file
     * @return the saved report
     * @throws UncheckedIOException if the file is missing, damaged or does not hold a report
     */
    public BugReport loadSnapshot(User actor, Path file) {
        Permissions.require(actor, Action.VIEW_REPORTS);
        try {
            return SerializedFiles.read(file, BugReport.class, ALLOWED_SNAPSHOT_CLASSES);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not load the report snapshot " + file, e);
        }
    }

    private static <E extends Enum<E>> Map<E, Long> complete(Map<E, Long> counts, Class<E> type) {
        Map<E, Long> result = new LinkedHashMap<>();
        for (E value : type.getEnumConstants()) {
            result.put(value, counts == null ? 0L : counts.getOrDefault(value, 0L));
        }
        return result;
    }
}