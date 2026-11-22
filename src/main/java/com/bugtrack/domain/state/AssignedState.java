package com.bugtrack.domain.state;

import static com.bugtrack.domain.model.BugStatus.ASSIGNED;
import static com.bugtrack.domain.model.BugStatus.IN_PROGRESS;
import static com.bugtrack.domain.model.BugStatus.RESOLVED;

import com.bugtrack.domain.model.Action;

/** A bug that a manager has assigned to a developer. It can be reassigned. */
final class AssignedState extends AbstractBugState {

    AssignedState() {
        super(ASSIGNED, Action.ASSIGN_BUG, moves(ASSIGNED, IN_PROGRESS), moves(RESOLVED));
    }
}