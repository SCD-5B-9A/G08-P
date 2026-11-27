package com.bugtrack.controller.support;

import com.bugtrack.domain.exception.IllegalTransitionException;
import com.bugtrack.domain.exception.PermissionDeniedException;
import com.bugtrack.integration.gateway.GatewayException;
import com.bugtrack.service.DuplicateException;
import com.bugtrack.service.NotFoundException;
import com.bugtrack.service.auth.AuthenticationException;
import java.util.logging.Level;
import java.util.logging.Logger;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.Node;
import javafx.scene.control.Dialog;

/**
 * Shows messages and turns exceptions into text a person can read. Known service errors show their
 * own message; anything else is logged and shown as a generic message, so no internal detail,
 * token or hash ever reaches the screen.
 */
public final class Dialogs {

    private static final Logger LOG = Logger.getLogger(Dialogs.class.getName());

    private Dialogs() {
    }

    /**
     * Converts an error into a message for the user.
     *
     * @param error the error
     * @return the message to show
     */
    public static String messageFor(Throwable error) {
        if (error instanceof PermissionDeniedException || error instanceof IllegalTransitionException
                || error instanceof NotFoundException || error instanceof DuplicateException
                || error instanceof AuthenticationException || error instanceof GatewayException
                || error instanceof IllegalArgumentException || error instanceof IllegalStateException) {
            return error.getMessage();
        }
        LOG.log(Level.SEVERE, "Unexpected error", error);
        return "Something went wrong. Please try again.";
    }

    /**
     * Shows an error in a dialog.
     *
     * @param error the error
     */
    public static void error(Throwable error) {
        create(Alert.AlertType.ERROR, messageFor(error), ButtonType.OK).showAndWait();
    }

    /**
     * Shows a message in a dialog.
     *
     * @param message the text
     */
    public static void info(String message) {
        create(Alert.AlertType.INFORMATION, message, ButtonType.OK).showAndWait();
    }

    /**
     * Asks the user to confirm an action.
     *
     * @param message the question
     * @return {@code true} if the user chose OK
     */
    public static boolean confirm(String message) {
        return create(Alert.AlertType.CONFIRMATION, message, ButtonType.OK, ButtonType.CANCEL)
                .showAndWait().filter(button -> button == ButtonType.OK).isPresent();
    }
    /**
     * Shows a form in a dialog with OK and Cancel.
     *
     * @param title   the dialog title
     * @param content the form
     * @return {@code true} if the user chose OK
     */
    public static boolean form(String title, Node content) {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle(title);
        dialog.getDialogPane().setContent(content);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        dialog.getDialogPane().getStylesheets().add(Views.stylesheet());
        return dialog.showAndWait().filter(button -> button == ButtonType.OK).isPresent();
    }

    private static Alert create(Alert.AlertType type, String message, ButtonType... buttons) {
        Alert alert = new Alert(type, message, buttons);
        alert.setHeaderText(null);
        alert.setTitle("BugTrack");
        alert.getDialogPane().getStylesheets().add(Views.stylesheet());
        return alert;
    }
}