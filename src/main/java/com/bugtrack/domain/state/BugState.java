package com.bugtrack.domain.state;

import com.bugtrack.domain.model.Action;
import com.bugtrack.domain.model.BugStatus;
import java.util.Set;

/**
 * One status of the bug lifecycle. Each state knows which statuses a bug may move to next,
 * so illegal moves are rejected in one place.
 */
public interface BugState {

    /** {@return the status this state represents} */
    BugStatus getStatus();

    /**
     * Returns the action a user needs in order to move a bug <em>into</em> this state.
     *
     * @return the required action, or {@code null} if no permission is needed
     */
    Action getEntryAction();

    /** {@return the statuses a user may move a bug to from this state} */
    Set<BugStatus> getUserTransitions();

    /** {@return the statuses a GitHub event may move a bug to from this state} */
    Set<BugStatus> getGitHubTransitions();

    /**
     * Tells whether a user may move a bug from this state to the target.
     *
     * @param target the requested status
     * @return {@code true} if the move is allowed
     */
    default boolean canMoveTo(BugStatus target) {
        return getUserTransitions().contains(target);
    }

    /**
     * Tells whether a GitHub event may move a bug from this state to the target.
     *
     * @param target the requested status
     * @return {@code true} if the move is allowed
     */
    default boolean canMoveFromGitHubTo(BugStatus target) {
        return getGitHubTransitions().contains(target);
    }
}