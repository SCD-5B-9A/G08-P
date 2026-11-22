package com.bugtrack.domain.observer;

/**
 * Reacts to bug events. Implementations include the GitHub synchronization and notifications;
 * the lifecycle code does not know about any of them.
 */
public interface BugEventListener {

    /**
     * Called <em>inside</em> the transaction that made the change. Use it for work that must
     * commit or roll back together with the change, such as queueing a GitHub update. If it
     * throws, the whole change is rolled back, so keep slow or network work out of here.
     *
     * @param event what happened
     */
    void onBugEvent(BugEvent event);

    /**
     * Called <em>after</em> the transaction committed. Use it for work that must only happen
     * once the change is saved, such as refreshing the screen. Failures here are logged and
     * do not affect other listeners.
     *
     * @param event what happened
     */
    default void afterCommit(BugEvent event) {
    }
}