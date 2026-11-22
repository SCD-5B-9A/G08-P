package com.bugtrack.domain.state;

import static com.bugtrack.domain.model.BugStatus.ASSIGNED;
import static com.bugtrack.domain.model.BugStatus.IN_PROGRESS;
import static com.bugtrack.domain.model.BugStatus.REOPENED;
import static com.bugtrack.domain.model.BugStatus.RESOLVED;

import com.bugtrack.domain.model.Action;

/** A bug whose fix failed. It goes back to a developer. */
final class ReopenedState extends AbstractBugState {

    ReopenedState() {
        super(REOPENED, Action.REOPEN_BUG, moves(ASSIGNED, IN_PROGRESS), moves(RESOLVED));
    }
}