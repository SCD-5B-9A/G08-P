package com.bugtrack.domain.state;

import static com.bugtrack.domain.model.BugStatus.CLOSED;
import static com.bugtrack.domain.model.BugStatus.REOPENED;
import static com.bugtrack.domain.model.BugStatus.VERIFIED;

import com.bugtrack.domain.model.Action;

/** A bug whose fix QA has confirmed. The only user move left is closing it. */
final class VerifiedState extends AbstractBugState {

    VerifiedState() {
        super(VERIFIED, Action.VERIFY_FIX, moves(CLOSED), moves(REOPENED));
    }
}