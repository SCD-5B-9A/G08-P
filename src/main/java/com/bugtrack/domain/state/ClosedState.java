package com.bugtrack.domain.state;

import static com.bugtrack.domain.model.BugStatus.CLOSED;
import static com.bugtrack.domain.model.BugStatus.REOPENED;

import com.bugtrack.domain.model.Action;

/** A finished bug. Users cannot change it; only a reopened GitHub issue can reopen it. */
final class ClosedState extends AbstractBugState {

    ClosedState() {
        super(CLOSED, Action.CLOSE_BUG, moves(), moves(REOPENED));
    }
}