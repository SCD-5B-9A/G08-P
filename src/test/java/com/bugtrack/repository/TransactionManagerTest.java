package com.bugtrack.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.bugtrack.domain.model.Developer;
import com.bugtrack.domain.model.User;
import com.bugtrack.testsupport.TestDatabase;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class TransactionManagerTest {

    private TestDatabase database;
    private TransactionManager tx;

    @BeforeEach
    void setUp() {
        database = new TestDatabase();
        tx = database.transactions();
    }

    @AfterEach
    void tearDown() {
        database.close();
    }

    private User newUser(String name) {
        return new Developer(name, "hash", "Name " + name, null);
    }

    private long userCount() {
        return tx.execute(() -> tx.currentSession()
                .createQuery("select count(u) from User u", Long.class).getSingleResult());
    }

    @Test
    void committedWorkIsSaved() {
        tx.run(() -> tx.currentSession().persist(newUser("a")));
        assertEquals(1L, userCount());
    }

    @Test
    void workIsRolledBackWhenItThrows() {
        assertThrows(IllegalStateException.class, () -> tx.run(() -> {
            tx.currentSession().persist(newUser("a"));
            throw new IllegalStateException("boom");
        }));
        assertEquals(0L, userCount());
    }

    @Test
    void nestedCallsJoinTheOuterTransaction() {
        assertThrows(IllegalStateException.class, () -> tx.run(() -> {
            tx.run(() -> tx.currentSession().persist(newUser("a")));
            throw new IllegalStateException("outer fails after inner finished");
        }));
        assertEquals(0L, userCount());
    }

    @Test
    void executeReturnsTheResultOfTheWork() {
        assertEquals(42, (int) tx.execute(() -> 42));
    }

    @Test
    void afterCommitCallbacksRunAfterTheWork() {
        List<String> calls = new ArrayList<>();
        tx.run(() -> {
            tx.afterCommit(() -> calls.add("after"));
            calls.add("work");
        });
        assertEquals(List.of("work", "after"), calls);
    }

    @Test
    void afterCommitCallbacksAreDroppedOnRollback() {
        List<String> calls = new ArrayList<>();
        assertThrows(IllegalStateException.class, () -> tx.run(() -> {
            tx.afterCommit(() -> calls.add("after"));
            throw new IllegalStateException("boom");
        }));
        assertEquals(0, calls.size());
    }

    @Test
    void aFailingAfterCommitCallbackDoesNotUndoTheCommit() {
        tx.run(() -> {
            tx.currentSession().persist(newUser("a"));
            tx.afterCommit(() -> {
                throw new IllegalStateException("callback failed");
            });
        });
        assertEquals(1L, userCount());
    }

    @Test
    void usingTheSessionOutsideATransactionFails() {
        assertThrows(IllegalStateException.class, () -> tx.currentSession());
        assertThrows(IllegalStateException.class, () -> tx.afterCommit(() -> { }));
    }
}