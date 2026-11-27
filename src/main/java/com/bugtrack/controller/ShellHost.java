package com.bugtrack.controller;

import com.bugtrack.domain.model.Project;
import com.bugtrack.service.settings.UserSettings;
import java.util.function.UnaryOperator;

/** What a screen may ask of the main window. */
public interface ShellHost {

    /** {@return the project chosen in the sidebar, or {@code null} if there is none} */
    Project selectedProject();

    /**
     * Opens one of the sidebar screens.
     *
     * @param screen the screen
     */
    void open(Screen screen);

    /**
     * Opens the detail page of a bug.
     *
     * @param bugId the bug
     */
    void openBug(int bugId);

    /** Reloads the project list in the sidebar after projects changed. */
    void reloadProjects();

    /** {@return the current settings of the logged-in user} */
    UserSettings settings();

    /**
     * Changes the settings and saves them in the background.
     *
     * @param change turns the current settings into the new ones
     */
    void updateSettings(UnaryOperator<UserSettings> change);
}