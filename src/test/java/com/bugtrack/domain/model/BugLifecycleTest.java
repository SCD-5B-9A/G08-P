package com.bugtrack.domain.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.bugtrack.domain.exception.IllegalTransitionException;
import com.bugtrack.domain.exception.PermissionDeniedException;
import org.junit.jupiter.api.Test;

class BugLifecycleTest {

    private final User admin = new Administrator("admin", "hash", "Admin User", null);
    private final User developer = new Developer("dev", "hash", "Dev User", null);
    private final User otherDeveloper = new Developer("dev2", "hash", "Other Dev", null);
    private final User tester = new QATester("qa", "hash", "QA User", null);
    private final Project project = new Project("BugTrack", null, admin);

    private Bug newBug() {
        return new Bug(project, tester, "Crash on save", "The app crashes", Severity.MAJOR);
    }

    private Bug assignedBug() {
        Bug bug = newBug();
        bug.assignTo(developer, admin);
        return bug;
    }

    private Bug inProgressBug() {
        Bug bug = assignedBug();
        bug.changeStatus(BugStatus.IN_PROGRESS, developer, null);
        return bug;
    }

    private Bug resolvedBug() {
        Bug bug = inProgressBug();
        bug.addResolution(developer, "Null pointer", "Added a null check", "SaveService");
        bug.changeStatus(BugStatus.RESOLVED, developer, null);
        return bug;
    }

    private Bug verifiedBug() {
        Bug bug = resolvedBug();
        bug.changeStatus(BugStatus.VERIFIED, tester, null);
        return bug;
    }

    private Bug closedBug() {
        Bug bug = verifiedBug();
        bug.changeStatus(BugStatus.CLOSED, tester, null);
        return bug;
    }

    @Test
    void fullLifecycleWorksAndIsAudited() {
        Bug bug = newBug();
        bug.assignTo(developer, admin);
        assertEquals(BugStatus.ASSIGNED, bug.getStatus());
        assertSame(developer, bug.getAssignee());

        bug.changeStatus(BugStatus.IN_PROGRESS, developer, null);
        bug.addResolution(developer, "Null pointer", "Added a null check", "SaveService");
        bug.changeStatus(BugStatus.RESOLVED, developer, null);
        bug.changeStatus(BugStatus.VERIFIED, tester, null);
        assertTrue(bug.isOpen());

        StatusHistory last = bug.changeStatus(BugStatus.CLOSED, tester, null);
        assertEquals(BugStatus.CLOSED, bug.getStatus());
        assertFalse(bug.isOpen());
        assertNotNull(bug.getClosedAt());
        assertEquals(BugStatus.VERIFIED, last.getOldStatus());
        assertEquals(BugStatus.CLOSED, last.getNewStatus());
        assertSame(tester, last.getChangedBy());
        assertEquals(5, bug.getStatusHistory().size());
    }

    @Test
    void aBugCannotBeClosedWithoutQaVerification() {
        Bug resolved = resolvedBug();
        assertThrows(IllegalTransitionException.class,
                () -> resolved.changeStatus(BugStatus.CLOSED, tester, null));
        assertEquals(BugStatus.RESOLVED, resolved.getStatus());

        Bug inProgress = inProgressBug();
        assertThrows(IllegalTransitionException.class,
                () -> inProgress.changeStatus(BugStatus.CLOSED, tester, null));
    }

    @Test
    void stepsCannotBeSkipped() {
        Bug bug = newBug();
        assertThrows(IllegalTransitionException.class,
                () -> bug.changeStatus(BugStatus.IN_PROGRESS, developer, null));
        assertThrows(IllegalTransitionException.class,
                () -> bug.changeStatus(BugStatus.CLOSED, tester, null));
        assertEquals(BugStatus.NEW, bug.getStatus());
    }

    @Test
    void theWrongRoleCannotMakeAValidMove() {
        Bug bug = resolvedBug();
        assertThrows(PermissionDeniedException.class,
                () -> bug.changeStatus(BugStatus.VERIFIED, developer, null));
        assertThrows(PermissionDeniedException.class,
                () -> bug.changeStatus(BugStatus.VERIFIED, admin, null));
        assertEquals(BugStatus.RESOLVED, bug.getStatus());
    }

    @Test
    void onlyTheAssignedDeveloperCanStartWork() {
        Bug bug = assignedBug();
        assertThrows(PermissionDeniedException.class,
                () -> bug.changeStatus(BugStatus.IN_PROGRESS, otherDeveloper, null));
        assertThrows(PermissionDeniedException.class,
                () -> bug.changeStatus(BugStatus.IN_PROGRESS, admin, null));
        bug.changeStatus(BugStatus.IN_PROGRESS, developer, null);
        assertEquals(BugStatus.IN_PROGRESS, bug.getStatus());
    }

    @Test
    void submittingForQaNeedsARecordedResolution() {
        Bug bug = inProgressBug();
        assertThrows(IllegalTransitionException.class,
                () -> bug.changeStatus(BugStatus.RESOLVED, developer, null));
        bug.addResolution(developer, "Null pointer", "Added a null check", null);
        bug.changeStatus(BugStatus.RESOLVED, developer, null);
        assertEquals(BugStatus.RESOLVED, bug.getStatus());
    }

    @Test
    void reopeningNeedsAReasonAndSendsTheBugBackToADeveloper() {
        Bug bug = resolvedBug();
        assertThrows(IllegalArgumentException.class,
                () -> bug.changeStatus(BugStatus.REOPENED, tester, "  "));

        StatusHistory entry = bug.changeStatus(BugStatus.REOPENED, tester, "Still crashes");
        assertEquals(BugStatus.REOPENED, bug.getStatus());
        assertEquals("Still crashes", entry.getReason());

        bug.assignTo(otherDeveloper, admin);
        bug.changeStatus(BugStatus.IN_PROGRESS, otherDeveloper, null);
        assertSame(otherDeveloper, bug.getAssignee());
        assertEquals(BugStatus.IN_PROGRESS, bug.getStatus());
    }

    @Test
    void assignmentIsChecked() {
        Bug bug = newBug();
        assertThrows(IllegalArgumentException.class, () -> bug.assignTo(tester, admin));
        assertThrows(IllegalArgumentException.class, () -> bug.assignTo(null, admin));
        assertThrows(PermissionDeniedException.class, () -> bug.assignTo(developer, developer));
        assertThrows(IllegalArgumentException.class,
                () -> bug.changeStatus(BugStatus.ASSIGNED, admin, null));
        assertNull(bug.getAssignee());
        assertEquals(BugStatus.NEW, bug.getStatus());
    }

    @Test
    void anAssignedBugCanBeReassigned() {
        Bug bug = assignedBug();
        bug.assignTo(otherDeveloper, admin);
        assertSame(otherDeveloper, bug.getAssignee());
        assertEquals(BugStatus.ASSIGNED, bug.getStatus());
        assertEquals(2, bug.getStatusHistory().size());
    }

    @Test
    void aMissingActorIsRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> assignedBug().changeStatus(BugStatus.IN_PROGRESS, null, null));
    }

    @Test
    void closedBugsCannotBeChangedByUsers() {
        Bug bug = closedBug();
        assertThrows(IllegalTransitionException.class,
                () -> bug.changeStatus(BugStatus.REOPENED, tester, "Came back"));
    }

    @Test
    void closingAnIssueOnGitHubMovesTheBugToResolvedWithoutAUser() {
        Bug bug = inProgressBug();
        StatusHistory entry = bug.changeStatusFromGitHub(BugStatus.RESOLVED, "Issue closed on GitHub");
        assertEquals(BugStatus.RESOLVED, bug.getStatus());
        assertNull(entry.getChangedBy());
        assertEquals("Issue closed on GitHub", entry.getReason());

        Bug untouched = newBug();
        untouched.changeStatusFromGitHub(BugStatus.RESOLVED, "Issue closed on GitHub");
        assertEquals(BugStatus.RESOLVED, untouched.getStatus());
    }

    @Test
    void gitHubCanNeverVerifyOrCloseABug() {
        Bug bug = resolvedBug();
        assertThrows(IllegalTransitionException.class,
                () -> bug.changeStatusFromGitHub(BugStatus.CLOSED, "Issue closed"));
        assertThrows(IllegalTransitionException.class,
                () -> bug.changeStatusFromGitHub(BugStatus.VERIFIED, "Issue closed"));
        assertEquals(BugStatus.RESOLVED, bug.getStatus());
    }

    @Test
    void reopeningAnIssueOnGitHubReopensAClosedBug() {
        Bug bug = closedBug();
        assertNotNull(bug.getClosedAt());
        bug.changeStatusFromGitHub(BugStatus.REOPENED, "Issue reopened on GitHub");
        assertEquals(BugStatus.REOPENED, bug.getStatus());
        assertNull(bug.getClosedAt());
        assertTrue(bug.isOpen());
    }
}