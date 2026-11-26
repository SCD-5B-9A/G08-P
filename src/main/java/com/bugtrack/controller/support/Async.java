package com.bugtrack.controller.support;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javafx.concurrent.Task;

/**
 * Runs database and network work off the JavaFX thread. The result or the error is handed back
 * on the JavaFX thread, so callbacks can touch the interface directly.
 */
public final class Async {

    private static final ExecutorService POOL = Executors.newFixedThreadPool(4, runnable -> {
        Thread thread = new Thread(runnable, "bugtrack-ui-worker");
        thread.setDaemon(true);
        return thread;
    });

    private Async() {
    }

    /**
     * Runs work in the background.
     *
     * @param work      the work that produces a value
     * @param onSuccess receives the value on the JavaFX thread
     * @param onFailure receives the error on the JavaFX thread
     * @param <T>       the value type
     */
    public static <T> void run(Supplier<T> work, Consumer<T> onSuccess, Consumer<Throwable> onFailure) {
        Task<T> task = new Task<>() {
            @Override
            protected T call() {
                return work.get();
            }
        };
        task.setOnSucceeded(event -> onSuccess.accept(task.getValue()));
        task.setOnFailed(event -> onFailure.accept(task.getException()));
        POOL.execute(task);
    }

    /**
     * Runs work that returns nothing.
     *
     * @param work      the work
     * @param onSuccess called on the JavaFX thread when the work is done
     * @param onFailure receives the error on the JavaFX thread
     */
    public static void runVoid(Runnable work, Runnable onSuccess, Consumer<Throwable> onFailure) {
        run(() -> {
            work.run();
            return Boolean.TRUE;
        }, done -> onSuccess.run(), onFailure);
    }

    /** Stops the background threads when the application ends. */
    public static void shutdown() {
        POOL.shutdownNow();
    }
}