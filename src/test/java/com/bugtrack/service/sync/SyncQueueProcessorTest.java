package com.bugtrack.service.sync;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.bugtrack.domain.model.Bug;
import com.bugtrack.domain.model.Comment;
import com.bugtrack.domain.model.ExternalComment;
import com.bugtrack.domain.model.ExternalIssue;
import com.bugtrack.domain.model.QueueStatus;
import com.bugtrack.domain.model.SyncOutcome;
import com.bugtrack.domain.model.SyncQueueItem;
import com.bugtrack.integration.gateway.GatewayException;
import com.bugtrack.testsupport.SyncFixture;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SyncQueueProcessorTest {

    private SyncFixture f;
    private SyncQueueProcessor processor;

    @BeforeEach
    void setUp() {
        f = new SyncFixture();
        f.publisher.subscribe(new SyncEventListener(f.tx, f.links, f.base.bugs, f.queue, f.logs));
        f.setAutoPush(true);
        processor = new SyncQueueProcessor(f.tx, f.gateway, f.base.bugs, f.queue, f.logs, f.labels);
    }

    @AfterEach
    void tearDown() {
        f.close();
    }

    private void enqueue(int bugId, String action, String payload) {
        f.tx.run(() -> f.queue.save(new SyncQueueItem(f.link,
                f.base.bugs.findById(bugId).orElseThrow(), action, payload)));
    }

    @Test
    void autoPushCreatesTheIssueAndLinksTheBug() {
        Bug bug = f.reportLocalBug("Crash on save");
        assertEquals(1, f.pending().size());
        assertEquals(SyncActions.CREATE_ISSUE, f.pending().get(0).getAction());

        SyncResult result = processor.process(f.link, f.ref);

        assertEquals(1, result.pushed());
        assertEquals(0, result.failed());
        ExternalIssue issue = f.gateway.issue(1);
        assertEquals("Crash on save", issue.title());
        assertTrue(issue.labels().contains("bugtrack"));
        Bug linked = f.reload(bug.getBugId());
        assertEquals(1, linked.getGithubIssueNumber());
        assertTrue(linked.getGithubIssueOpen());
        assertTrue(f.pending().isEmpty());
    }

    @Test
    void statusChangesPushLabelsAndAComment() {
        Bug bug = f.reportLocalBug("Crash on save");
        processor.process(f.link, f.ref);
        f.bugService.assignBug(f.admin, bug.getBugId(), f.developer.getUserId());
        assertEquals(2, f.pending().size());

        SyncResult result = processor.process(f.link, f.ref);

        assertEquals(2, result.pushed());
        assertTrue(f.gateway.issue(1).labels().contains("status:assigned"));
        List<ExternalComment> comments = f.gateway.commentsOf(1);
        assertEquals(1, comments.size());
        assertTrue(comments.get(0).body().startsWith(SyncActions.BOT_PREFIX));
        assertTrue(comments.get(0).body().contains("assigned"));
    }

    @Test
    void theIssueIsClosedAndReopenedWithTheBug() {
        Bug bug = f.reportLocalBug("Crash on save");
        processor.process(f.link, f.ref);

        enqueue(bug.getBugId(), SyncActions.SET_STATE, "closed");
        processor.process(f.link, f.ref);
        assertFalse(f.gateway.issue(1).open());
        assertFalse(f.reload(bug.getBugId()).getGithubIssueOpen());

        enqueue(bug.getBugId(), SyncActions.SET_STATE, "open");
        processor.process(f.link, f.ref);
        assertTrue(f.gateway.issue(1).open());
        assertTrue(f.reload(bug.getBugId()).getGithubIssueOpen());
    }

    @Test
    void commentsAreCopiedOnceAndRememberTheirGitHubId() {
        Bug bug = f.reportLocalBug("Crash on save");
        processor.process(f.link, f.ref);
        f.bugService.addComment(f.tester, bug.getBugId(), "Please retest");

        processor.process(f.link, f.ref);

        List<ExternalComment> comments = f.gateway.commentsOf(1);
        assertEquals(1, comments.size());
        assertTrue(comments.get(0).body().startsWith(SyncActions.BOT_PREFIX));
        assertTrue(comments.get(0).body().contains("Please retest"));
        Comment local = f.reload(bug.getBugId()).getComments().get(0);
        assertEquals(comments.get(0).id(), local.getGithubCommentId());

        processor.process(f.link, f.ref);
        assertEquals(1, f.gateway.commentsOf(1).size());
    }

    @Test
    void aRetryableFailureStaysQueuedAndIsRetried() {
        f.reportLocalBug("Crash on save");
        f.gateway.failNext(new GatewayException("GitHub is down", true));

        SyncResult first = processor.process(f.link, f.ref);

        assertEquals(1, first.failed());
        assertEquals(1, f.pending().size());
        assertEquals(1, f.pending().get(0).getRetryCount());
        assertEquals(QueueStatus.PENDING, f.pending().get(0).getStatus());

        SyncResult second = processor.process(f.link, f.ref);

        assertEquals(1, second.pushed());
        assertTrue(f.pending().isEmpty());
        assertTrue(f.log().stream().anyMatch(entry -> entry.getOutcome() == SyncOutcome.FAILED
                && entry.getMessage().contains("Will retry")));
    }

    @Test
    void aPermanentFailureGivesUpAtOnce() {
        f.reportLocalBug("Crash on save");
        f.gateway.failNext(new GatewayException("Bad credentials", false));

        SyncResult result = processor.process(f.link, f.ref);

        assertEquals(1, result.failed());
        assertTrue(f.pending().isEmpty());
        assertTrue(f.log().stream().anyMatch(entry -> entry.getMessage().contains("Gave up")));
    }

    @Test
    void aFailedCreateHoldsBackLaterUpdatesOfTheSameBug() {
        Bug bug = f.reportLocalBug("Crash on save");
        f.bugService.addComment(f.tester, bug.getBugId(), "Seen again");
        assertEquals(2, f.pending().size());
        f.gateway.failNext(new GatewayException("down", true));

        processor.process(f.link, f.ref);
        assertEquals(2, f.pending().size());

        processor.process(f.link, f.ref);
        assertTrue(f.pending().isEmpty());
        assertEquals(1, f.gateway.commentsOf(1).size());
    }

    @Test
    void retriesStopAfterTheLimit() {
        f.reportLocalBug("Crash on save");
        for (int i = 0; i < SyncActions.MAX_RETRIES; i++) {
            f.gateway.failNext(new GatewayException("down", true));
            processor.process(f.link, f.ref);
        }

        assertTrue(f.pending().isEmpty());
        assertEquals((long) SyncActions.MAX_RETRIES, f.gateway.count("createIssue"));
        assertTrue(f.log().stream().anyMatch(entry -> entry.getMessage().contains("Gave up")));
    }

    @Test
    void updatesForAnUnlinkedBugAreSkippedWithoutCallingGitHub() {
        f.setAutoPush(false);
        Bug bug = f.reportLocalBug("Local only");
        enqueue(bug.getBugId(), SyncActions.SET_LABELS, null);

        SyncResult result = processor.process(f.link, f.ref);

        assertEquals(1, result.pushed());
        assertEquals(0, f.gateway.calls().size());
        assertTrue(f.log().stream().anyMatch(entry -> entry.getMessage().contains("not linked")));
    }

    @Test
    void aLinkedBugIsNeverCreatedTwice() {
        Bug bug = f.reportLocalBug("Crash on save");
        processor.process(f.link, f.ref);
        enqueue(bug.getBugId(), SyncActions.CREATE_ISSUE, null);

        processor.process(f.link, f.ref);

        assertEquals(1L, f.gateway.count("createIssue"));
    }
}