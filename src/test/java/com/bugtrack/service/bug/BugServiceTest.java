package com.bugtrack.service.bug;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import com.bugtrack.domain.exception.PermissionDeniedException;
import com.bugtrack.domain.factory.BugFactory;
import com.bugtrack.domain.model.Action;
import com.bugtrack.domain.model.Bug;
import com.bugtrack.domain.model.BugStatus;
import com.bugtrack.domain.model.Priority;
import com.bugtrack.domain.model.Project;
import com.bugtrack.domain.model.Severity;
import com.bugtrack.domain.model.User;
import com.bugtrack.domain.observer.BugEvent;
import com.bugtrack.domain.observer.BugEventListener;
import com.bugtrack.domain.observer.BugEventPublisher;
import com.bugtrack.domain.observer.BugEventType;
import com.bugtrack.domain.strategy.DefaultLabelMapping;
import com.bugtrack.domain.strategy.TitleSimilarityStrategy;
import com.bugtrack.repository.BugFilter;
import com.bugtrack.repository.jdbc.JdbcBugSearchRepository;
import com.bugtrack.service.NotFoundException;
import com.bugtrack.testsupport.ServiceFixture;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class BugServiceTest {

    private ServiceFixture fixture;
    private BugEventPublisher publisher;
    private BugService service;
    private User admin;
    private User developer;
    private User tester;
    private Project project;

    @BeforeEach
    void setUp() {
        fixture = new ServiceFixture();
        publisher = new BugEventPublisher();
        service = new BugService(fixture.tx, fixture.bugs, new JdbcBugSearchRepository(fixture.tx),
                fixture.projects, fixture.users, new BugFactory(new DefaultLabelMapping()),
                new TitleSimilarityStrategy(), publisher);
        admin = fixture.admin("admin");
        developer = fixture.developer("dev");
        tester = fixture.tester("qa");
        project = fixture.project("BugTrack", admin);
    }

    @AfterEach
    void tearDown() {
        fixture.close();
    }

    /** Finds a test user whose role allows an action, so the tests do not depend on the exact role table. */
    private User whoCan(Action action) {
        return Stream.of(tester, admin, developer).filter(u -> u.canPerform(action)).findFirst().orElseThrow();
    }

    private Bug report(String title) {
        return service.reportBug(whoCan(Action.REPORT_BUG), project.getProjectId(), title, "Details",
                null, null, null, Severity.MAJOR);
    }

    private Bug reportAndAssign(String title) {
        Bug bug = report(title);
        return service.assignBug(admin, bug.getBugId(), developer.getUserId());
    }

    private Bug resolved(String title) {
        int id = reportAndAssign(title).getBugId();
        service.startWork(developer, id);
        service.recordResolution(developer, id, "Missing check", "Added a check", "Login");
        return service.submitForQa(developer, id);
    }

    private int bugCount() {
        return fixture.tx.execute(() -> fixture.bugs.findByProject(project.getProjectId())).size();
    }

    @Test
    void aBugGoesThroughItsWholeLifecycle() {
        Bug bug = reportAndAssign("Login crashes");
        int id = bug.getBugId();
        assertEquals(BugStatus.ASSIGNED, bug.getStatus());
        assertEquals("dev", bug.getAssignee().getUsername());

        assertEquals(BugStatus.IN_PROGRESS, service.startWork(developer, id).getStatus());
        assertThrows(RuntimeException.class, () -> service.submitForQa(developer, id));

        assertNotNull(service.recordResolution(developer, id, "Missing check", "Added a check", "Login"));
        assertEquals(BugStatus.RESOLVED, service.submitForQa(developer, id).getStatus());
        assertEquals(BugStatus.VERIFIED, service.verifyFix(whoCan(Action.VERIFY_FIX), id).getStatus());

        Bug closed = service.closeBug(whoCan(Action.CLOSE_BUG), id);
        assertEquals(BugStatus.CLOSED, closed.getStatus());
        assertNotNull(closed.getClosedAt());

        fixture.tx.run(() -> {
            Bug details = service.getBugDetails(admin, id);
            assertEquals(1, details.getResolutions().size());
            assertTrue(details.getStatusHistory().size() >= 6);
        });
    }

    @Test
    void aResolvedBugCanBeReopenedOnlyWithAReason() {
        int id = resolved("Login crashes").getBugId();
        User verifier = whoCan(Action.VERIFY_FIX);

        assertThrows(RuntimeException.class, () -> service.reopenBug(verifier, id, null));
        assertEquals(BugStatus.REOPENED, service.reopenBug(verifier, id, "Still crashes").getStatus());
    }

    @Test
    void onlyTheAssignedDeveloperCanStartWork() {
        int id = reportAndAssign("Login crashes").getBugId();
        User other = fixture.developer("other");
        assertThrows(RuntimeException.class, () -> service.startWork(other, id));
    }

    @Test
    void rolesWithoutThePermissionAreRejected() {
        int id = reportAndAssign("Login crashes").getBugId();
        assertThrows(PermissionDeniedException.class, () -> service.assignBug(developer, id, developer.getUserId()));
        assertThrows(PermissionDeniedException.class, () -> service.setPriority(developer, id, Priority.values()[0]));
        assertThrows(PermissionDeniedException.class,
                () -> service.recordResolution(tester, id, "cause", "fix", null));
        assertThrows(IllegalArgumentException.class, () -> service.startWork(null, id));
    }

    @Test
    void bugsCanOnlyBeAssignedToActiveDevelopers() {
        int id = report("Login crashes").getBugId();
        User inactive = fixture.developer("gone");
        fixture.tx.run(() -> fixture.users.findById(inactive.getUserId()).orElseThrow().setActive(false));

        assertThrows(IllegalArgumentException.class, () -> service.assignBug(admin, id, tester.getUserId()));
        assertThrows(IllegalArgumentException.class, () -> service.assignBug(admin, id, inactive.getUserId()));
        assertThrows(NotFoundException.class, () -> service.assignBug(admin, id, 9999));
        assertThrows(NotFoundException.class, () -> service.assignBug(admin, 9999, developer.getUserId()));
    }

    @Test
    void reportsNeedAnExistingActiveProject() {
        User reporter = whoCan(Action.REPORT_BUG);
        assertThrows(NotFoundException.class,
                () -> service.reportBug(reporter, 9999, "Title", "Text", null, null, null, Severity.MAJOR));

        fixture.tx.run(() -> fixture.projects.findById(project.getProjectId()).orElseThrow().archive());
        assertThrows(RuntimeException.class, () -> report("Title"));
    }

    @Test
    void priorityAndSeverityCanBeChangedByTheRightRoles() {
        int id = report("Login crashes").getBugId();
        Severity other = Severity.values()[0] == Severity.MAJOR ? Severity.values()[1] : Severity.values()[0];

        assertEquals(Priority.values()[0], service.setPriority(admin, id, Priority.values()[0]).getPriority());
        assertEquals(other, service.setSeverity(whoCan(Action.SET_SEVERITY), id, other).getSeverity());
    }

    @Test
    void commentsAreAddedToTheBug() {
        int id = report("Login crashes").getBugId();
        service.addComment(developer, id, "Looking into it");

        fixture.tx.run(() -> {
            Bug details = service.getBugDetails(admin, id);
            assertEquals(1, details.getComments().size());
            assertEquals("Looking into it", details.getComments().get(0).getBody());
        });
        assertThrows(NotFoundException.class, () -> service.addComment(developer, 9999, "Hi"));
    }

    @Test
    void searchAndListingFindBugs() {
        report("Login crashes");
        report("Export fails");
        int assigned = reportAndAssign("Slow dashboard").getBugId();

        assertEquals(3, service.listBugs(tester, project.getProjectId()).size());
        assertEquals(1, service.listAssignedTo(developer).size());
        assertEquals(assigned, service.listAssignedTo(developer).get(0).getBugId());

        BugFilter byProject = BugFilter.none().withProject(project.getProjectId());
        assertEquals(3, service.search(tester, byProject).size());
        assertEquals(1, service.search(tester, byProject.withTitleContains("crash")).size());
        assertEquals(1, service.search(tester, byProject.withStatus(BugStatus.ASSIGNED)).size());
        assertEquals(3, service.search(tester, null).size());
    }

    @Test
    void similarTitlesAreReportedAsPossibleDuplicates() {
        Bug existing = report("Login page crashes on submit");
        List<Bug> similar = service.findPossibleDuplicates(tester, project.getProjectId(),
                "Login page crashes on submit button");
        assertEquals(1, similar.size());
        assertEquals(existing.getBugId(), similar.get(0).getBugId());
        assertTrue(service.findPossibleDuplicates(tester, project.getProjectId(), "Export report to CSV fails").isEmpty());
    }

    @Test
    void everyChangePublishesAnEventInsideAndAfterTheTransaction() {
        BugEventListener listener = mock(BugEventListener.class);
        publisher.subscribe(listener);

        report("Login crashes");
        ArgumentCaptor<BugEvent> created = ArgumentCaptor.forClass(BugEvent.class);
        verify(listener).onBugEvent(created.capture());
        verify(listener).afterCommit(any(BugEvent.class));
        assertEquals(BugEventType.CREATED, created.getValue().getType());

        service.assignBug(admin, report("Another bug").getBugId(), developer.getUserId());
        ArgumentCaptor<BugEvent> all = ArgumentCaptor.forClass(BugEvent.class);
        verify(listener, times(4)).onBugEvent(all.capture());
        BugEvent last = all.getAllValues().get(3);
        assertEquals(BugEventType.STATUS_CHANGED, last.getType());
        assertEquals(BugStatus.ASSIGNED, last.getNewStatus());
    }

    @Test
    void aListenerThatFailsRollsTheChangeBack() {
        BugEventListener listener = mock(BugEventListener.class);
        doThrow(new IllegalStateException("boom")).when(listener).onBugEvent(any(BugEvent.class));
        publisher.subscribe(listener);

        assertThrows(IllegalStateException.class, () -> report("Login crashes"));

        assertEquals(0, bugCount());
        verify(listener, never()).afterCommit(any(BugEvent.class));
    }
}