package com.bugtrack.domain.state;

import com.bugtrack.domain.model.Action;
import com.bugtrack.domain.model.BugStatus;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

/**
 * Shared data holder for the concrete states.
 */
abstract class AbstractBugState implements BugState {

    private final BugStatus status;
    private final Action entryAction;
    private final Set<BugStatus> userTransitions;
    private final Set<BugStatus> gitHubTransitions;

    AbstractBugState(BugStatus status, Action entryAction,
                     Set<BugStatus> userTransitions, Set<BugStatus> gitHubTransitions) {
        this.status = status;
        this.entryAction = entryAction;
        this.userTransitions = userTransitions;
        this.gitHubTransitions = gitHubTransitions;
    }

    static Set<BugStatus> moves(BugStatus... targets) {
        Set<BugStatus> set = EnumSet.noneOf(BugStatus.class);
        set.addAll(Arrays.asList(targets));
        return Collections.unmodifiableSet(set);
    }

    @Override
    public BugStatus getStatus() {
        return status;
    }

    @Override
    public Action getEntryAction() {
        return entryAction;
    }

    @Override
    public Set<BugStatus> getUserTransitions() {
        return userTransitions;
    }

    @Override
    public Set<BugStatus> getGitHubTransitions() {
        return gitHubTransitions;
    }
}