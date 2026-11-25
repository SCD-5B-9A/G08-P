package com.bugtrack.domain.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class BugEntityTest {

    private final User admin = new Administrator("admin", "hash", "Admin User", null);
    private final User developer = new Developer("dev", "hash", "Dev User", null);
    private final User tester = new QATester("qa", "hash", "QA User", null);
    private final Project project = new Project("BugTrack", null, admin);

    private Bug newBug() {
        return new Bug(project, tester, "Crash on save", "The app crashes", Severity.MAJOR);
    }

    @Test
    void newBugStartsAsOpenNewLocalBug() {
        Bug bug = newBug();
        assertEquals(BugStatus.NEW, bug.getStatus());
        assertEquals(BugSource.LOCAL, bug.getSource());
        assertNull(bug.getPriority());
        assertNull(bug.getAssignee());
        assertTrue(bug.isOpen());
        assertTrue(bug.getComments().isEmpty());
    }

    @Test
    void requiredFieldsAreValidated() {
        assertThrows(IllegalArgumentException.class,
                () -> new Bug(null, tester, "Title", "Text", Severity.MINOR));
        assertThrows(IllegalArgumentException.class,
                () -> new Bug(project, tester, " ", "Text", Severity.MINOR));
        assertThrows(IllegalArgumentException.class,
                () -> new Bug(project, tester, "Title", "", Severity.MINOR));
        assertThrows(IllegalArgumentException.class,
                () -> new Bug(project, tester, "Title", "Text", null));
    }

    @Test
    void commentsAreAttachedToTheBug() {
        Bug bug = newBug();
        Comment comment = bug.addComment(developer, "Looking into it");
        assertSame(bug, comment.getBug());
        assertEquals("Dev User", comment.getAuthorDisplayName());
        assertEquals(BugSource.LOCAL, comment.getSource());
        assertEquals(1, bug.getComments().size());
    }

    @Test
    void gitHubCommentsShowTheGitHubAuthor() {
        Bug bug = newBug();
        Comment comment = bug.addGitHubComment("octocat", "Seen on GitHub too", 42L);
        assertEquals("octocat", comment.getAuthorDisplayName());
        assertEquals(BugSource.GITHUB, comment.getSource());
        assertEquals(42L, comment.getGithubCommentId());
    }

    @Test
    void blankCommentIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> newBug().addComment(developer, "  "));
    }
    @Test
    void localCommentCanBeLinkedToItsGitHubComment() {
        Comment comment = newBug().addComment(developer, "Fixed in the next build");
        assertNull(comment.getGithubCommentId());

        comment.linkToGitHubComment(99L);

        assertEquals(99L, comment.getGithubCommentId());
    }

    @Test
    void linkingToTheSameGitHubCommentTwiceIsHarmless() {
        Comment comment = newBug().addGitHubComment("octocat", "Seen on GitHub", 42L);

        comment.linkToGitHubComment(42L);

        assertEquals(42L, comment.getGithubCommentId());
    }

    @Test
    void linkingToADifferentGitHubCommentIsRejected() {
        Comment comment = newBug().addGitHubComment("octocat", "Seen on GitHub", 42L);

        assertThrows(IllegalStateException.class, () -> comment.linkToGitHubComment(43L));
        assertEquals(42L, comment.getGithubCommentId());
    }

    @Test
    void gitHubCommentIdMustBePositive() {
        Comment comment = newBug().addComment(developer, "Hello");

        assertThrows(IllegalArgumentException.class, () -> comment.linkToGitHubComment(0L));
        assertNull(comment.getGithubCommentId());
    }

    @Test
    void historyAndResolutionsAreRecorded() {
        Bug bug = newBug();
        bug.recordStatusChange(tester, null, BugStatus.NEW, "Reported");
        bug.addResolution(developer, "Null pointer", "Added a null check", "SaveService");
        assertEquals(1, bug.getStatusHistory().size());
        assertNull(bug.getStatusHistory().get(0).getOldStatus());
        assertEquals("Null pointer", bug.getResolutions().get(0).getRootCause());
    }

    @Test
    void collectionsCannotBeModifiedFromOutside() {
        Bug bug = newBug();
        assertThrows(UnsupportedOperationException.class, () -> bug.getComments().clear());
        assertThrows(UnsupportedOperationException.class, () -> bug.getStatusHistory().clear());
        assertThrows(UnsupportedOperationException.class, () -> bug.getResolutions().clear());
    }

    @Test
    void linkToGitHubIssueStoresNumberAndUrl() {
        Bug bug = newBug();
        bug.linkToGitHubIssue(7, "https://github.com/o/r/issues/7");
        assertEquals(7, bug.getGithubIssueNumber());
        assertEquals("https://github.com/o/r/issues/7", bug.getGithubIssueUrl());
    }
    @Test
    void gitHubIssueStateIsUnknownUntilRecorded() {
        Bug bug = newBug();
        assertNull(bug.getGithubIssueOpen());

        bug.recordGitHubIssueState(true);
        assertTrue(bug.getGithubIssueOpen());

        bug.recordGitHubIssueState(false);
        assertFalse(bug.getGithubIssueOpen());
    }

    @Test
    void recordingTheIssueStateDoesNotTouchTheLink() {
        Bug bug = newBug();
        bug.linkToGitHubIssue(7, "https://github.com/o/r/issues/7");

        bug.recordGitHubIssueState(false);

        assertEquals(7, bug.getGithubIssueNumber());
        assertEquals("https://github.com/o/r/issues/7", bug.getGithubIssueUrl());
    }

    @Test
    void queueItemFailsForGoodAfterTooManyRetries() {
        GitHubLink link = new GitHubLink(project, "o", "r", "enc");
        SyncQueueItem item = new SyncQueueItem(link, newBug(), "UPDATE_STATUS", "{}");
        assertEquals(QueueStatus.PENDING, item.getStatus());

        item.recordFailure(3);
        item.recordFailure(3);
        assertEquals(QueueStatus.PENDING, item.getStatus());
        assertEquals(2, item.getRetryCount());

        item.recordFailure(3);
        assertEquals(QueueStatus.FAILED, item.getStatus());
    }

    @Test
    void queueItemCanBeMarkedDone() {
        GitHubLink link = new GitHubLink(project, "o", "r", "enc");
        SyncQueueItem item = new SyncQueueItem(link, newBug(), "PUSH_BUG", null);
        item.markDone();
        assertEquals(QueueStatus.DONE, item.getStatus());
    }

    @Test
    void notificationsStartUnreadAndAreCutToFit() {
        Notification notification = new Notification(admin, null, "x".repeat(500));
        assertFalse(notification.isRead());
        assertEquals(Notification.MAX_MESSAGE_LENGTH, notification.getMessage().length());
        notification.markRead();
        assertTrue(notification.isRead());
    }
}