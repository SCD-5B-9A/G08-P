package com.bugtrack.domain.state;

import static com.bugtrack.domain.model.BugStatus.ASSIGNED;
import static com.bugtrack.domain.model.BugStatus.IN_PROGRESS;
import static com.bugtrack.domain.model.BugStatus.RESOLVED;

import com.bugtrack.domain.model.Action;

/** A bug the assigned developer is working on. */
final class InProgressState extends AbstractBugState {

    InProgressState() {
        super(IN_PROGRESS, Action.START_WORK, moves(RESOLVED, ASSIGNED), moves(RESOLVED));
    }
}