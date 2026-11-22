package com.bugtrack.domain.state;

import static com.bugtrack.domain.model.BugStatus.REOPENED;
import static com.bugtrack.domain.model.BugStatus.RESOLVED;
import static com.bugtrack.domain.model.BugStatus.VERIFIED;

import com.bugtrack.domain.model.Action;

/** A fixed bug waiting for QA (Ready for QA). QA verifies it or reopens it. */
final class ResolvedState extends AbstractBugState {

    ResolvedState() {
        super(RESOLVED, Action.SUBMIT_FOR_QA, moves(VERIFIED, REOPENED), moves(REOPENED));
    }
}