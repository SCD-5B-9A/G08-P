package com.bugtrack.testsupport;

import com.bugtrack.domain.factory.BugFactory;
import com.bugtrack.domain.model.Bug;
import com.bugtrack.domain.model.GitHubLink;
import com.bugtrack.domain.model.Project;
import com.bugtrack.domain.model.Severity;
import com.bugtrack.domain.model.SyncLog;
import com.bugtrack.domain.model.SyncQueueItem;
import com.bugtrack.domain.model.User;
import com.bugtrack.domain.observer.BugEventPublisher;
import com.bugtrack.domain.strategy.DefaultLabelMapping;
import com.bugtrack.domain.strategy.DuplicateDetectionStrategy;
import com.bugtrack.domain.strategy.LabelMappingStrategy;
import com.bugtrack.domain.strategy.TitleSimilarityStrategy;
import com.bugtrack.integration.gateway.RepositoryRef;
import com.bugtrack.repository.GitHubLinkRepository;
import com.bugtrack.repository.SyncLogRepository;
import com.bugtrack.repository.SyncQueueRepository;
import com.bugtrack.repository.TransactionManager;
import com.bugtrack.repository.hibernate.HibernateGitHubLinkRepository;
import com.bugtrack.repository.hibernate.HibernateSyncLogRepository;
import com.bugtrack.repository.hibernate.HibernateSyncQueueRepository;
import com.bugtrack.repository.jdbc.JdbcBugSearchRepository;
import com.bugtrack.service.bug.BugService;
import com.bugtrack.service.sync.GitHubLinkService;
import com.bugtrack.util.TokenEncryptor;
import java.util.List;

/**
 * Everything the sync tests need: an H2 database with a manager, a developer, a tester, a project
 * linked to {@code octo/hello}, a mock gateway and the bug service wired to a shared publisher.
 */
public final class SyncFixture implements AutoCloseable {

    /** The basic users, projects and repositories. */
    public final ServiceFixture base = new ServiceFixture();
    /** The transaction manager. */
    public final TransactionManager tx = base.tx;
    /** The link repository. */
    public final GitHubLinkRepository links = new HibernateGitHubLinkRepository(tx);
    /** The retry queue repository. */
    public final SyncQueueRepository queue = new HibernateSyncQueueRepository(tx);
    /** The sync log repository. */
    public final SyncLogRepository logs = new HibernateSyncLogRepository(tx);
    /** The fake GitHub. */
    public final MockIssueTrackerGateway gateway = new MockIssueTrackerGateway();
    /** The label rules. */
    public final LabelMappingStrategy labels = new DefaultLabelMapping();
    /** The duplicate rule. */
    public final DuplicateDetectionStrategy duplicates = new TitleSimilarityStrategy();
    /** The publisher that bug events go through. */
    public final BugEventPublisher publisher = new BugEventPublisher();
    /** The link service. */
    public final GitHubLinkService linkService = new GitHubLinkService(tx, links, base.projects,
            new TokenEncryptor("a-long-secret-used-only-in-tests"));
    /** The bug service. */
    public final BugService bugService = new BugService(tx, base.bugs, new JdbcBugSearchRepository(tx),
            base.projects, base.users, new BugFactory(labels), duplicates, publisher);
    /** A manager, who created the project. */
    public final User admin;
    /** A developer. */
    public final User developer;
    /** A QA tester. */
    public final User tester;
    /** The linked project. */
    public final Project project;
    /** The link as it was right after linking. */
    public final GitHubLink link;
    /** The repository reference for the gateway. */
    public final RepositoryRef ref;

    /** Builds the users, the project and the link. */
    public SyncFixture() {
        admin = base.admin("manager");
        developer = base.developer("dev");
        tester = base.tester("qa");
        project = base.project("BugTrack", admin);
        link = linkService.link(admin, project.getProjectId(), "octo", "hello", "test-token");
        ref = linkService.repositoryFor(link);
    }

    /**
     * Reports a bug as the tester.
     *
     * @param title the bug title
     * @return the saved bug
     */
    public Bug reportLocalBug(String title) {
        return bugService.reportBug(tester, project.getProjectId(), title, "Something is wrong",
                "1. Open it", "Windows 11", null, Severity.MAJOR);
    }

    /**
     * Loads a bug with its comments, history and resolutions.
     *
     * @param bugId the bug
     * @return the loaded bug
     */
    public Bug reload(int bugId) {
        return tx.execute(() -> base.bugs.findByIdWithDetails(bugId).orElseThrow());
    }

    /**
     * Loads the bug that is linked to an issue.
     *
     * @param issueNumber the GitHub issue number
     * @return the bug with its details
     */
    public Bug bugForIssue(int issueNumber) {
        return tx.execute(() -> {
            Bug found = base.bugs.findByGitHubIssue(project.getProjectId(), issueNumber).orElseThrow();
            return base.bugs.findByIdWithDetails(found.getBugId()).orElseThrow();
        });
    }

    /** {@return the queue items that still wait to be pushed} */
    public List<SyncQueueItem> pending() {
        return tx.execute(() -> queue.findPending(link.getLinkId()));
    }

    /** {@return the newest sync log entries} */
    public List<SyncLog> log() {
        return tx.execute(() -> logs.findRecent(link.getLinkId(), 100));
    }

    /** {@return the link as stored now} */
    public GitHubLink currentLink() {
        return linkService.findLink(admin, project.getProjectId()).orElseThrow();
    }

    /**
     * Turns automatic pushing on or off.
     *
     * @param autoPush the new value
     */
    public void setAutoPush(boolean autoPush) {
        linkService.setAutoPush(admin, project.getProjectId(), autoPush);
    }

    /**
     * Turns synchronization on or off.
     *
     * @param enabled the new value
     */
    public void setSyncEnabled(boolean enabled) {
        linkService.setSyncEnabled(admin, project.getProjectId(), enabled);
    }

    @Override
    public void close() {
        base.close();
    }
}