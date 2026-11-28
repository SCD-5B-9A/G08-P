package com.bugtrack.controller;

import com.bugtrack.controller.fun.Captions;
import com.bugtrack.controller.support.Async;
import com.bugtrack.controller.support.Dialogs;
import com.bugtrack.controller.support.Ui;
import com.bugtrack.domain.model.Action;
import com.bugtrack.domain.model.Bug;
import com.bugtrack.domain.model.BugSource;
import com.bugtrack.domain.model.BugStatus;
import com.bugtrack.domain.model.Priority;
import com.bugtrack.domain.model.Project;
import com.bugtrack.domain.model.Role;
import com.bugtrack.domain.model.Severity;
import com.bugtrack.domain.model.User;
import com.bugtrack.repository.BugFilter;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/**
 * The bug list with search and filters by project, status, priority, severity, assignee, source
 * and date (FR-12). The filter can be saved and is restored the next time the board opens
 * (FR-23). Opening a row shows the bug's detail page.
 */
public class BugBoardController {

    private static final String SAVED_FILTER = "board";

    private final Session session;
    private boolean ready;
    private List<User> developers = List.of();

    @FXML
    private Label subtitle;
    @FXML
    private Label totalLabel;
    @FXML
    private Label progressLabel;
    @FXML
    private Label readyLabel;
    @FXML
    private Label closedLabel;
    @FXML
    private TextField searchField;
    @FXML
    private ComboBox<BugStatus> statusBox;
    @FXML
    private ComboBox<Priority> priorityBox;
    @FXML
    private ComboBox<Severity> severityBox;
    @FXML
    private ComboBox<BugSource> sourceBox;
    @FXML
    private ComboBox<User> assigneeBox;
    @FXML
    private DatePicker fromPicker;
    @FXML
    private DatePicker toPicker;
    @FXML
    private VBox list;
    @FXML
    private Button reportButton;

    /**
     * Creates the controller.
     *
     * @param session the application, user and main window
     */
    public BugBoardController(Session session) {
        this.session = session;
    }

    @FXML
    private void initialize() {
        Ui.configure(statusBox, List.of(BugStatus.values()), "STATUS", Ui::statusText);
        Ui.configure(priorityBox, List.of(Priority.values()), "PRIORITY", Priority::name);
        Ui.configure(severityBox, List.of(Severity.values()), "SEVERITY", Severity::name);
        Ui.configure(sourceBox, List.of(BugSource.values()), "SOURCE", BugSource::name);
        Ui.configure(assigneeBox, List.of(), "ASSIGNEE", User::getFullName);
        boolean canReport = session.user().canPerform(Action.REPORT_BUG);
        reportButton.setVisible(canReport);
        reportButton.setManaged(canReport);
        Project project = session.host().selectedProject();
        subtitle.setText(project == null ? "Choose a project in the sidebar." : project.getName());
        Async.run(() -> session.app().userService().listByRole(Role.DEVELOPER),
                found -> {
                    developers = found;
                    Ui.configure(assigneeBox, developers, "ASSIGNEE", User::getFullName);
                    applySaved();
                    ready = true;
                    reload();
                },
                error -> {
                    ready = true;
                    Dialogs.error(error);
                });
    }

    @FXML
    private void handleFilter() {
        if (ready) {
            reload();
        }
    }

    @FXML
    private void handleReset() {
        ready = false;
        statusBox.setValue(null);
        priorityBox.setValue(null);
        severityBox.setValue(null);
        sourceBox.setValue(null);
        assigneeBox.setValue(null);
        fromPicker.setValue(null);
        toPicker.setValue(null);
        searchField.clear();
        ready = true;
        reload();
    }

    @FXML
    private void handleSaveFilter() {
        BugFilter filter = currentFilter();
        session.host().updateSettings(s -> s.withSavedFilter(SAVED_FILTER, filter));
        Dialogs.info("Filter saved. It is restored the next time you open the board.");
    }

    @FXML
    private void handleReport() {
        session.host().open(Screen.REPORT_BUG);
    }

    private void applySaved() {
        BugFilter saved = session.host().settings().savedFilters().get(SAVED_FILTER);
        if (saved == null) {
            return;
        }
        statusBox.setValue(saved.status());
        priorityBox.setValue(saved.priority());
        severityBox.setValue(saved.severity());
        sourceBox.setValue(saved.source());
        fromPicker.setValue(saved.createdFrom());
        toPicker.setValue(saved.createdTo());
        searchField.setText(saved.titleContains() == null ? "" : saved.titleContains());
        assigneeBox.setValue(developers.stream()
                .filter(developer -> developer.getUserId().equals(saved.assigneeId()))
                .findFirst().orElse(null));
    }

    private BugFilter currentFilter() {
        Project project = session.host().selectedProject();
        User assignee = assigneeBox.getValue();
        String text = searchField.getText() == null ? "" : searchField.getText().trim();
        return BugFilter.none()
                .withProject(project == null ? null : project.getProjectId())
                .withStatus(statusBox.getValue())
                .withPriority(priorityBox.getValue())
                .withSeverity(severityBox.getValue())
                .withAssignee(assignee == null ? null : assignee.getUserId())
                .withSource(sourceBox.getValue())
                .withCreatedFrom(fromPicker.getValue())
                .withCreatedTo(toPicker.getValue())
                .withTitleContains(text.isEmpty() ? null : text);
    }

    private void reload() {
        BugFilter filter = currentFilter();
        Async.run(() -> session.app().bugService().search(session.user(), filter), this::show, Dialogs::error);
    }

    private void show(List<Bug> bugs) {
        totalLabel.setText(String.valueOf(bugs.size()));
        progressLabel.setText(String.valueOf(count(bugs, BugStatus.IN_PROGRESS)));
        readyLabel.setText(String.valueOf(count(bugs, BugStatus.RESOLVED)));
        closedLabel.setText(String.valueOf(count(bugs, BugStatus.CLOSED)));
        list.getChildren().clear();
        list.getChildren().add(header());
        bugs.stream()
                .sorted(Comparator.comparing(Bug::getUpdatedAt,
                        Comparator.nullsLast(Comparator.<LocalDateTime>reverseOrder())))
                .forEach(bug -> list.getChildren().add(row(bug)));
        if (bugs.isEmpty()) {
            list.getChildren().add(Ui.label(Captions.emptyBoard(), "tagline"));
        }
    }

    private static long count(List<Bug> bugs, BugStatus status) {
        return bugs.stream().filter(bug -> bug.getStatus() == status).count();
    }

    private Node header() {
        Label title = Ui.label("TITLE", "mono");
        Ui.growHorizontally(title);
        HBox header = new HBox(14, fixed(Ui.label("ID", "mono"), 70), title,
                fixed(Ui.label("STATUS", "mono"), 120), fixed(Ui.label("PRIORITY", "mono"), 70),
                fixed(Ui.label("ASSIGNEE", "mono"), 110), fixed(Ui.label("SOURCE", "mono"), 70),
                fixed(Ui.label("UPDATED", "mono"), 50));
        header.setPadding(new Insets(0, 18, 0, 18));
        return header;
    }

    private Node row(Bug bug) {
        Label title = Ui.label(bug.getTitle(), "user-name");
        Ui.growHorizontally(title);
        String assignee = bug.getAssignee() == null ? "-" : bug.getAssignee().getFullName();
        HBox row = new HBox(14, fixed(Ui.label(Ui.bugCode(bug), "mono"), 70), title,
                fixed(Ui.badge(bug.getStatus()), 120),
                fixed(Ui.label(Ui.priorityText(bug.getPriority()), "mono"), 70),
                fixed(Ui.label(assignee, "mono"), 110), fixed(Ui.label(Ui.sourceText(bug), "mono"), 70),
                fixed(Ui.label(Ui.ago(bug.getUpdatedAt()), "mono"), 50));
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().add("row-card");
        row.setOnMouseClicked(event -> session.host().openBug(bug.getBugId()));
        return row;
    }

    private static Region fixed(Region node, double width) {
        node.setMinWidth(width);
        node.setPrefWidth(width);
        node.setMaxWidth(width);
        return node;
    }
}