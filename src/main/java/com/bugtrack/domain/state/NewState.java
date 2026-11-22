package com.bugtrack.domain.state;

import static com.bugtrack.domain.model.BugStatus.ASSIGNED;
import static com.bugtrack.domain.model.BugStatus.NEW;
import static com.bugtrack.domain.model.BugStatus.RESOLVED;

/** A freshly reported bug that nobody is working on yet. */
final class NewState extends AbstractBugState {

    NewState() {
        super(NEW, null, moves(ASSIGNED), moves(RESOLVED));
    }
}