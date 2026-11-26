package com.bugtrack.service.sync;

import com.bugtrack.repository.GitHubLinkRepository;
import com.bugtrack.repository.TransactionManager;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Polls GitHub in the background (FR-20, NFR-8). GitHub webhooks are out of scope, so every
 * linked project with synchronization switched on is synchronized at a fixed interval. The poll
 * runs on one daemon thread, one project failing never stops the others, and {@link #close()}
 * shuts the thread down when the application ends.
 */
public class SyncScheduler implements AutoCloseable {

    private static final Logger LOG = Logger.getLogger(SyncScheduler.class.getName());

    private final ProjectSyncRunner sync;
    private final TransactionManager transactions;
    private final GitHubLinkRepository links;
    private final ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor(runnable -> {
        Thread thread = new Thread(runnable, "bugtrack-sync");
        thread.setDaemon(true);
        return thread;
    });
    private ScheduledFuture<?> task;

    /**
     * Creates the scheduler; it does not poll until {@link #start(Duration)} is called.
     *
     * @param sync         runs the synchronization of one project
     * @param transactions the transaction manager
     * @param links        the link repository
     */
    public SyncScheduler(ProjectSyncRunner sync, TransactionManager transactions, GitHubLinkRepository links) {
        this.sync = sync;
        this.transactions = transactions;
        this.links = links;
    }

    /**
     * Starts polling at the given interval, replacing any earlier schedule.
     *
     * @param interval the time between the end of one poll and the start of the next
     * @throws IllegalArgumentException if the interval is not positive
     */
    public synchronized void start(Duration interval) {
        if (interval.isZero() || interval.isNegative()) {
            throw new IllegalArgumentException("The polling interval must be positive");
        }
        stopPolling();
        long millis = interval.toMillis();
        task = executor.scheduleWithFixedDelay(() -> {
            try {
                pollAll();
            } catch (RuntimeException e) {
                LOG.log(Level.WARNING, "Background sync failed", e);
            }
        }, millis, millis, TimeUnit.MILLISECONDS);
    }

    /** Stops polling; the scheduler can be started again. */
    public synchronized void stop() {
        stopPolling();
    }

    /** {@return {@code true} while polling is scheduled} */
    public synchronized boolean isRunning() {
        return task != null && !task.isDone();
    }

    /**
     * Synchronizes every project whose link has synchronization switched on, once.
     *
     * @return how many projects were synchronized without an error
     */
    public int pollAll() {
        List<Integer> projectIds;
        try {
            projectIds = transactions.execute(() -> links.findAllSyncEnabled().stream()
                    .map(link -> link.getProject().getProjectId()).toList());
        } catch (RuntimeException e) {
            LOG.log(Level.WARNING, "Could not list the linked projects", e);
            return 0;
        }
        int polled = 0;
        for (int projectId : projectIds) {
            try {
                sync.runSync(projectId);
                polled++;
            } catch (RuntimeException e) {
                LOG.log(Level.WARNING, "Sync of project " + projectId + " failed", e);
            }
        }
        return polled;
    }

    @Override
    public void close() {
        stop();
        executor.shutdown();
        try {
            if (!executor.awaitTermination(5, TimeUnit.SECONDS)) {
                executor.shutdownNow();
            }
        } catch (InterruptedException e) {
            executor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

    private void stopPolling() {
        if (task != null) {
            task.cancel(false);
            task = null;
        }
    }
}