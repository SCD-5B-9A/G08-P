package com.bugtrack.service.sync;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.bugtrack.domain.model.Bug;
import com.bugtrack.domain.model.BugSource;
import com.bugtrack.domain.model.BugStatus;
import com.bugtrack.domain.model.Comment;
import com.bugtrack.domain.model.Project;
import com.bugtrack.domain.model.Severity;
import com.bugtrack.domain.model.StatusHistory;
import com.bugtrack.domain.model.SyncOutcome;
import com.bugtrack.domain.model.SyncQueueItem;
import com.bugtrack.domain.observer.BugEvent;
import com.bugtrack.testsupport.SyncFixture;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SyncEventListenerTest {

    private SyncFixture f;

    @BeforeEach
    void setUp() {
        f = new SyncFixture();
        f.publisher.subscribe(new SyncEventListener(f.tx, f.links, f.base.bugs, f.queue, f.logs));
    }

    @AfterEach
    void tearDown() {
        f.close();
    }

    private void linkToIssue(int bugId, int issueNumber) {
        f.tx.run(() -> {
            Bug bug = f.base.bugs.findById(bugId).orElseThrow();
            bug.linkToGitHubIssue(issueNumber, "https://github.com/octo/hello/issues/" + issueNumber);
            bug.recordGitHubIssueState(true);
            f.base.bugs.save(bug);
        });
    }

    private StatusHistory moveFromGitHub(int bugId, BugStatus target) {
        return f.tx.execute(() -> {
            Bug bug = f.base.bugs.findByIdWithDetails(bugId).orElseThrow();
            StatusHistory change = bug.changeStatusFromGitHub(target, "moved in test");
            f.base.bugs.save(bug);
            return change;
        });
    }

    @Test
    void newLocalBugsAreQueuedOnlyWhenAutoPushIsOn() {
        f.reportLocalBug("First");
        assertTrue(f.pending().isEmpty());

        f.setAutoPush(true);
        f.reportLocalBug("Second");

        assertEquals(1, f.pending().size());
        assertEquals(SyncActions.CREATE_ISSUE, f.pending().get(0).getAction());
        assertNull(f.pending().get(0).getPayload());
    }

    @Test
    void eventsFromGitHubAreNeverQueued() {
        f.setAutoPush(true);
        Bug bug = f.reportLocalBug("One");
        assertEquals(1, f.pending().size());

        f.publisher.publishAfterCommit(BugEvent.created(f.reload(bug.getBugId()), null, BugSource.GITHUB));

        assertEquals(1, f.pending().size());
    }

    @Test
    void projectsWithoutALinkQueueNothing() {
        f.setAutoPush(true);
        Project other = f.base.project("Other", f.admin);

        f.bugService.reportBug(f.tester, other.getProjectId(), "Other bug", "Details", null, null, null,
                Severity.MINOR);

        assertTrue(f.pending().isEmpty());
    }

    @Test
    void disabledSyncQueuesNothing() {
        f.setAutoPush(true);
        f.setSyncEnabled(false);

        f.reportLocalBug("Crash");

        assertTrue(f.pending().isEmpty());
    }

    @Test
    void linkedBugsQueueStatusChangesEvenWithoutAutoPush() {
        Bug bug = f.reportLocalBug("Crash");
        linkToIssue(bug.getBugId(), 5);

        f.bugService.assignBug(f.admin, bug.getBugId(), f.developer.getUserId());

        List<SyncQueueItem> pending = f.pending();
        assertEquals(2, pending.size());
        List<String> actions = pending.stream().map(SyncQueueItem::getAction).toList();
        assertTrue(actions.contains(SyncActions.SET_LABELS));
        assertTrue(actions.contains(SyncActions.STATUS_COMMENT));
        SyncQueueItem comment = pending.stream()
                .filter(item -> SyncActions.STATUS_COMMENT.equals(item.getAction())).findFirst().orElseThrow();
        assertTrue(comment.getPayload().contains("assigned"));
    }

    @Test
    void aReopenedBugQueuesAnIssueReopen() {
        Bug bug = f.reportLocalBug("Crash");
        linkToIssue(bug.getBugId(), 5);
        moveFromGitHub(bug.getBugId(), BugStatus.RESOLVED);
        StatusHistory reopened = moveFromGitHub(bug.getBugId(), BugStatus.REOPENED);

        f.publisher.publishAfterCommit(
                BugEvent.statusChanged(f.reload(bug.getBugId()), reopened, BugSource.LOCAL));

        SyncQueueItem state = f.pending().stream()
                .filter(item -> SyncActions.SET_STATE.equals(item.getAction())).findFirst().orElseThrow();
        assertEquals("open", state.getPayload());
    }

    @Test
    void commentsAreQueuedWithTheirId() {
        f.setAutoPush(true);
        Bug bug = f.reportLocalBug("Crash");

        Comment comment = f.bugService.addComment(f.tester, bug.getBugId(), "Please retest");

        SyncQueueItem item = f.pending().stream()
                .filter(candidate -> SyncActions.ADD_COMMENT.equals(candidate.getAction()))
                .findFirst().orElseThrow();
        assertEquals(String.valueOf(comment.getCommentId()), item.getPayload());
    }

    @Test
    void queuedChangesAreLogged() {
        f.setAutoPush(true);

        f.reportLocalBug("Crash");

        assertTrue(f.log().stream().anyMatch(entry -> entry.getOutcome() == SyncOutcome.QUEUED));
    }
}