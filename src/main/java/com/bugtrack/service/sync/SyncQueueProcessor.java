package com.bugtrack.service.sync;

import com.bugtrack.domain.model.Bug;
import com.bugtrack.domain.model.Comment;
import com.bugtrack.domain.model.ExternalComment;
import com.bugtrack.domain.model.ExternalIssue;
import com.bugtrack.domain.model.GitHubLink;
import com.bugtrack.domain.model.QueueStatus;
import com.bugtrack.domain.model.SyncDirection;
import com.bugtrack.domain.model.SyncLog;
import com.bugtrack.domain.model.SyncOutcome;
import com.bugtrack.domain.model.SyncQueueItem;
import com.bugtrack.domain.strategy.LabelMappingStrategy;
import com.bugtrack.integration.gateway.GatewayException;
import com.bugtrack.integration.gateway.IssueWriter;
import com.bugtrack.integration.gateway.RepositoryRef;
import com.bugtrack.repository.BugRepository;
import com.bugtrack.repository.SyncLogRepository;
import com.bugtrack.repository.SyncQueueRepository;
import com.bugtrack.repository.TransactionManager;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Sends the queued updates to GitHub (FR-16, FR-17, FR-19, FR-21). Each update runs in its own
 * transaction: the GitHub call comes first and the local change after it, so an error leaves
 * nothing half-done. A failed update stays in the queue and is retried on the next run until
 * {@link SyncActions#MAX_RETRIES}; a permanent error gives up at once (NFR-8).
 */
public class SyncQueueProcessor {

    private final TransactionManager transactions;
    private final IssueWriter writer;
    private final BugRepository bugs;
    private final SyncQueueRepository queue;
    private final SyncLogRepository logs;
    private final LabelMappingStrategy labels;

    /**
     * Creates the processor.
     *
     * @param transactions the transaction manager
     * @param writer       the gateway that writes to GitHub
     * @param bugs         the bug repository
     * @param queue        the queue repository
     * @param logs         the sync log repository
     * @param labels       maps severity and status to labels
     */
    public SyncQueueProcessor(TransactionManager transactions, IssueWriter writer, BugRepository bugs,
                              SyncQueueRepository queue, SyncLogRepository logs, LabelMappingStrategy labels) {
        this.transactions = transactions;
        this.writer = writer;
        this.bugs = bugs;
        this.queue = queue;
        this.logs = logs;
        this.labels = labels;
    }

    /**
     * Pushes every waiting update of a link, oldest first.
     *
     * @param link the linked repository
     * @param ref  the repository and its token
     * @return how many updates were pushed and how many failed
     */
    public SyncResult process(GitHubLink link, RepositoryRef ref) {
        List<int[]> pending = transactions.execute(() -> queue.findPending(link.getLinkId()).stream()
                .map(item -> new int[] {item.getQueueId(), item.getBug().getBugId()}).toList());
        Set<Integer> blockedBugs = new HashSet<>();
        int pushed = 0;
        int failed = 0;
        for (int[] entry : pending) {
            int itemId = entry[0];
            int bugId = entry[1];
            if (blockedBugs.contains(bugId)) {
                continue;
            }
            try {
                transactions.run(() -> runOne(link, ref, itemId));
                pushed++;
            } catch (GatewayException e) {
                recordFailure(link, itemId, e.getMessage(), e.isRetryable());
                failed++;
                if (e.isRetryable()) {
                    blockedBugs.add(bugId);
                }
            } catch (RuntimeException e) {
                recordFailure(link, itemId, "Unexpected error: " + e.getMessage(), true);
                failed++;
                blockedBugs.add(bugId);
            }
        }
        return new SyncResult(0, 0, 0, 0, 0, pushed, failed);
    }

    private void runOne(GitHubLink link, RepositoryRef ref, int itemId) {
        SyncQueueItem item = find(link, itemId);
        if (item == null) {
            return;
        }
        Bug bug = item.getBug();
        String note = execute(ref, item, bug);
        item.markDone();
        queue.save(item);
        logs.save(new SyncLog(link, bug, SyncDirection.PUSH, SyncOutcome.SUCCESS, note));
    }

    private String execute(RepositoryRef ref, SyncQueueItem item, Bug bug) {
        Integer number = bug.getGithubIssueNumber();
        String action = item.getAction();
        if (SyncActions.CREATE_ISSUE.equals(action)) {
            if (number != null) {
                return "Skipped: BT-" + bug.getBugId() + " is already linked to issue #" + number;
            }
            ExternalIssue created = writer.createIssue(ref, bug.getTitle(), issueBody(bug),
                    labels.labelsFor(bug.getSeverity(), bug.getStatus()));
            bug.linkToGitHubIssue(created.number(), created.url());
            bug.recordGitHubIssueState(true);
            bugs.save(bug);
            return "Pushed BT-" + bug.getBugId() + " as issue #" + created.number();
        }
        if (number == null) {
            return "Skipped " + action + ": BT-" + bug.getBugId() + " is not linked to a GitHub issue";
        }
        if (SyncActions.SET_LABELS.equals(action)) {
            writer.setLabels(ref, number, labels.labelsFor(bug.getSeverity(), bug.getStatus()));
            return "Updated labels of issue #" + number;
        }
        if (SyncActions.STATUS_COMMENT.equals(action)) {
            writer.addComment(ref, number, SyncActions.BOT_PREFIX + item.getPayload());
            return "Commented the status change on issue #" + number;
        }
        if (SyncActions.SET_STATE.equals(action)) {
            boolean open = "open".equals(item.getPayload());
            writer.setIssueOpen(ref, number, open);
            bug.recordGitHubIssueState(open);
            bugs.save(bug);
            return (open ? "Reopened" : "Closed") + " issue #" + number;
        }
        if (SyncActions.ADD_COMMENT.equals(action)) {
            return pushComment(ref, number, item, bug);
        }
        throw new IllegalStateException("Unknown sync action: " + action);
    }

    private String pushComment(RepositoryRef ref, int number, SyncQueueItem item, Bug bug) {
        int commentId = Integer.parseInt(item.getPayload());
        Comment comment = bug.getComments().stream()
                .filter(candidate -> candidate.getCommentId() != null && candidate.getCommentId() == commentId)
                .findFirst().orElse(null);
        if (comment == null || comment.getGithubCommentId() != null) {
            return "Skipped: the comment is already on GitHub";
        }
        ExternalComment posted = writer.addComment(ref, number, SyncActions.BOT_PREFIX
                + comment.getAuthorDisplayName() + ": " + comment.getBody());
        comment.linkToGitHubComment(posted.id());
        bugs.save(bug);
        return "Copied a comment to issue #" + number;
    }

    private static String issueBody(Bug bug) {
        StringBuilder body = new StringBuilder(bug.getDescription());
        if (bug.getStepsToReproduce() != null) {
            body.append("\n\n**Steps to reproduce**\n").append(bug.getStepsToReproduce());
        }
        if (bug.getEnvironment() != null) {
            body.append("\n\n**Environment:** ").append(bug.getEnvironment());
        }
        return body.append("\n\n_Reported in BugTrack as BT-").append(bug.getBugId()).append("_").toString();
    }

    private void recordFailure(GitHubLink link, int itemId, String message, boolean retryable) {
        transactions.run(() -> {
            SyncQueueItem item = find(link, itemId);
            if (item == null) {
                return;
            }
            item.recordFailure(retryable ? SyncActions.MAX_RETRIES : 0);
            queue.save(item);
            String prefix = item.getStatus() == QueueStatus.FAILED ? "Gave up on " : "Will retry ";
            logs.save(new SyncLog(link, item.getBug(), SyncDirection.PUSH, SyncOutcome.FAILED,
                    prefix + item.getAction() + ": " + message));
        });
    }

    private SyncQueueItem find(GitHubLink link, int itemId) {
        return queue.findPending(link.getLinkId()).stream()
                .filter(candidate -> candidate.getQueueId() == itemId)
                .findFirst().orElse(null);
    }
}