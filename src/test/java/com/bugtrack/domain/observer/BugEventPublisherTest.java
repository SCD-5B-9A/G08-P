package com.bugtrack.domain.observer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.bugtrack.domain.model.Administrator;
import com.bugtrack.domain.model.Bug;
import com.bugtrack.domain.model.BugSource;
import com.bugtrack.domain.model.Project;
import com.bugtrack.domain.model.QATester;
import com.bugtrack.domain.model.Severity;
import com.bugtrack.domain.model.User;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class BugEventPublisherTest {

    private final User admin = new Administrator("admin", "hash", "Admin User", null);
    private final User tester = new QATester("qa", "hash", "QA User", null);
    private final Bug bug = new Bug(new Project("BugTrack", null, admin), tester,
            "Crash on save", "The app crashes", Severity.MAJOR);
    private final BugEvent event = BugEvent.created(bug, tester, BugSource.LOCAL);

    @Test
    void listenersAreNotifiedInRegistrationOrder() {
        BugEventPublisher publisher = new BugEventPublisher();
        List<String> calls = new ArrayList<>();
        publisher.subscribe(e -> calls.add("first"));
        publisher.subscribe(e -> calls.add("second"));

        publisher.publish(event);

        assertEquals(List.of("first", "second"), calls);
    }

    @Test
    void unsubscribedListenersAreNotNotified() {
        BugEventPublisher publisher = new BugEventPublisher();
        List<String> calls = new ArrayList<>();
        BugEventListener listener = e -> calls.add("called");
        publisher.subscribe(listener);
        publisher.unsubscribe(listener);

        publisher.publish(event);

        assertEquals(0, calls.size());
    }

    @Test
    void aFailingListenerStopsPublishingSoTheTransactionCanRollBack() {
        BugEventPublisher publisher = new BugEventPublisher();
        List<String> calls = new ArrayList<>();
        publisher.subscribe(e -> {
            throw new IllegalStateException("boom");
        });
        publisher.subscribe(e -> calls.add("second"));

        assertThrows(IllegalStateException.class, () -> publisher.publish(event));
        assertEquals(0, calls.size());
    }

    @Test
    void afterCommitFailuresAreContainedAndOtherListenersStillRun() {
        BugEventPublisher publisher = new BugEventPublisher();
        BugEventListener failing = mock(BugEventListener.class);
        doThrow(new IllegalStateException("boom")).when(failing).afterCommit(any());
        BugEventListener working = mock(BugEventListener.class);
        publisher.subscribe(failing);
        publisher.subscribe(working);

        publisher.publishAfterCommit(event);

        verify(working).afterCommit(event);
    }

    @Test
    void nullListenersAreRejected() {
        assertThrows(NullPointerException.class, () -> new BugEventPublisher().subscribe(null));
    }
}