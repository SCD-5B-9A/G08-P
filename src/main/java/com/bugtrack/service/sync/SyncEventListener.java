package com.bugtrack.service.sync;

import com.bugtrack.domain.model.Bug;
import com.bugtrack.domain.model.BugSource;
import com.bugtrack.domain.model.BugStatus;
import com.bugtrack.domain.model.GitHubLink;
import com.bugtrack.domain.model.StatusHistory;
import com.bugtrack.domain.model.SyncDirection;
import com.bugtrack.domain.model.SyncLog;
import com.bugtrack.domain.model.SyncOutcome;
import com.bugtrack.domain.model.SyncQueueItem;
import com.bugtrack.domain.observer.BugEvent;
import com.bugtrack.domain.observer.BugEventListener;
import com.bugtrack.repository.BugRepository;
import com.bugtrack.repository.GitHubLinkRepository;
import com.bugtrack.repository.SyncLogRepository;
import com.bugtrack.repository.SyncQueueRepository;
import com.bugtrack.repository.TransactionManager;
import java.util.List;
import java.util.Locale;

/**
 * The Observer that turns local bug events into queued GitHub updates (FR-16, FR-17, FR-19). It
 * acts only after the bug change has committed, in a transaction of its own, so nothing is queued
 * for a change that was rolled back. Events that came from GitHub are ignored, so a pulled change
 * is never pushed back (loop prevention).
 */
public class SyncEventListener implements BugEventListener {

    private final TransactionManager transactions;
    private final GitHubLinkRepository links;
    private final BugRepository bugs;
    private final SyncQueueRepository queue;
    private final SyncLogRepository logs;

    /**
     * Creates the listener.
     *
     * @param transactions the transaction manager
     * @param links        the link repository
     * @param bugs         the bug repository
     * @param queue        the queue repository
     * @param logs         the sync log repository
     */
    public SyncEventListener(TransactionManager transactions, GitHubLinkRepository links,
                             BugRepository bugs, SyncQueueRepository queue, SyncLogRepository logs) {
        this.transactions = transactions;
        this.links = links;
        this.bugs = bugs;
        this.queue = queue;
        this.logs = logs;
    }

    @Override
    public void onBugEvent(BugEvent event) {
        // Nothing happens inside the bug's own transaction; see afterCommit.
    }

    @Override
    public void afterCommit(BugEvent event) {
        if (event.getOrigin() == BugSource.GITHUB) {
            return;
        }
        int projectId = event.getBug().getProject().getProjectId();
        int bugId = event.getBug().getBugId();
        Integer commentId = event.getComment() == null ? null : event.getComment().getCommentId();
        transactions.run(() -> {
            GitHubLink link = links.findByProject(projectId).filter(GitHubLink::isSyncEnabled).orElse(null);
            Bug bug = bugs.findByIdWithDetails(bugId).orElse(null);
            if (link == null || bug == null) {
                return;
            }
            boolean linked = bug.getGithubIssueNumber() != null;
            if (!linked && !link.isAutoPush()) {
                return;
            }
            int queued = switch (event.getType()) {
                case CREATED -> linked ? 0 : enqueue(link, bug, SyncActions.CREATE_ISSUE, null);
                case STATUS_CHANGED -> enqueueStatusChange(link, bug, event);
                case COMMENT_ADDED -> commentId == null ? 0
                        : enqueue(link, bug, SyncActions.ADD_COMMENT, String.valueOf(commentId));
            };
            if (queued > 0) {
                logs.save(new SyncLog(link, bug, SyncDirection.PUSH, SyncOutcome.QUEUED,
                        "Queued " + queued + " update(s) for BT-" + bug.getBugId()));
            }
        });
    }

    private int enqueueStatusChange(GitHubLink link, Bug bug, BugEvent event) {
        BugStatus newStatus = event.getNewStatus();
        List<StatusHistory> history = bug.getStatusHistory();
        String reason = history.isEmpty() ? "" : history.get(history.size() - 1).getReason();
        String text = "Status changed from " + pretty(event.getOldStatus()) + " to " + pretty(newStatus)
                + (reason == null || reason.isBlank() ? "" : ": " + reason);
        int queued = enqueue(link, bug, SyncActions.SET_LABELS, null);
        queued += enqueue(link, bug, SyncActions.STATUS_COMMENT, text);
        if (newStatus == BugStatus.CLOSED) {
            queued += enqueue(link, bug, SyncActions.SET_STATE, "closed");
        } else if (newStatus == BugStatus.REOPENED) {
            queued += enqueue(link, bug, SyncActions.SET_STATE, "open");
        }
        return queued;
    }

    private int enqueue(GitHubLink link, Bug bug, String action, String payload) {
        queue.save(new SyncQueueItem(link, bug, action, payload));
        return 1;
    }

    private static String pretty(BugStatus status) {
        return status == null ? "none" : status.name().toLowerCase(Locale.ROOT).replace('_', ' ');
    }
}