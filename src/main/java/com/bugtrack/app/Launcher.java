package com.bugtrack.app;

import javafx.application.Application;

/**
 * The program's entry point. It is a plain class that is not a JavaFX {@link Application}, so
 * the application starts correctly from Maven, from the IDE and from a packaged jar.
 */
public final class Launcher {

    private Launcher() {
    }

    /**
     * Starts the JavaFX application.
     *
     * @param args the command-line arguments
     */
    public static void main(String[] args) {
        Application.launch(BugTrackApp.class, args);
    }
}