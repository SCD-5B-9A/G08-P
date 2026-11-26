package com.bugtrack.controller;

import com.bugtrack.domain.model.User;

/** Switches the whole window between the login screen and the main shell. */
public interface Navigator {

    /** Shows the login screen. */
    void showLogin();

    /**
     * Shows the main window for a user who has just logged in.
     *
     * @param user the logged-in user
     */
    void showShell(User user);
}