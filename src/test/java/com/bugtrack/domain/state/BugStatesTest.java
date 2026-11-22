package com.bugtrack.domain.state;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.bugtrack.domain.model.BugStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class BugStatesTest {

    @ParameterizedTest
    @EnumSource(BugStatus.class)
    void everyStatusHasAMatchingState(BugStatus status) {
        assertEquals(status, BugStates.of(status).getStatus());
    }

    @ParameterizedTest
    @EnumSource(BugStatus.class)
    void gitHubCanNeverVerifyOrCloseABug(BugStatus status) {
        BugState state = BugStates.of(status);
        assertFalse(state.canMoveFromGitHubTo(BugStatus.VERIFIED));
        assertFalse(state.canMoveFromGitHubTo(BugStatus.CLOSED));
    }

    @ParameterizedTest
    @EnumSource(BugStatus.class)
    void everyUserMoveRequiresAPermission(BugStatus status) {
        for (BugStatus target : BugStates.of(status).getUserTransitions()) {
            assertNotNull(BugStates.of(target).getEntryAction(),
                    status + " -> " + target + " needs a required action");
        }
    }

    @Test
    void onlyVerifiedBugsCanBeClosedByUsers() {
        for (BugStatus status : BugStatus.values()) {
            assertEquals(status == BugStatus.VERIFIED, BugStates.of(status).canMoveTo(BugStatus.CLOSED),
                    "closing from " + status);
        }
    }

    @Test
    void closedBugsHaveNoUserMoves() {
        assertTrue(BugStates.of(BugStatus.CLOSED).getUserTransitions().isEmpty());
    }

    @Test
    void theNormalLifecycleIsAllowedStepByStep() {
        assertTrue(BugStates.of(BugStatus.NEW).canMoveTo(BugStatus.ASSIGNED));
        assertTrue(BugStates.of(BugStatus.ASSIGNED).canMoveTo(BugStatus.IN_PROGRESS));
        assertTrue(BugStates.of(BugStatus.IN_PROGRESS).canMoveTo(BugStatus.RESOLVED));
        assertTrue(BugStates.of(BugStatus.RESOLVED).canMoveTo(BugStatus.VERIFIED));
        assertTrue(BugStates.of(BugStatus.VERIFIED).canMoveTo(BugStatus.CLOSED));
        assertTrue(BugStates.of(BugStatus.RESOLVED).canMoveTo(BugStatus.REOPENED));
    }
}