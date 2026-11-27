package com.bugtrack.controller;

import com.bugtrack.controller.support.Async;
import com.bugtrack.controller.support.Ui;
import com.bugtrack.domain.model.Bug;
import com.bugtrack.domain.model.Project;
import com.bugtrack.domain.model.Severity;
import com.bugtrack.controller.support.Dialogs;
import java.io.File;
import java.util.List;
import javafx.animation.PauseTransition;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.util.Duration;

/**
 * The form that QA testers use to report a bug (FR-5). While the title is typed it looks for bugs
 * with a similar title (FR-24). Severity is chosen by the tester; the manager sets the priority.
 */
public class ReportBugController {

    private final Session session;
    private final ToggleGroup severityGroup = new ToggleGroup();
    private final PauseTransition pause = new PauseTransition(Duration.millis(450));

    @FXML
    private TextField titleField;
    @FXML
    private TextField environmentField;
    @FXML
    private HBox severityBox;
    @FXML
    private TextArea descriptionArea;
    @FXML
    private TextArea stepsArea;
    @FXML
    private TextField attachmentField;
    @FXML
    private VBox duplicateBox;
    @FXML
    private Label errorLabel;

    /**
     * Creates the controller.
     *
     * @param session the application, user and main window
     */
    public ReportBugController(Session session) {
        this.session = session;
    }

    @FXML
    private void initialize() {
        for (Severity severity : Severity.values()) {
            ToggleButton chip = new ToggleButton(severity.name());
            chip.getStyleClass().add("chip");
            chip.setUserData(severity);
            chip.setToggleGroup(severityGroup);
            severityBox.getChildren().add(chip);
            if (severity == Severity.MAJOR) {
                chip.setSelected(true);
            }
        }
        severityGroup.selectedToggleProperty().addListener((observable, old, now) -> {
            if (now == null && old != null) {
                old.setSelected(true);
            }
        });
        pause.setOnFinished(event -> checkDuplicates());
        titleField.textProperty().addListener((observable, old, now) -> pause.playFromStart());
        duplicateBox.getChildren().add(Ui.label("Start typing a title. We sniff for twins.", "tagline"));
    }

    @FXML
    private void handleBrowse() {
        File file = new FileChooser().showOpenDialog(titleField.getScene().getWindow());
        if (file != null) {
            attachmentField.setText(file.getAbsolutePath());
        }
    }

    @FXML
    private void handleCancel() {
        session.host().open(Screen.BOARD);
    }

    @FXML
    private void handleSubmit() {
        Project project = session.host().selectedProject();
        if (project == null) {
            errorLabel.setText("Choose a project in the sidebar first.");
            return;
        }
        Severity severity = (Severity) severityGroup.getSelectedToggle().getUserData();
        String title = titleField.getText();
        String description = descriptionArea.getText();
        String steps = blankToNull(stepsArea.getText());
        String environment = blankToNull(environmentField.getText());
        String attachment = blankToNull(attachmentField.getText());
        errorLabel.setText("");
        Async.run(() -> session.app().bugService().reportBug(session.user(), project.getProjectId(), title,
                        description, steps, environment, attachment, severity),
                (Bug bug) -> session.host().openBug(bug.getBugId()),
                error -> errorLabel.setText(Dialogs.messageFor(error)));
    }

    private void checkDuplicates() {
        Project project = session.host().selectedProject();
        String title = titleField.getText().trim();
        if (project == null || title.length() < 3) {
            return;
        }
        Async.run(() -> session.app().bugService().findPossibleDuplicates(session.user(),
                        project.getProjectId(), title),
                this::showDuplicates, error -> { });
    }

    private void showDuplicates(List<Bug> similar) {
        duplicateBox.getChildren().clear();
        if (similar.isEmpty()) {
            duplicateBox.getChildren().add(Ui.label("No twins found.", "tagline"));
            return;
        }
        duplicateBox.getChildren().add(Ui.label("These look similar:", "mono"));
        for (Bug bug : similar.stream().limit(5).toList()) {
            Label line = new Label(Ui.bugCode(bug) + "  " + bug.getTitle());
            line.setWrapText(true);
            duplicateBox.getChildren().add(line);
        }
    }

    private static String blankToNull(String text) {
        return text == null || text.isBlank() ? null : text.trim();
    }
}