package com.bugtrack.controller;

import com.bugtrack.app.AppContext;
import com.bugtrack.domain.model.User;

/**
 * What every screen needs: the wired application, the logged-in user and the main window.
 *
 * @param app  the wired application
 * @param user the logged-in user
 * @param host the main window that shows the screen
 */
public record Session(AppContext app, User user, ShellHost host) {
}