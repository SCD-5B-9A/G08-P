package com.bugtrack.controller;

import com.bugtrack.controller.fun.Captions;
import com.bugtrack.controller.support.Async;
import com.bugtrack.controller.support.Dialogs;
import com.bugtrack.controller.support.Ui;
import com.bugtrack.domain.model.GitHubLink;
import com.bugtrack.domain.model.Project;
import com.bugtrack.domain.model.SyncLog;
import com.bugtrack.domain.model.SyncOutcome;
import com.bugtrack.domain.model.SyncQueueItem;
import com.bugtrack.service.settings.UserSettings;
import com.bugtrack.service.sync.GitHubLinkService;
import com.bugtrack.service.sync.GitHubSyncService;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

/**
 * The GitHub screen for managers: link a project to a repository and a token once, switch
 * synchronization and automatic push on or off, choose the poll interval, run "Sync now", retry
 * waiting updates and read the sync log (FR-14 to FR-21). The token is never shown again.
 */
public class GitHubSyncController {

    private final Session session;
    private final ToggleGroup intervalGroup = new ToggleGroup();
    private Integer projectId;

    @FXML
    private Label resultLabel;
    @FXML
    private Button syncButton;
    @FXML
    private TextField repoField;
    @FXML
    private PasswordField tokenField;
    @FXML
    private Button saveButton;
    @FXML
    private Button unlinkButton;
    @FXML
    private CheckBox enabledBox;
    @FXML
    private CheckBox autoPushBox;
    @FXML
    private HBox intervalBox;
    @FXML
    private Label statusLabel;
    @FXML
    private VBox logBox;
    @FXML
    private Label queueLabel;
    @FXML
    private Button retryButton;

    /**
     * Creates the controller.
     *
     * @param session the application, user and main window
     */
    public GitHubSyncController(Session session) {
        this.session = session;
    }

    private record View(Optional<GitHubLink> link, List<SyncLog> log, List<SyncQueueItem> pending) {
    }

    @FXML
    private void initialize() {
        buildIntervalChips();
        Project project = session.host().selectedProject();
        if (project == null) {
            statusLabel.setText("Choose a project in the sidebar first.");
            setLinked(false);
            saveButton.setDisable(true);
            return;
        }
        projectId = project.getProjectId();
        refresh();
    }

    private GitHubLinkService links() {
        return session.app().gitHubLinkService();
    }

    private GitHubSyncService sync() {
        return session.app().gitHubSyncService();
    }

    private void buildIntervalChips() {
        int[] seconds = {60, 120, 300};
        String[] names = {"1 MIN", "2 MIN", "5 MIN"};
        int current = session.host().settings().sync().pollIntervalSeconds();
        for (int i = 0; i < seconds.length; i++) {
            ToggleButton chip = new ToggleButton(names[i]);
            chip.getStyleClass().add("chip");
            chip.setUserData(seconds[i]);
            chip.setToggleGroup(intervalGroup);
            chip.setSelected(seconds[i] == current);
            intervalBox.getChildren().add(chip);
        }
        intervalGroup.selectedToggleProperty().addListener((observable, old, now) -> {
            if (now == null) {
                if (old != null) {
                    old.setSelected(true);
                }
                return;
            }
            setInterval((Integer) now.getUserData());
        });
    }

    private void setInterval(int seconds) {
        session.host().updateSettings(s -> s.withSync(
                new UserSettings.SyncSettings(true, seconds, s.sync().autoPush())));
        session.app().syncScheduler().start(Duration.ofSeconds(seconds));
    }

    private void refresh() {
        int id = projectId;
        Async.run(() -> new View(links().findLink(session.user(), id),
                        sync().recentLog(session.user(), id, 15), sync().pendingQueue(session.user(), id)),
                this::show, Dialogs::error);
    }

    private void show(View view) {
        Optional<GitHubLink> link = view.link();
        setLinked(link.isPresent());
        if (link.isPresent()) {
            GitHubLink current = link.get();
            repoField.setText(current.getRepoOwner() + "/" + current.getRepoName());
            tokenField.clear();
            tokenField.setPromptText("stored encrypted - enter a new token to change it");
            enabledBox.setSelected(current.isSyncEnabled());
            autoPushBox.setSelected(current.isAutoPush());
            statusLabel.setText("LINKED - " + (current.getLastSyncedAt() == null ? "NEVER SYNCED"
                    : "SYNCED " + Ui.ago(current.getLastSyncedAt()) + " AGO"));
        } else {
            repoField.clear();
            tokenField.clear();
            statusLabel.setText("NOT LINKED YET");
        }
        logBox.getChildren().clear();
        if (view.log().isEmpty()) {
            logBox.getChildren().add(Ui.label(Captions.emptySyncLog(), "mono"));
        }
        for (SyncLog entry : view.log()) {
            Label line = new Label(Ui.ago(entry.getLoggedAt()) + " ago   " + entry.getMessage());
            line.setWrapText(true);
            if (entry.getOutcome() == SyncOutcome.FAILED) {
                line.getStyleClass().add("danger-text");
            }
            logBox.getChildren().add(line);
        }
        if (view.pending().isEmpty()) {
            queueLabel.setText("RETRY QUEUE - EMPTY");
        } else {
            SyncQueueItem first = view.pending().get(0);
            queueLabel.setText("RETRY QUEUE - " + view.pending().size() + " WAITING - " + first.getAction()
                    + " - ATTEMPTS " + first.getRetryCount());
        }
    }

    private void setLinked(boolean linked) {
        unlinkButton.setDisable(!linked);
        syncButton.setDisable(!linked);
        retryButton.setDisable(!linked);
        enabledBox.setDisable(!linked);
        autoPushBox.setDisable(!linked);
    }

    @FXML
    private void handleSaveLink() {
        String[] parts = repoField.getText().trim().split("/");
        if (parts.length != 2 || parts[0].isBlank() || parts[1].isBlank()) {
            Dialogs.info("Write the repository as owner/repository.");
            return;
        }
        String token = tokenField.getText();
        int id = projectId;
        Async.runVoid(() -> links().link(session.user(), id, parts[0], parts[1], token), () -> {
            tokenField.clear();
            refresh();
        }, Dialogs::error);
    }

    @FXML
    private void handleUnlink() {
        if (!Dialogs.confirm("Unlink this project from GitHub? Its sync log and queue are removed.")) {
            return;
        }
        int id = projectId;
        Async.runVoid(() -> links().unlink(session.user(), id), this::refresh, Dialogs::error);
    }

    @FXML
    private void handleEnabled() {
        int id = projectId;
        boolean enabled = enabledBox.isSelected();
        Async.runVoid(() -> links().setSyncEnabled(session.user(), id, enabled), this::refresh, Dialogs::error);
    }

    @FXML
    private void handleAutoPush() {
        int id = projectId;
        boolean autoPush = autoPushBox.isSelected();
        Async.runVoid(() -> links().setAutoPush(session.user(), id, autoPush), this::refresh, Dialogs::error);
    }

    @FXML
    private void handleSyncNow() {
        int id = projectId;
        resultLabel.setText("SYNCING...");
        syncButton.setDisable(true);
        Async.run(() -> sync().syncNow(session.user(), id), result -> {
            resultLabel.setText(result.summary().toUpperCase());
            syncButton.setDisable(false);
            refresh();
        }, error -> {
            resultLabel.setText("");
            syncButton.setDisable(false);
            Dialogs.error(error);
            refresh();
        });
    }

    @FXML
    private void handleRetry() {
        int id = projectId;
        Async.run(() -> sync().retryNow(session.user(), id), result -> {
            resultLabel.setText(result.summary().toUpperCase());
            refresh();
        }, error -> {
            Dialogs.error(error);
            refresh();
        });
    }
}