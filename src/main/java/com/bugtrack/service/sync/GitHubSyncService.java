package com.bugtrack.service.sync;

import com.bugtrack.domain.model.Action;
import com.bugtrack.domain.model.Bug;
import com.bugtrack.domain.model.ExternalIssue;
import com.bugtrack.domain.model.GitHubLink;
import com.bugtrack.domain.model.SyncDirection;
import com.bugtrack.domain.model.SyncLog;
import com.bugtrack.domain.model.SyncOutcome;
import com.bugtrack.domain.model.SyncQueueItem;
import com.bugtrack.domain.model.User;
import com.bugtrack.integration.gateway.GatewayException;
import com.bugtrack.integration.gateway.IssueReader;
import com.bugtrack.integration.gateway.RepositoryRef;
import com.bugtrack.repository.BugRepository;
import com.bugtrack.repository.GitHubLinkRepository;
import com.bugtrack.repository.SyncLogRepository;
import com.bugtrack.repository.SyncQueueRepository;
import com.bugtrack.repository.TransactionManager;
import com.bugtrack.service.DuplicateException;
import com.bugtrack.service.NotFoundException;
import com.bugtrack.service.Permissions;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.locks.ReentrantLock;

/**
 * The entry point of the GitHub synchronization (FR-14 to FR-21). One run pushes the queued
 * updates, then reads the issues changed since the last successful run, imports new ones and
 * applies GitHub's changes to linked bugs. Every run is logged. A single lock keeps the background
 * poll, "Sync now" and manual pushes from running at the same time.
 */
public class GitHubSyncService implements ProjectSyncRunner{

    private static final Duration OVERLAP = Duration.ofMinutes(2);

    private final ReentrantLock lock = new ReentrantLock();
    private final TransactionManager transactions;
    private final GitHubLinkService linkService;
    private final IssueReader reader;
    private final GitHubLinkRepository links;
    private final SyncQueueRepository queue;
    private final SyncLogRepository logs;
    private final BugRepository bugs;
    private final GitHubIssueImporter importer;
    private final GitHubChangePuller puller;
    private final SyncQueueProcessor processor;

    /**
     * Creates the service.
     *
     * @param transactions the transaction manager
     * @param linkService  gives the repository and decrypted token of a link
     * @param reader       the gateway that reads from GitHub
     * @param links        the link repository
     * @param queue        the queue repository
     * @param logs         the sync log repository
     * @param bugs         the bug repository
     * @param importer     imports new issues
     * @param puller       applies GitHub's changes
     * @param processor    pushes queued updates
     */
    public GitHubSyncService(TransactionManager transactions, GitHubLinkService linkService,
                             IssueReader reader, GitHubLinkRepository links, SyncQueueRepository queue,
                             SyncLogRepository logs, BugRepository bugs, GitHubIssueImporter importer,
                             GitHubChangePuller puller, SyncQueueProcessor processor) {
        this.transactions = transactions;
        this.linkService = linkService;
        this.reader = reader;
        this.links = links;
        this.queue = queue;
        this.logs = logs;
        this.bugs = bugs;
        this.importer = importer;
        this.puller = puller;
        this.processor = processor;
    }

    /**
     * Runs a synchronization now ("Sync now").
     *
     * @param actor     the manager
     * @param projectId the project
     * @return what the run did
     * @throws NotFoundException if the project has no GitHub link
     */
    public SyncResult syncNow(User actor, int projectId) {
        Permissions.require(actor, Action.SYNC_GITHUB);
        return synchronize(projectId, true);
    }

    /**
     * Runs a synchronization for the background poll. It does nothing when the project has no
     * link or synchronization is switched off.
     *
     * @param projectId the project
     * @return what the run did
     */
    public SyncResult runSync(int projectId) {
        return synchronize(projectId, false);
    }

    /**
     * Pushes one bug to GitHub as a new issue, now.
     *
     * @param actor the manager
     * @param bugId the bug
     * @throws NotFoundException  if the bug or the link does not exist
     * @throws DuplicateException if the bug is already linked to an issue
     */
    public void pushBug(User actor, int bugId) {
        Permissions.require(actor, Action.PUSH_TO_GITHUB);
        lock.lock();
        try {
            GitHubLink link = transactions.execute(() -> {
                Bug bug = bugs.findById(bugId)
                        .orElseThrow(() -> new NotFoundException("Bug not found: " + bugId));
                if (bug.getGithubIssueNumber() != null) {
                    throw new DuplicateException("BT-" + bugId + " is already linked to GitHub issue #"
                            + bug.getGithubIssueNumber());
                }
                GitHubLink found = links.findByProject(bug.getProject().getProjectId())
                        .orElseThrow(() -> new NotFoundException("The project of this bug has no GitHub link"));
                queue.save(new SyncQueueItem(found, bug, SyncActions.CREATE_ISSUE, null));
                logs.save(new SyncLog(found, bug, SyncDirection.PUSH, SyncOutcome.QUEUED,
                        "Queued CREATE_ISSUE for BT-" + bugId));
                return found;
            });
            processor.process(link, linkService.repositoryFor(link));
        } finally {
            lock.unlock();
        }
    }

    /**
     * Tries the waiting updates again right now ("Retry now").
     *
     * @param actor     the manager
     * @param projectId the project
     * @return how many updates were pushed or failed
     * @throws NotFoundException if the project has no GitHub link
     */
    public SyncResult retryNow(User actor, int projectId) {
        Permissions.require(actor, Action.SYNC_GITHUB);
        lock.lock();
        try {
            GitHubLink link = findLink(projectId, true);
            return processor.process(link, linkService.repositoryFor(link));
        } finally {
            lock.unlock();
        }
    }

    /**
     * Lists the newest sync log entries of a project.
     *
     * @param actor     the manager
     * @param projectId the project
     * @param limit     the most entries to return
     * @return the entries, newest first; empty if the project has no link
     */
    public List<SyncLog> recentLog(User actor, int projectId, int limit) {
        Permissions.require(actor, Action.SYNC_GITHUB);
        return transactions.execute(() -> links.findByProject(projectId)
                .map(link -> logs.findRecent(link.getLinkId(), limit)).orElse(List.of()));
    }

    /**
     * Lists the updates that still wait to be pushed.
     *
     * @param actor     the manager
     * @param projectId the project
     * @return the waiting updates; empty if the project has no link
     */
    public List<SyncQueueItem> pendingQueue(User actor, int projectId) {
        Permissions.require(actor, Action.SYNC_GITHUB);
        return transactions.execute(() -> links.findByProject(projectId)
                .map(link -> queue.findPending(link.getLinkId())).orElse(List.of()));
    }

    private SyncResult synchronize(int projectId, boolean manual) {
        lock.lock();
        try {
            GitHubLink link = findLink(projectId, manual);
            if (link == null) {
                return SyncResult.none();
            }
            RepositoryRef ref = linkService.repositoryFor(link);
            SyncResult pushed = processor.process(link, ref);
            Instant startedAt = Instant.now();
            Instant since = link.getLastSyncedAt() == null ? null
                    : link.getLastSyncedAt().atZone(ZoneId.systemDefault()).toInstant().minus(OVERLAP);
            List<ExternalIssue> issues;
            try {
                issues = reader.listIssues(ref, since);
            } catch (GatewayException e) {
                logSummary(link, SyncOutcome.FAILED, "Could not read issues: " + e.getMessage());
                return pushed.plus(new SyncResult(0, 0, 0, 0, 0, 0, 1));
            }
            SyncResult pulled = importer.importNew(link, issues).plus(puller.pull(link, ref, issues, since));
            if (pulled.failed() == 0) {
                markSynced(projectId, startedAt);
            }
            SyncResult total = pushed.plus(pulled);
            if (!total.isEmpty()) {
                logSummary(link, total.failed() > 0 ? SyncOutcome.FAILED : SyncOutcome.SUCCESS,
                        "Poll finished: " + total.summary());
            }
            return total;
        } finally {
            lock.unlock();
        }
    }

    private GitHubLink findLink(int projectId, boolean manual) {
        Optional<GitHubLink> found = transactions.execute(() -> links.findByProject(projectId));
        if (found.isEmpty()) {
            if (manual) {
                throw new NotFoundException("Project " + projectId + " has no GitHub link");
            }
            return null;
        }
        if (!manual && !found.get().isSyncEnabled()) {
            return null;
        }
        return found.get();
    }

    private void markSynced(int projectId, Instant startedAt) {
        transactions.run(() -> links.findByProject(projectId).ifPresent(fresh -> {
            fresh.setLastSyncedAt(LocalDateTime.ofInstant(startedAt, ZoneId.systemDefault()));
            links.save(fresh);
        }));
    }

    private void logSummary(GitHubLink link, SyncOutcome outcome, String message) {
        transactions.run(() -> logs.save(new SyncLog(link, null, SyncDirection.IMPORT, outcome, message)));
    }
}