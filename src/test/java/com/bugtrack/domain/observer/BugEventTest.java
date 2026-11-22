package com.bugtrack.domain.observer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.bugtrack.domain.model.Administrator;
import com.bugtrack.domain.model.Bug;
import com.bugtrack.domain.model.BugSource;
import com.bugtrack.domain.model.BugStatus;
import com.bugtrack.domain.model.Comment;
import com.bugtrack.domain.model.Developer;
import com.bugtrack.domain.model.Project;
import com.bugtrack.domain.model.QATester;
import com.bugtrack.domain.model.Severity;
import com.bugtrack.domain.model.StatusHistory;
import com.bugtrack.domain.model.User;
import org.junit.jupiter.api.Test;

class BugEventTest {

    private final User admin = new Administrator("admin", "hash", "Admin User", null);
    private final User developer = new Developer("dev", "hash", "Dev User", null);
    private final User tester = new QATester("qa", "hash", "QA User", null);
    private final Project project = new Project("BugTrack", null, admin);
    private final Bug bug = new Bug(project, tester, "Crash on save", "The app crashes", Severity.MAJOR);

    @Test
    void createdEventDescribesANewBug() {
        BugEvent event = BugEvent.created(bug, tester, BugSource.LOCAL);
        assertEquals(BugEventType.CREATED, event.getType());
        assertSame(bug, event.getBug());
        assertNull(event.getOldStatus());
        assertEquals(BugStatus.NEW, event.getNewStatus());
        assertSame(tester, event.getActor());
        assertEquals(BugSource.LOCAL, event.getOrigin());
    }

    @Test
    void statusChangedEventCopiesTheAuditEntry() {
        bug.assignTo(developer, admin);
        StatusHistory change = bug.getStatusHistory().get(0);

        BugEvent event = BugEvent.statusChanged(bug, change, BugSource.LOCAL);

        assertEquals(BugEventType.STATUS_CHANGED, event.getType());
        assertEquals(BugStatus.NEW, event.getOldStatus());
        assertEquals(BugStatus.ASSIGNED, event.getNewStatus());
        assertSame(admin, event.getActor());
    }

    @Test
    void changesFromGitHubCarryTheGitHubOrigin() {
        bug.changeStatusFromGitHub(BugStatus.RESOLVED, "Issue closed on GitHub");
        StatusHistory change = bug.getStatusHistory().get(0);

        BugEvent event = BugEvent.statusChanged(bug, change, BugSource.GITHUB);

        assertEquals(BugSource.GITHUB, event.getOrigin());
        assertNull(event.getActor());
        assertEquals(BugStatus.RESOLVED, event.getNewStatus());
    }

    @Test
    void commentEventTakesItsOriginFromTheComment() {
        Comment local = bug.addComment(developer, "Looking into it");
        Comment remote = bug.addGitHubComment("octocat", "Seen on GitHub", 42L);

        assertEquals(BugSource.LOCAL, BugEvent.commentAdded(bug, local).getOrigin());
        BugEvent fromGitHub = BugEvent.commentAdded(bug, remote);
        assertEquals(BugSource.GITHUB, fromGitHub.getOrigin());
        assertSame(remote, fromGitHub.getComment());
        assertEquals(BugEventType.COMMENT_ADDED, fromGitHub.getType());
    }

    @Test
    void eventsRequireABugAndAnOrigin() {
        assertThrows(NullPointerException.class, () -> BugEvent.created(null, tester, BugSource.LOCAL));
        assertThrows(NullPointerException.class, () -> BugEvent.created(bug, tester, null));
    }
}