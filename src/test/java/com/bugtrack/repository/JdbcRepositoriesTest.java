package com.bugtrack.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.bugtrack.domain.model.Administrator;
import com.bugtrack.domain.model.Bug;
import com.bugtrack.domain.model.BugSource;
import com.bugtrack.domain.model.BugStatus;
import com.bugtrack.domain.model.Developer;
import com.bugtrack.domain.model.Priority;
import com.bugtrack.domain.model.Project;
import com.bugtrack.domain.model.QATester;
import com.bugtrack.domain.model.Severity;
import com.bugtrack.domain.model.User;
import com.bugtrack.repository.hibernate.HibernateBugRepository;
import com.bugtrack.repository.hibernate.HibernateProjectRepository;
import com.bugtrack.repository.hibernate.HibernateUserRepository;
import com.bugtrack.repository.jdbc.JdbcBugSearchRepository;
import com.bugtrack.repository.jdbc.JdbcLoginRepository;
import com.bugtrack.repository.jdbc.JdbcReportRepository;
import com.bugtrack.testsupport.TestDatabase;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class JdbcRepositoriesTest {

    private TestDatabase database;
    private TransactionManager tx;
    private UserRepository users;
    private ProjectRepository projects;
    private BugRepository bugs;
    private LoginRepository login;
    private BugSearchRepository search;
    private ReportRepository reports;

    private User admin;
    private User developer;
    private User otherDeveloper;
    private User tester;
    private Project project;
    private Project otherProject;

    @BeforeEach
    void setUp() {
        database = new TestDatabase();
        tx = database.transactions();
        users = new HibernateUserRepository(tx);
        projects = new HibernateProjectRepository(tx);
        bugs = new HibernateBugRepository(tx);
        login = new JdbcLoginRepository(tx);
        search = new JdbcBugSearchRepository(tx);
        reports = new JdbcReportRepository(tx);

        tx.run(() -> {
            admin = users.save(new Administrator("admin", "stored-hash", "Admin User", null));
            developer = users.save(new Developer("dev", "hash", "Dev One", null));
            otherDeveloper = users.save(new Developer("dev2", "hash", "Dev Two", null));
            tester = users.save(new QATester("qa", "hash", "QA User", null));
            project = projects.save(new Project("BugTrack", null, admin));
            otherProject = projects.save(new Project("Other", null, admin));
        });
    }

    @AfterEach
    void tearDown() {
        database.close();
    }

    private Bug saveBug(Project in, String title, Severity severity) {
        Bug bug = new Bug(in, tester, title, "Description", severity);
        return tx.execute(() -> bugs.save(bug));
    }

    private void saveChanges(Bug bug) {
        tx.run(() -> bugs.save(bug));
    }

    private void closeThroughLifecycle(Bug bug, User by) {
        bug.assignTo(by, admin);
        bug.changeStatus(BugStatus.IN_PROGRESS, by, null);
        bug.addResolution(by, "Root cause", "Fix", null);
        bug.changeStatus(BugStatus.RESOLVED, by, null);
        bug.changeStatus(BugStatus.VERIFIED, tester, null);
        bug.changeStatus(BugStatus.CLOSED, tester, null);
    }

    /** Sets dates directly in the database so date-based queries can be tested. */
    private void setDates(Bug bug, LocalDateTime created, LocalDateTime closed) {
        tx.run(() -> {
            tx.currentSession().createNativeQuery("UPDATE bugs SET created_at = :created WHERE bug_id = :id")
                    .setParameter("created", created)
                    .setParameter("id", bug.getBugId())
                    .executeUpdate();
            if (closed != null) {
                tx.currentSession().createNativeQuery("UPDATE bugs SET closed_at = :closed WHERE bug_id = :id")
                        .setParameter("closed", closed)
                        .setParameter("id", bug.getBugId())
                        .executeUpdate();
            }
        });
    }

    private List<String> titlesOf(BugFilter filter) {
        return tx.execute(() -> search.search(filter).stream().map(Bug::getTitle).collect(Collectors.toList()));
    }

    // ---- login ----

    @Test
    void activeUsersCanBeFoundForLogin() {
        Credentials credentials = tx.execute(() -> login.findActiveCredentials("admin")).orElseThrow();
        assertEquals(admin.getUserId(), credentials.userId());
        assertEquals("stored-hash", credentials.passwordHash());
        assertFalse(credentials.toString().contains("stored-hash"));
    }

    @Test
    void deactivatedAndUnknownUsersCannotLogIn() {
        tx.run(() -> {
            User dev = users.findById(developer.getUserId()).orElseThrow();
            dev.setActive(false);
        });
        assertTrue(tx.execute(() -> login.findActiveCredentials("dev")).isEmpty());
        assertTrue(tx.execute(() -> login.findActiveCredentials("nobody")).isEmpty());
        assertTrue(tx.execute(() -> login.findActiveCredentials(null)).isEmpty());
    }

    @Test
    void loginIsNotFooledByInjectionAttempts() {
        assertTrue(tx.execute(() -> login.findActiveCredentials("admin' OR '1'='1")).isEmpty());
        assertTrue(tx.execute(() -> login.findActiveCredentials("x'; DROP TABLE users; --")).isEmpty());
        assertTrue(tx.execute(() -> login.findActiveCredentials("admin")).isPresent());
    }

    // ---- search ----

    private void saveSearchData() {
        Bug crash = saveBug(project, "Crash on save", Severity.CRITICAL);
        crash.setPriority(Priority.HIGH);
        crash.assignTo(developer, admin);
        saveChanges(crash);

        Bug login = saveBug(project, "Login button misaligned", Severity.TRIVIAL);
        login.setSource(BugSource.GITHUB);
        saveChanges(login);

        saveBug(otherProject, "Report export fails", Severity.MAJOR);
        saveBug(project, "100% CPU usage", Severity.MAJOR);

        setDates(crash, LocalDateTime.of(2026, 1, 10, 10, 0), null);
        setDates(login, LocalDateTime.of(2026, 1, 12, 23, 30), null);
        setDates(bugs(otherProject), LocalDateTime.of(2026, 1, 15, 9, 0), null);
        setDates(bugs(project, "100% CPU usage"), LocalDateTime.of(2026, 1, 20, 9, 0), null);
    }

    private Bug bugs(Project in) {
        return tx.execute(() -> bugs.findByProject(in.getProjectId()).get(0));
    }

    private Bug bugs(Project in, String title) {
        return tx.execute(() -> bugs.findByProject(in.getProjectId()).stream()
                .filter(bug -> bug.getTitle().equals(title)).findFirst().orElseThrow());
    }

    @Test
    void anEmptyFilterReturnsEveryBugNewestFirst() {
        saveSearchData();
        assertEquals(List.of("100% CPU usage", "Report export fails", "Login button misaligned", "Crash on save"),
                titlesOf(BugFilter.none()));
    }

    @Test
    void singleConditionsNarrowTheResult() {
        saveSearchData();
        assertEquals(List.of("Report export fails"), titlesOf(BugFilter.none().withProject(otherProject.getProjectId())));
        assertEquals(List.of("Crash on save"), titlesOf(BugFilter.none().withStatus(BugStatus.ASSIGNED)));
        assertEquals(List.of("Crash on save"), titlesOf(BugFilter.none().withSeverity(Severity.CRITICAL)));
        assertEquals(List.of("Crash on save"), titlesOf(BugFilter.none().withPriority(Priority.HIGH)));
        assertEquals(List.of("Crash on save"), titlesOf(BugFilter.none().withAssignee(developer.getUserId())));
        assertEquals(List.of("Login button misaligned"), titlesOf(BugFilter.none().withSource(BugSource.GITHUB)));
    }

    @Test
    void conditionsCanBeCombined() {
        saveSearchData();
        BugFilter filter = BugFilter.none().withProject(project.getProjectId()).withSeverity(Severity.MAJOR);
        assertEquals(List.of("100% CPU usage"), titlesOf(filter));
        assertTrue(titlesOf(filter.withStatus(BugStatus.CLOSED)).isEmpty());
    }

    @Test
    void titleSearchIgnoresCaseAndTreatsWildcardsLiterally() {
        saveSearchData();
        assertEquals(List.of("Login button misaligned"), titlesOf(BugFilter.none().withTitleContains("LOGIN")));
        assertEquals(List.of("100% CPU usage"), titlesOf(BugFilter.none().withTitleContains("100%")));
        assertEquals(List.of("100% CPU usage"), titlesOf(BugFilter.none().withTitleContains("%")));
        assertTrue(titlesOf(BugFilter.none().withTitleContains("_")).isEmpty());
        assertTrue(titlesOf(BugFilter.none().withTitleContains("x' OR '1'='1")).isEmpty());
    }

    @Test
    void dateRangeIncludesTheWholeLastDay() {
        saveSearchData();
        BugFilter filter = BugFilter.none()
                .withCreatedFrom(LocalDate.of(2026, 1, 11)).withCreatedTo(LocalDate.of(2026, 1, 12));
        assertEquals(List.of("Login button misaligned"), titlesOf(filter));
        assertEquals(List.of("Login button misaligned", "Crash on save"),
                titlesOf(BugFilter.none().withCreatedTo(LocalDate.of(2026, 1, 12))));
    }

    @Test
    void searchSeesBugsSavedInTheSameTransaction() {
        int count = tx.execute(() -> {
            bugs.save(new Bug(project, tester, "Fresh bug", "Text", Severity.MINOR));
            return search.search(BugFilter.none().withTitleContains("fresh")).size();
        });
        assertEquals(1, count);
    }

    // ---- reports ----

    private void saveReportData() {
        Bug assigned = saveBug(project, "Assigned bug", Severity.MAJOR);
        assigned.setPriority(Priority.HIGH);
        assigned.assignTo(developer, admin);
        saveChanges(assigned);

        Bug closed = saveBug(project, "Closed bug", Severity.MAJOR);
        closed.setPriority(Priority.MEDIUM);
        closeThroughLifecycle(closed, developer);
        saveChanges(closed);

        Bug fresh = saveBug(project, "Fresh bug", Severity.MINOR);

        Bug other = saveBug(otherProject, "Other project bug", Severity.MINOR);
        other.setPriority(Priority.LOW);
        other.assignTo(otherDeveloper, admin);
        saveChanges(other);

        setDates(assigned, LocalDateTime.of(2026, 2, 1, 8, 0), null);
        setDates(closed, LocalDateTime.of(2026, 2, 1, 8, 0), LocalDateTime.of(2026, 2, 3, 8, 0));
        setDates(fresh, LocalDateTime.of(2026, 2, 2, 8, 0), null);
        setDates(other, LocalDateTime.of(2026, 2, 2, 9, 0), null);
    }

    @Test
    void countsPerStatusIncludeEveryStatus() {
        saveReportData();
        Map<BugStatus, Long> counts = tx.execute(() -> reports.countByStatus(project.getProjectId()));
        assertEquals(BugStatus.values().length, counts.size());
        assertEquals(1L, counts.get(BugStatus.NEW));
        assertEquals(1L, counts.get(BugStatus.ASSIGNED));
        assertEquals(1L, counts.get(BugStatus.CLOSED));
        assertEquals(0L, counts.get(BugStatus.REOPENED));

        Map<BugStatus, Long> all = tx.execute(() -> reports.countByStatus(null));
        assertEquals(2L, all.get(BugStatus.ASSIGNED));
    }

    @Test
    void countsPerPriorityIgnoreBugsWithoutPriority() {
        saveReportData();
        Map<Priority, Long> counts = tx.execute(() -> reports.countByPriority(project.getProjectId()));
        assertEquals(1L, counts.get(Priority.HIGH));
        assertEquals(1L, counts.get(Priority.MEDIUM));
        assertEquals(0L, counts.get(Priority.LOW));
        assertEquals(1L, tx.execute(() -> reports.countByPriority(null)).get(Priority.LOW));
    }

    @Test
    void countsPerDeveloperListTheBusiestFirst() {
        saveReportData();
        Map<String, Long> inProject = tx.execute(() -> reports.countByDeveloper(project.getProjectId()));
        assertEquals(List.of("Dev One"), List.copyOf(inProject.keySet()));
        assertEquals(2L, inProject.get("Dev One"));

        Map<String, Long> overall = tx.execute(() -> reports.countByDeveloper(null));
        assertEquals(List.of("Dev One", "Dev Two"), List.copyOf(overall.keySet()));
        assertEquals(1L, overall.get("Dev Two"));
    }

    @Test
    void trendCountsBugsOpenedAndClosedPerDay() {
        saveReportData();
        List<TrendPoint> trend = tx.execute(() -> reports.openVersusClosedTrend(project.getProjectId()));
        assertEquals(List.of(
                new TrendPoint(LocalDate.of(2026, 2, 1), 2, 0),
                new TrendPoint(LocalDate.of(2026, 2, 2), 1, 0),
                new TrendPoint(LocalDate.of(2026, 2, 3), 0, 1)), trend);
    }

    @Test
    void averageResolutionTimeUsesClosedBugsOnly() {
        saveReportData();
        assertEquals(Duration.ofHours(48),
                tx.execute(() -> reports.averageResolutionTime(project.getProjectId())).orElseThrow());
        assertTrue(tx.execute(() -> reports.averageResolutionTime(otherProject.getProjectId())).isEmpty());
    }

    @Test
    void reportsOfAnEmptyDatabaseAreEmptyButComplete() {
        assertEquals(0L, tx.execute(() -> reports.countByStatus(null)).get(BugStatus.NEW));
        assertTrue(tx.execute(() -> reports.countByDeveloper(null)).isEmpty());
        assertTrue(tx.execute(() -> reports.openVersusClosedTrend(null)).isEmpty());
        assertTrue(tx.execute(() -> reports.averageResolutionTime(null)).isEmpty());
    }
}