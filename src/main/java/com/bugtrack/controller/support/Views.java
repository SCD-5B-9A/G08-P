package com.bugtrack.controller.support;

import java.io.IOException;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;

/** Loads FXML screens and finds the stylesheet. */
public final class Views {

    private static final String BASE = "/com/bugtrack/view/";

    private Views() {
    }

    /**
     * Loads an FXML file and attaches a controller that was built with its dependencies.
     *
     * @param fxmlName   the file name inside {@code com/bugtrack/view}
     * @param controller the controller for the screen
     * @return the root node of the screen
     */
    public static Parent load(String fxmlName, Object controller) {
        FXMLLoader loader = new FXMLLoader(Views.class.getResource(BASE + fxmlName));
        loader.setController(controller);
        try {
            return loader.load();
        } catch (IOException e) {
            throw new IllegalStateException("Cannot load the screen " + fxmlName, e);
        }
    }

    /** {@return the address of the theme stylesheet} */
    public static String stylesheet() {
        return Views.class.getResource(BASE + "theme.css").toExternalForm();
    }
}