package com.bugtrack.service.report;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.bugtrack.domain.model.Bug;
import com.bugtrack.domain.model.BugStatus;
import com.bugtrack.domain.model.Priority;
import com.bugtrack.domain.model.Project;
import com.bugtrack.domain.model.Severity;
import com.bugtrack.domain.model.User;
import com.bugtrack.domain.report.BugReport;
import com.bugtrack.domain.strategy.CsvExportStrategy;
import com.bugtrack.domain.strategy.SerializedExportStrategy;
import com.bugtrack.repository.BugFilter;
import com.bugtrack.repository.jdbc.JdbcBugSearchRepository;
import com.bugtrack.repository.jdbc.JdbcReportRepository;
import com.bugtrack.testsupport.ServiceFixture;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The bug list inside a report snapshot (FR-22). */
class ReportBugListTest {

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
        service = new ReportService(fixture.tx, new JdbcReportRepository(fixture.tx), fixture.projects,
                new JdbcBugSearchRepository(fixture.tx), clock);
        admin = fixture.admin("admin");
        developer = fixture.developer("dev");
        tester = fixture.tester("qa");
        project = fixture.project("BugTrack", admin);

        fixture.save(bug(project, "Unassigned bug", Priority.HIGH));
        Bug assigned = bug(project, "Assigned bug", Priority.LOW);
        assigned.assignTo(developer, admin);
        fixture.save(assigned);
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
    void theReportListsTheBugsOfTheProject() {
        BugReport report = service.generateReport(admin, project.getProjectId());

        assertEquals(2, report.bugs().size());
        BugReport.BugLine assigned = report.bugs().stream()
                .filter(line -> line.title().equals("Assigned bug")).findFirst().orElseThrow();
        assertEquals(BugStatus.ASSIGNED, assigned.status());
        assertEquals(Priority.LOW, assigned.priority());
        assertEquals(Severity.MAJOR, assigned.severity());
        assertEquals("dev", assigned.assignee());
        BugReport.BugLine unassigned = report.bugs().stream()
                .filter(line -> line.title().equals("Unassigned bug")).findFirst().orElseThrow();
        assertNull(unassigned.assignee());
    }

    @Test
    void aFilterNarrowsTheBugListButNotTheCounts() {
        BugFilter onlyAssigned = BugFilter.none().withStatus(BugStatus.ASSIGNED);

        BugReport report = service.generateReport(admin, project.getProjectId(), onlyAssigned);

        assertEquals(1, report.bugs().size());
        assertEquals("Assigned bug", report.bugs().get(0).title());
        assertEquals(2, report.totalBugs());
    }

    @Test
    void allProjectsListsTheBugsOfEveryProject() {
        Project other = fixture.project("Other", admin);
        fixture.save(bug(other, "Other bug", Priority.MEDIUM));

        assertEquals(3, service.generateReport(admin, null).bugs().size());
    }

    @Test
    void aServiceWithoutSearchMakesAnEmptyList() {
        ReportService plain = new ReportService(fixture.tx, new JdbcReportRepository(fixture.tx), fixture.projects);

        assertTrue(plain.generateReport(admin, project.getProjectId()).bugs().isEmpty());
    }

    @Test
    void theBugListSurvivesSavingAndLoadingASnapshot() {
        BugReport report = service.generateReport(admin, project.getProjectId());
        Path file = dir.resolve("snapshot.ser");

        service.export(admin, report, new SerializedExportStrategy(), file);
        BugReport loaded = service.loadSnapshot(admin, file);

        assertEquals(report.bugs(), loaded.bugs());
    }

    @Test
    void theCsvExportContainsTheBugList() throws Exception {
        BugReport report = service.generateReport(admin, project.getProjectId());
        Path file = dir.resolve("report.csv");

        service.export(admin, report, new CsvExportStrategy(), file);
        String text = Files.readString(file);

        assertTrue(text.contains("Bug ID,Title,Status,Priority,Severity,Assignee,Created"));
        assertTrue(text.contains("Assigned bug,ASSIGNED,LOW,MAJOR,dev,"));
        assertTrue(text.contains("Unassigned bug,NEW,HIGH,MAJOR,,"));
    }
}
