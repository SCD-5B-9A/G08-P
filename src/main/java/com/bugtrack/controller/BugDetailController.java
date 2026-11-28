package com.bugtrack.controller;

import com.bugtrack.controller.fun.Captions;
import com.bugtrack.controller.fun.LifecycleTrack;
import com.bugtrack.controller.support.Async;
import com.bugtrack.controller.support.Dialogs;
import com.bugtrack.controller.support.Form;
import com.bugtrack.controller.support.Ui;
import com.bugtrack.domain.model.Action;
import com.bugtrack.domain.model.Bug;
import com.bugtrack.domain.model.BugSource;
import com.bugtrack.domain.model.BugStatus;
import com.bugtrack.domain.model.Comment;
import com.bugtrack.domain.model.Priority;
import com.bugtrack.domain.model.Resolution;
import com.bugtrack.domain.model.Role;
import com.bugtrack.domain.model.Severity;
import com.bugtrack.domain.model.StatusHistory;
import com.bugtrack.domain.model.User;
import com.bugtrack.service.bug.BugService;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

/**
 * The detail page of one bug: the lifecycle stepper, the actions that the user's role allows, the
 * comment thread and the audit trail (FR-6 to FR-12). The buttons only reflect what the user may
 * do; every rule is enforced by {@link BugService}, and its messages are shown on a refusal.
 */
public class BugDetailController {

    private static final List<BugStatus> STEPS = List.of(BugStatus.NEW, BugStatus.ASSIGNED,
            BugStatus.IN_PROGRESS, BugStatus.RESOLVED, BugStatus.VERIFIED, BugStatus.CLOSED);

    private final Session session;
    private final int bugId;

    @FXML
    private Label metaLabel;
    @FXML
    private Label titleLabel;
    @FXML
    private Label descriptionLabel;
    @FXML
    private HBox stepper;
    @FXML
    private FlowPane actionsBox;
    @FXML
    private VBox detailsBox;
    @FXML
    private VBox resolutionsBox;
    @FXML
    private VBox commentsBox;
    @FXML
    private VBox historyBox;
    @FXML
    private TextField commentField;

    /**
     * Creates the controller.
     *
     * @param session the application, user and main window
     * @param bugId   the bug to show
     */
    public BugDetailController(Session session, int bugId) {
        this.session = session;
        this.bugId = bugId;
    }

    @FXML
    private void initialize() {
        load();
    }

    @FXML
    private void handleBack() {
        session.host().open(Screen.BOARD);
    }

    @FXML
    private void handleComment() {
        String body = commentField.getText().trim();
        if (body.isEmpty()) {
            return;
        }
        commentField.clear();
        act(() -> bugs().addComment(session.user(), bugId, body));
    }

    private BugService bugs() {
        return session.app().bugService();
    }

    private void load() {
        Async.run(() -> bugs().getBugDetails(session.user(), bugId), this::show, Dialogs::error);
    }

    private void act(Runnable work) {
        Async.runVoid(work, this::load, error -> {
            Dialogs.error(error);
            load();
        });
    }

    private void show(Bug bug) {
        metaLabel.setText(String.join("   ", Ui.bugCode(bug), "SEVERITY " + bug.getSeverity(),
                "PRIORITY " + Ui.priorityText(bug.getPriority()), Ui.sourceText(bug)));
        titleLabel.setText(bug.getTitle());
        descriptionLabel.setText(bug.getDescription());
        buildStepper(bug);
        buildActions(bug);
        buildDetails(bug);
        buildResolutions(bug);
        buildComments(bug);
        buildHistory(bug);
    }

    private void buildStepper(Bug bug) {
        stepper.getChildren().clear();
        int current = bug.getStatus() == BugStatus.REOPENED ? 1 : STEPS.indexOf(bug.getStatus());
        List<String> names = STEPS.stream().map(Ui::statusText).toList();
        LifecycleTrack track = new LifecycleTrack(names, current, bug.getStatus() == BugStatus.CLOSED);
        Ui.growHorizontally(track);
        stepper.getChildren().add(track);
        if (bug.getStatus() == BugStatus.REOPENED) {
            stepper.getChildren().add(Ui.badge(BugStatus.REOPENED));
        }
    }

    private void buildActions(Bug bug) {
        actionsBox.getChildren().clear();
        User me = session.user();
        BugStatus status = bug.getStatus();
        boolean mine = bug.getAssignee() != null && Objects.equals(bug.getAssignee().getUserId(), me.getUserId());
        if (me.canPerform(Action.ASSIGN_BUG) && (status == BugStatus.NEW || status == BugStatus.ASSIGNED)) {
            actionsBox.getChildren().add(Ui.pill("ASSIGN DEVELOPER", this::assign));
        }
        if (me.canPerform(Action.SET_PRIORITY)) {
            actionsBox.getChildren().add(Ui.pill("SET PRIORITY", this::choosePriority));
        }
        if (me.canPerform(Action.PUSH_TO_GITHUB) && bug.getGithubIssueNumber() == null) {
            actionsBox.getChildren().add(Ui.pill("PUSH TO GITHUB",
                    () -> act(() -> session.app().gitHubSyncService().pushBug(me, bugId))));
        }
        if (me.canPerform(Action.SET_SEVERITY)) {
            actionsBox.getChildren().add(Ui.pill("SET SEVERITY", this::chooseSeverity));
        }
        if (me.canPerform(Action.START_WORK) && mine
                && (status == BugStatus.ASSIGNED || status == BugStatus.REOPENED)) {
            actionsBox.getChildren().add(Ui.darkPill("START WORK", () -> act(() -> bugs().startWork(me, bugId))));
        }
        if (me.canPerform(Action.RECORD_RESOLUTION) && mine && status == BugStatus.IN_PROGRESS) {
            actionsBox.getChildren().add(Ui.pill("RECORD RESOLUTION", this::recordResolution));
        }
        if (me.canPerform(Action.SUBMIT_FOR_QA) && mine && status == BugStatus.IN_PROGRESS
                && !bug.getResolutions().isEmpty()) {
            actionsBox.getChildren().add(Ui.darkPill("SUBMIT FOR QA", () -> act(() -> bugs().submitForQa(me, bugId))));
        }
        if (me.canPerform(Action.VERIFY_FIX) && status == BugStatus.RESOLVED) {
            actionsBox.getChildren().add(Ui.darkPill("VERIFY THE FIX", () -> act(() -> bugs().verifyFix(me, bugId))));
        }
        if (me.canPerform(Action.CLOSE_BUG) && status == BugStatus.VERIFIED) {
            actionsBox.getChildren().add(Ui.darkPill("CLOSE BUG", () -> act(() -> bugs().closeBug(me, bugId))));
        }
        if (me.canPerform(Action.REOPEN_BUG) && (status == BugStatus.RESOLVED || status == BugStatus.VERIFIED
                || status == BugStatus.CLOSED)) {
            actionsBox.getChildren().add(Ui.pill("REOPEN", this::reopen));
        }
        if (actionsBox.getChildren().isEmpty()) {
            actionsBox.getChildren().add(Ui.label(Captions.noActions(), "mono"));
        }
        if (status == BugStatus.CLOSED) {
            Label closed = Ui.label(Captions.BUG_CLOSED, "tagline");
            closed.setWrapText(true);
            actionsBox.getChildren().add(closed);
        }
    }

    private void assign() {
        Async.run(() -> session.app().userService().listByRole(Role.DEVELOPER), developers -> {
            Form form = new Form();
            ComboBox<User> choice = form.choice("developer", developers, User::getFullName);
            if (form.show("Assign this bug") && choice.getValue() != null) {
                act(() -> bugs().assignBug(session.user(), bugId, choice.getValue().getUserId()));
            }
        }, Dialogs::error);
    }

    private void choosePriority() {
        Form form = new Form();
        ComboBox<Priority> choice = form.choice("priority", List.of(Priority.values()), Priority::name);
        if (form.show("Set the priority") && choice.getValue() != null) {
            act(() -> bugs().setPriority(session.user(), bugId, choice.getValue()));
        }
    }

    private void chooseSeverity() {
        Form form = new Form();
        ComboBox<Severity> choice = form.choice("severity", List.of(Severity.values()), Severity::name);
        if (form.show("Set the severity") && choice.getValue() != null) {
            act(() -> bugs().setSeverity(session.user(), bugId, choice.getValue()));
        }
    }

    private void recordResolution() {
        Form form = new Form();
        TextField root = form.text("root cause");
        TextArea fix = form.area("fix", 3);
        TextField components = form.text("affected components");
        if (form.show("Record the resolution")) {
            act(() -> bugs().recordResolution(session.user(), bugId, root.getText(), fix.getText(),
                    components.getText()));
        }
    }

    private void reopen() {
        Form form = new Form();
        TextArea reason = form.area("why is it not fixed?", 3);
        if (form.show("Reopen the bug")) {
            act(() -> bugs().reopenBug(session.user(), bugId, reason.getText()));
        }
    }

    private void buildDetails(Bug bug) {
        detailsBox.getChildren().clear();
        detailsBox.getChildren().addAll(
                row("REPORTER", bug.getReporter().getFullName()),
                row("ASSIGNEE", bug.getAssignee() == null ? "-" : bug.getAssignee().getFullName()),
                row("ENVIRONMENT", bug.getEnvironment()),
                row("STEPS", bug.getStepsToReproduce()),
                row("ATTACHMENT", bug.getAttachmentPath()),
                row("CREATED", String.valueOf(bug.getCreatedAt())),
                row("GITHUB", bug.getGithubIssueUrl()));
    }

    private static Node row(String key, String value) {
        Label name = Ui.label(key, "mono");
        name.setMinWidth(100);
        Label text = new Label(value == null || value.isBlank() ? "-" : value);
        text.setWrapText(true);
        HBox row = new HBox(10, name, text);
        return row;
    }

    private void buildResolutions(Bug bug) {
        resolutionsBox.getChildren().clear();
        if (bug.getResolutions().isEmpty()) {
            resolutionsBox.getChildren().add(Ui.label(Captions.emptyResolutions(), "mono"));
        }
        for (Resolution resolution : bug.getResolutions()) {
            Label text = new Label(resolution.getResolvedBy().getFullName() + " - root cause: "
                    + resolution.getRootCause() + ". Fix: " + resolution.getFixDescription()
                    + ". Components: " + resolution.getAffectedComponents());
            text.setWrapText(true);
            resolutionsBox.getChildren().add(text);
        }
    }

    private void buildComments(Bug bug) {
        commentsBox.getChildren().clear();
        if (bug.getComments().isEmpty()) {
            commentsBox.getChildren().add(Ui.label(Captions.emptyComments(), "mono"));
        }
        for (Comment comment : bug.getComments()) {
            String who = comment.getAuthorDisplayName()
                    + (comment.getSource() == BugSource.GITHUB ? "  (GITHUB)" : "")
                    + "  " + Ui.ago(comment.getCreatedAt());
            Label body = new Label(comment.getBody());
            body.setWrapText(true);
            commentsBox.getChildren().add(new VBox(2, Ui.label(who, "mono"), body));
        }
    }

    private void buildHistory(Bug bug) {
        historyBox.getChildren().clear();
        List<StatusHistory> history = new ArrayList<>(bug.getStatusHistory());
        Collections.reverse(history);
        for (StatusHistory change : history) {
            String who = change.getChangedBy() == null ? "github" : change.getChangedBy().getFullName();
            String reason = change.getReason() == null || change.getReason().isBlank() ? ""
                    : "  (" + change.getReason() + ")";
            Label line = new Label("→ " + Ui.ago(change.getChangedAt()) + " · " + who + " → "
                    + Ui.statusText(change.getNewStatus()) + reason);
            line.setWrapText(true);
            historyBox.getChildren().add(line);
        }
    }
}