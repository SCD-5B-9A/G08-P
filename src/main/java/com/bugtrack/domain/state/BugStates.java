package com.bugtrack.domain.state;

import com.bugtrack.domain.model.BugStatus;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Looks up the {@link BugState} object for a {@link BugStatus}. The states hold no data,
 * so one shared instance of each is enough.
 */
public final class BugStates {

    private static final Map<BugStatus, BugState> STATES = new EnumMap<>(BugStatus.class);

    static {
        List<BugState> all = List.of(new NewState(), new AssignedState(), new InProgressState(),
                new ResolvedState(), new VerifiedState(), new ClosedState(), new ReopenedState());
        for (BugState state : all) {
            STATES.put(state.getStatus(), state);
        }
    }

    private BugStates() {
    }

    /**
     * Returns the state for a status.
     *
     * @param status the status to look up
     * @return the matching state
     * @throws IllegalArgumentException if there is no state for the status
     */
    public static BugState of(BugStatus status) {
        BugState state = STATES.get(status);
        if (state == null) {
            throw new IllegalArgumentException("No state for " + status);
        }
        return state;
    }
}