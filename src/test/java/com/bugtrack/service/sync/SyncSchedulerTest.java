package com.bugtrack.service.sync;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.bugtrack.domain.model.Project;
import com.bugtrack.testsupport.SyncFixture;
import java.time.Duration;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SyncSchedulerTest {

    private final List<Integer> synced = new CopyOnWriteArrayList<>();
    private final Set<Integer> failing = ConcurrentHashMap.newKeySet();
    private final ProjectSyncRunner sync = projectId -> {
        synced.add(projectId);
        if (failing.contains(projectId)) {
            throw new IllegalStateException("boom");
        }
        return SyncResult.none();
    };

    private SyncFixture f;
    private SyncScheduler scheduler;
    private int pid;

    @BeforeEach
    void setUp() {
        f = new SyncFixture();
        scheduler = new SyncScheduler(sync, f.tx, f.links);
        pid = f.project.getProjectId();
    }

    @AfterEach
    void tearDown() {
        scheduler.close();
        f.close();
    }

    private void awaitPolls(int count) throws InterruptedException {
        long deadline = System.currentTimeMillis() + 3000;
        while (synced.size() < count && System.currentTimeMillis() < deadline) {
            Thread.sleep(20);
        }
        assertTrue(synced.size() >= count, "expected " + count + " polls but saw " + synced.size());
    }

    @Test
    void pollAllSynchronizesEveryEnabledLink() {
        assertEquals(1, scheduler.pollAll());

        assertEquals(List.of(pid), synced);
    }

    @Test
    void disabledLinksAreNotPolled() {
        f.setSyncEnabled(false);

        assertEquals(0, scheduler.pollAll());

        assertTrue(synced.isEmpty());
    }

    @Test
    void oneFailingProjectDoesNotStopTheOthers() {
        Project other = f.base.project("Other", f.admin);
        f.linkService.link(f.admin, other.getProjectId(), "octo", "other", "token");
        failing.add(pid);

        assertEquals(1, scheduler.pollAll());

        assertEquals(2, synced.size());
        assertTrue(synced.contains(other.getProjectId()));
    }

    @Test
    void startPollsInTheBackgroundUntilStopped() throws InterruptedException {
        scheduler.start(Duration.ofMillis(50));

        assertTrue(scheduler.isRunning());
        awaitPolls(2);

        scheduler.stop();
        assertFalse(scheduler.isRunning());
    }

    @Test
    void startingAgainReplacesTheSchedule() throws InterruptedException {
        scheduler.start(Duration.ofSeconds(30));
        scheduler.start(Duration.ofMillis(50));

        awaitPolls(1);
        assertTrue(scheduler.isRunning());
    }

    @Test
    void theIntervalMustBePositive() {
        assertThrows(IllegalArgumentException.class, () -> scheduler.start(Duration.ZERO));
        assertThrows(IllegalArgumentException.class, () -> scheduler.start(Duration.ofSeconds(-1)));
    }

    @Test
    void closeStopsPollingAndCanBeRepeated() {
        scheduler.start(Duration.ofMillis(50));

        scheduler.close();
        scheduler.close();

        assertFalse(scheduler.isRunning());
    }
}