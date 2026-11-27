package com.bugtrack.controller.support;

import com.bugtrack.domain.model.Bug;
import com.bugtrack.domain.model.BugStatus;
import com.bugtrack.domain.model.Priority;
import com.bugtrack.domain.model.Role;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import javafx.collections.FXCollections;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.util.StringConverter;

/** Small helpers that build the same widgets and texts on every screen. */
public final class Ui {

    private Ui() {
    }

    /**
     * Creates a label with one style class.
     *
     * @param text       the text; {@code null} becomes empty
     * @param styleClass the style class from the theme
     * @return the label
     */
    public static Label label(String text, String styleClass) {
        Label label = new Label(text == null ? "" : text);
        label.getStyleClass().add(styleClass);
        return label;
    }

    /**
     * Creates an outlined pill button.
     *
     * @param text   the caption
     * @param action what the button does
     * @return the button
     */
    public static Button pill(String text, Runnable action) {
        return button(text, "pill", action);
    }

    /**
     * Creates a dark pill button for the main action.
     *
     * @param text   the caption
     * @param action what the button does
     * @return the button
     */
    public static Button darkPill(String text, Runnable action) {
        return button(text, "pill-dark", action);
    }

    private static Button button(String text, String styleClass, Runnable action) {
        Button button = new Button(text);
        button.getStyleClass().add(styleClass);
        button.setOnAction(event -> action.run());
        return button;
    }

    /**
     * Creates the status badge of a bug.
     *
     * @param status the status
     * @return the badge label
     */
    public static Label badge(BugStatus status) {
        Label badge = label(statusText(status), "badge");
        switch (status) {
            case NEW -> badge.getStyleClass().add("badge-new");
            case RESOLVED -> badge.getStyleClass().add("badge-ready");
            case REOPENED -> badge.getStyleClass().add("badge-reopened");
            default -> { }
        }
        return badge;
    }

    /**
     * Creates an empty region that takes all free horizontal space.
     *
     * @return the spacer
     */
    public static Region grow() {
        Region spacer = new Region();
        growHorizontally(spacer);
        return spacer;
    }

    /**
     * Lets a node take all free horizontal space inside a row.
     *
     * @param node the node
     */
    public static void growHorizontally(Node node) {
        HBox.setHgrow(node, javafx.scene.layout.Priority.ALWAYS);
    }

    /**
     * Fills a combo box and shows a prompt while nothing is chosen.
     *
     * @param box    the combo box
     * @param items  the choices
     * @param prompt the text shown while nothing is chosen
     * @param text   turns a choice into its caption
     * @param <T>    the choice type
     */
    public static <T> void configure(ComboBox<T> box, List<T> items, String prompt, Function<T, String> text) {
        box.setItems(FXCollections.observableArrayList(items));
        box.setPromptText(prompt);
        box.setConverter(new StringConverter<>() {
            @Override
            public String toString(T item) {
                return item == null ? "" : text.apply(item);
            }

            @Override
            public T fromString(String value) {
                return null;
            }
        });
        box.setButtonCell(new ListCell<>() {
            @Override
            protected void updateItem(T item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? prompt : text.apply(item));
            }
        });
    }

    /**
     * Returns the wording used for a status on the screens.
     *
     * @param status the status
     * @return the upper-case text, for example {@code READY FOR QA}
     */
    public static String statusText(BugStatus status) {
        return switch (status) {
            case NEW -> "NEW";
            case ASSIGNED -> "ASSIGNED";
            case IN_PROGRESS -> "IN PROGRESS";
            case RESOLVED -> "READY FOR QA";
            case VERIFIED -> "VERIFIED";
            case CLOSED -> "CLOSED";
            case REOPENED -> "REOPENED";
        };
    }

    /**
     * Returns the wording used for a role on the screens.
     *
     * @param role the role
     * @return the upper-case text
     */
    public static String roleText(Role role) {
        return switch (role) {
            case ADMIN -> "MANAGER";
            case DEVELOPER -> "DEVELOPER";
            case QA -> "QA TESTER";
        };
    }

    /**
     * Returns the text for a priority.
     *
     * @param priority the priority, or {@code null} if a manager has not set one yet
     * @return the name, or a dash
     */
    public static String priorityText(Priority priority) {
        return priority == null ? "-" : priority.name();
    }

    /**
     * Returns the short code of a bug.
     *
     * @param bug the bug
     * @return for example {@code BT-12}
     */
    public static String bugCode(Bug bug) {
        return "BT-" + bug.getBugId();
    }

    /**
     * Tells where a bug came from.
     *
     * @param bug the bug
     * @return {@code GH #57} for a linked GitHub issue, otherwise {@code LOCAL}
     */
    public static String sourceText(Bug bug) {
        return bug.getGithubIssueNumber() != null ? "GH #" + bug.getGithubIssueNumber() : "LOCAL";
    }

    /**
     * Describes how long ago something happened in the shortest unit.
     *
     * @param time when it happened
     * @return {@code now}, {@code 5m}, {@code 2h} or {@code 3d}; a dash if unknown
     */
    public static String ago(LocalDateTime time) {
        if (time == null) {
            return "-";
        }
        long minutes = Duration.between(time, LocalDateTime.now()).toMinutes();
        if (minutes < 1) {
            return "now";
        }
        if (minutes < 60) {
            return minutes + "m";
        }
        if (minutes < 60 * 24) {
            return (minutes / 60) + "h";
        }
        return (minutes / (60 * 24)) + "d";
    }

    /**
     * Formats a length of time in hours or days.
     *
     * @param value the duration, or {@code null}
     * @return for example {@code 6.0h} or {@code 2.4d}; {@code n/a} if there is none
     */
    public static String duration(Duration value) {
        if (value == null || value.isZero()) {
            return "n/a";
        }
        double hours = value.toMinutes() / 60.0;
        return hours >= 24 ? String.format(Locale.ROOT, "%.1fd", hours / 24)
                : String.format(Locale.ROOT, "%.1fh", hours);
    }
}