package com.bugtrack.domain.observer;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Keeps the list of listeners and tells them about bug events. Listeners can be added or
 * removed at any time, so features such as GitHub sync can be switched on or off without
 * touching the lifecycle code.
 */
public class BugEventPublisher {

    private static final Logger LOG = Logger.getLogger(BugEventPublisher.class.getName());

    private final List<BugEventListener> listeners = new CopyOnWriteArrayList<>();

    /**
     * Registers a listener.
     *
     * @param listener the listener to add, not {@code null}
     */
    public void subscribe(BugEventListener listener) {
        listeners.add(Objects.requireNonNull(listener, "listener"));
    }

    /**
     * Removes a listener.
     *
     * @param listener the listener to remove
     */
    public void unsubscribe(BugEventListener listener) {
        listeners.remove(listener);
    }

    /**
     * Notifies all listeners inside the running transaction. An exception from a listener
     * stops the notification and reaches the caller, so the transaction can roll back.
     *
     * @param event what happened
     */
    public void publish(BugEvent event) {
        for (BugEventListener listener : listeners) {
            listener.onBugEvent(event);
        }
    }

    /**
     * Notifies all listeners after the transaction committed. A failing listener is logged
     * and the remaining listeners are still notified.
     *
     * @param event what happened
     */
    public void publishAfterCommit(BugEvent event) {
        for (BugEventListener listener : listeners) {
            try {
                listener.afterCommit(event);
            } catch (RuntimeException e) {
                LOG.log(Level.WARNING, "Listener failed after commit: "
                        + listener.getClass().getSimpleName(), e);
            }
        }
    }
}