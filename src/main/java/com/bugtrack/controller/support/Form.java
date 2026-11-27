package com.bugtrack.controller.support;

import java.util.List;
import java.util.function.Function;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;

/** Builds a small input form that is shown in a dialog. */
public final class Form {

    private final VBox box = new VBox(6);

    /** Creates an empty form. */
    public Form() {
        box.setPadding(new Insets(12));
        box.setPrefWidth(400);
    }

    /**
     * Adds a text field.
     *
     * @param label the caption
     * @return the field
     */
    public TextField text(String label) {
        TextField field = new TextField();
        add(label, field);
        return field;
    }

    /**
     * Adds a password field.
     *
     * @param label the caption
     * @return the field
     */
    public PasswordField password(String label) {
        PasswordField field = new PasswordField();
        add(label, field);
        return field;
    }

    /**
     * Adds a multi-line text area.
     *
     * @param label the caption
     * @param rows  the visible rows
     * @return the area
     */
    public TextArea area(String label, int rows) {
        TextArea area = new TextArea();
        area.setPrefRowCount(rows);
        area.setWrapText(true);
        add(label, area);
        return area;
    }

    /**
     * Adds a drop-down list.
     *
     * @param label the caption
     * @param items the choices
     * @param text  turns a choice into its caption
     * @param <T>   the choice type
     * @return the combo box
     */
    public <T> ComboBox<T> choice(String label, List<T> items, Function<T, String> text) {
        ComboBox<T> combo = new ComboBox<>();
        combo.setMaxWidth(Double.MAX_VALUE);
        Ui.configure(combo, items, "choose...", text);
        add(label, combo);
        return combo;
    }

    /**
     * Adds a line of explanation.
     *
     * @param text the text
     */
    public void note(String text) {
        Label note = Ui.label(text, "mono");
        note.setWrapText(true);
        box.getChildren().add(note);
    }

    /**
     * Shows the form in a dialog.
     *
     * @param title the dialog title
     * @return {@code true} if the user chose OK
     */
    public boolean show(String title) {
        return Dialogs.form(title, box);
    }

    private void add(String label, Node field) {
        box.getChildren().addAll(Ui.label(label.toUpperCase(), "mono"), field);
    }
}