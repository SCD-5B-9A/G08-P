package com.bugtrack.service.report;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.bugtrack.domain.exception.PermissionDeniedException;
import com.bugtrack.domain.model.Bug;
import com.bugtrack.domain.model.BugStatus;
import com.bugtrack.domain.model.Priority;
import com.bugtrack.domain.model.Project;
import com.bugtrack.domain.model.Severity;
import com.bugtrack.domain.model.User;
import com.bugtrack.domain.report.BugReport;
import com.bugtrack.domain.strategy.CsvExportStrategy;
import com.bugtrack.domain.strategy.SerializedExportStrategy;
import com.bugtrack.repository.jdbc.JdbcReportRepository;
import com.bugtrack.service.NotFoundException;
import com.bugtrack.testsupport.ServiceFixture;
import java.io.ObjectOutputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ReportServiceTest {

    @TempDir
    Path dir;

    private ServiceFixture fixture;
    private ReportService service;
    private User admin;
    private User developer;
    private User tester;
    private Project project;

    @BeforeEach
    void setUp() {
        fixture = new ServiceFixture();
        Clock clock = Clock.fixed(Instant.parse("2026-11-23T10:00:00Z"), ZoneOffset.UTC);
        service = new ReportService(fixture.tx, new JdbcReportRepository(fixture.tx), fixture.projects, clock);
        admin = fixture.admin("admin");
        developer = fixture.developer("dev");
        tester = fixture.tester("qa");
        project = fixture.project("BugTrack", admin);

        fixture.save(bug(project, "Unassigned bug", Priority.HIGH));

        Bug assigned = bug(project, "Assigned bug", Priority.LOW);
        assigned.assignTo(developer, admin);
        fixture.save(assigned);

        Bug working = bug(project, "Bug in progress", Priority.LOW);
        working.assignTo(developer, admin);
        working.changeStatus(BugStatus.IN_PROGRESS, developer, null);
        fixture.save(working);
    }

    @AfterEach
    void tearDown() {
        fixture.close();
    }

    private Bug bug(Project inProject, String title, Priority priority) {
        Bug bug = new Bug(inProject, tester, title, "Details", Severity.MAJOR);
        bug.setPriority(priority);
        return bug;
    }

    @Test
    void aReportCountsBugsByStatusPriorityAndDeveloper() {
        BugReport report = service.generateReport(admin, project.getProjectId());

        assertEquals("BugTrack", report.projectName());
        assertEquals("admin", report.generatedBy());
        assertEquals(LocalDateTime.of(2026, 11, 23, 10, 0), report.generatedAt());
        assertEquals(3, report.totalBugs());
        assertEquals(1, report.count(BugStatus.NEW));
        assertEquals(1, report.count(BugStatus.ASSIGNED));
        assertEquals(1, report.count(BugStatus.IN_PROGRESS));
        assertEquals(0, report.count(BugStatus.CLOSED));
        assertEquals(BugStatus.values().length, report.byStatus().size());
        assertEquals(1L, report.byPriority().get(Priority.HIGH));
        assertEquals(0L, report.byPriority().get(Priority.MEDIUM));
        assertEquals(2L, report.byPriority().get(Priority.LOW));
        assertEquals(2L, report.byDeveloper().get("dev"));
        assertEquals(3L, report.trend().stream().mapToLong(BugReport.TrendEntry::opened).sum());
    }

    @Test
    void aReportCanCoverAllProjects() {
        Project other = fixture.project("Other", admin);
        fixture.save(bug(other, "Other bug", Priority.MEDIUM));

        BugReport all = service.generateReport(admin, null);

        assertNull(all.projectId());
        assertNull(all.projectName());
        assertEquals(4, all.totalBugs());
        assertEquals(1, service.generateReport(admin, other.getProjectId()).totalBugs());
    }

    @Test
    void unknownProjectsAndMissingRightsAreRejected() {
        assertThrows(NotFoundException.class, () -> service.generateReport(admin, 9999));
        assertThrows(PermissionDeniedException.class, () -> service.generateReport(developer, null));
        assertThrows(IllegalArgumentException.class, () -> service.generateReport(null, null));
    }

    @Test
    void reportsAreExportedWithTheChosenStrategy() throws Exception {
        BugReport report = service.generateReport(admin, project.getProjectId());
        Path csv = dir.resolve("exports/report.csv");

        assertEquals(csv, service.export(admin, report, new CsvExportStrategy(), csv));

        assertTrue(Files.readString(csv).contains("Status,Count"));
        assertThrows(PermissionDeniedException.class,
                () -> service.export(developer, report, new CsvExportStrategy(), dir.resolve("no.csv")));
    }

    @Test
    void aSerializedSnapshotCanBeLoadedBackUnchanged() {
        BugReport report = service.generateReport(admin, project.getProjectId());
        Path file = dir.resolve("snapshot.ser");

        service.export(admin, report, new SerializedExportStrategy(), file);

        assertEquals(report, service.loadSnapshot(admin, file));
    }

    @Test
    void damagedOrForeignSnapshotsAreRejected() throws Exception {
        Path garbage = dir.resolve("garbage.ser");
        Files.write(garbage, new byte[] {1, 2, 3});
        assertThrows(UncheckedIOException.class, () -> service.loadSnapshot(admin, garbage));

        Path foreign = dir.resolve("foreign.ser");
        try (ObjectOutputStream out = new ObjectOutputStream(Files.newOutputStream(foreign))) {
            out.writeObject(new java.io.File("somewhere"));
        }
        assertThrows(UncheckedIOException.class, () -> service.loadSnapshot(admin, foreign));
        assertThrows(UncheckedIOException.class, () -> service.loadSnapshot(admin, dir.resolve("missing.ser")));
    }
}