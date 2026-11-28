package com.bugtrack.controller;

import com.bugtrack.app.AppContext;
import com.bugtrack.controller.fun.PeekingBug;
import com.bugtrack.controller.support.Async;
import com.bugtrack.controller.support.Dialogs;
import com.bugtrack.controller.support.Ui;
import com.bugtrack.controller.support.Views;
import com.bugtrack.domain.model.Project;
import com.bugtrack.domain.model.User;
import com.bugtrack.service.settings.UserSettings;
import java.time.Duration;
import java.util.List;
import java.util.function.UnaryOperator;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Toggle;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

/**
 * The main window: the sidebar with role-based navigation and the project picker, and the area
 * where the screens appear. It restores the last project and screen from the user's saved
 * settings (FR-23) and starts the background GitHub poll with the user's polling interval.
 */
public class ShellController implements ShellHost {

    private final AppContext context;
    private final Navigator navigator;
    private final User user;
    private final Session session;
    private final ObjectProperty<Project> selectedProject = new SimpleObjectProperty<>();
    private final ToggleGroup navGroup = new ToggleGroup();
    private UserSettings settings = UserSettings.defaults();
    private boolean loading = true;
    private boolean updatingProjects;

    @FXML
    private ComboBox<Project> projectBox;
    @FXML
    private VBox navBox;
    @FXML
    private StackPane contentHost;
    @FXML
    private StackPane peekBox;
    @FXML
    private Label avatarLabel;
    @FXML
    private Label nameLabel;
    @FXML
    private Label roleLabel;

    /**
     * Creates the controller.
     *
     * @param context   the wired application
     * @param navigator switches back to the login screen
     * @param user      the logged-in user
     */
    public ShellController(AppContext context, Navigator navigator, User user) {
        this.context = context;
        this.navigator = navigator;
        this.user = user;
        this.session = new Session(context, user, this);
    }

    @Override
    public Project selectedProject() {
        return selectedProject.get();
    }

    @Override
    public UserSettings settings() {
        return settings;
    }

    @Override
    public void updateSettings(UnaryOperator<UserSettings> change) {
        settings = change.apply(settings);
        UserSettings snapshot = settings;
        Async.runVoid(() -> context.settingsService().save(user, snapshot), () -> { }, error -> { });
    }

    @Override
    public void open(Screen screen) {
        for (Toggle toggle : navGroup.getToggles()) {
            if (toggle.getUserData() == screen) {
                if (toggle.isSelected()) {
                    show(screen);
                } else {
                    navGroup.selectToggle(toggle);
                }
            }
        }
    }

    @Override
    public void openBug(int bugId) {
        contentHost.getChildren().setAll(Views.load("bug-detail.fxml", new BugDetailController(session, bugId)));
    }
    @Override
    public void reloadProjects() {
        Async.run(() -> context.projectService().listVisibleProjects(user), this::replaceProjects, Dialogs::error);
    }

    @FXML
    private void initialize() {
        peekBox.getChildren().add(new PeekingBug(202));
        String name = user.getFullName();
        nameLabel.setText(name);
        roleLabel.setText(Ui.roleText(user.getRole()));
        avatarLabel.setText(name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase());
        projectBox.setConverter(new StringConverter<>() {
            @Override
            public String toString(Project project) {
                return project == null ? "" : project.getName();
            }

            @Override
            public Project fromString(String text) {
                return null;
            }
        });
        projectBox.valueProperty().bindBidirectional(selectedProject);
        selectedProject.addListener((observable, old, now) -> {
            if (loading || updatingProjects) {
                return;
            }
            if (now != null) {
                updateSettings(s -> s.withPreference("lastProject", String.valueOf(now.getProjectId())));
            }
            if (!sameProject(old, now)) {
                refreshScreen();
            }
        });
        buildNavigation();
        loadSettingsAndProjects();
    }

    @FXML
    private void handleLogout() {
        context.syncScheduler().stop();
        context.authService().logout();
        navigator.showLogin();
    }

    private void buildNavigation() {
        int number = 1;
        for (Screen screen : Screen.values()) {
            if (!screen.isAvailableTo(user)) {
                continue;
            }
            ToggleButton item = new ToggleButton(String.format("%02d   %s", number++, screen.title()));
            item.getStyleClass().add("nav-item");
            item.setToggleGroup(navGroup);
            item.setUserData(screen);
            item.setMaxWidth(Double.MAX_VALUE);
            navBox.getChildren().add(item);
        }
        navGroup.selectedToggleProperty().addListener((observable, old, now) -> {
            if (now == null) {
                if (old != null) {
                    old.setSelected(true);
                }
                return;
            }
            show((Screen) now.getUserData());
        });
    }

    private record Loaded(UserSettings settings, List<Project> projects) {
    }

    private void loadSettingsAndProjects() {
        Async.run(() -> new Loaded(loadSettings(), context.projectService().listVisibleProjects(user)),
                loaded -> finishLoading(loaded.settings(), loaded.projects()),
                error -> {
                    Dialogs.error(error);
                    finishLoading(UserSettings.defaults(), List.of());
                });
    }

    private UserSettings loadSettings() {
        try {
            return context.settingsService().load(user);
        } catch (RuntimeException e) {
            return UserSettings.defaults();
        }
    }

    private void finishLoading(UserSettings loadedSettings, List<Project> projects) {
        settings = loadedSettings;
        updatingProjects = true;
        projectBox.getItems().setAll(projects);
        String lastProject = settings.preferences().get("lastProject");
        Project chosen = projects.stream()
                .filter(project -> String.valueOf(project.getProjectId()).equals(lastProject))
                .findFirst().orElse(projects.isEmpty() ? null : projects.get(0));
        selectedProject.set(chosen);
        updatingProjects = false;
        Screen first = restoreScreen();
        for (Toggle toggle : navGroup.getToggles()) {
            if (toggle.getUserData() == first) {
                navGroup.selectToggle(toggle);
            }
        }
        loading = false;
        if (settings.sync().enabled()) {
            context.syncScheduler().start(Duration.ofSeconds(settings.sync().pollIntervalSeconds()));
        }
    }

    private void replaceProjects(List<Project> projects) {
        Project current = selectedProject.get();
        updatingProjects = true;
        projectBox.getItems().setAll(projects);
        Project same = projects.stream()
                .filter(project -> current != null && project.getProjectId().equals(current.getProjectId()))
                .findFirst().orElse(projects.isEmpty() ? null : projects.get(0));
        selectedProject.set(same);
        updatingProjects = false;
        if (!sameProject(current, same)) {
            refreshScreen();
        }
    }

    private static boolean sameProject(Project a, Project b) {
        return a == null ? b == null : b != null && a.getProjectId().equals(b.getProjectId());
    }

    private Screen restoreScreen() {
        String name = settings.preferences().get("lastScreen");
        if (name != null) {
            try {
                Screen screen = Screen.valueOf(name);
                if (screen.isAvailableTo(user)) {
                    return screen;
                }
            } catch (IllegalArgumentException e) {
                // An unknown name in an old settings file: fall back to the board.
            }
        }
        return Screen.BOARD;
    }

    private void show(Screen screen) {
        render(screen);
        if (!loading) {
            updateSettings(s -> s.withPreference("lastScreen", screen.name()));
        }
    }

    private void refreshScreen() {
        Toggle selected = navGroup.getSelectedToggle();
        if (selected != null) {
            render((Screen) selected.getUserData());
        }
    }

    private void render(Screen screen) {
        contentHost.getChildren().setAll(buildScreen(screen));
    }

    /** Builds the content of a screen. Each UI branch adds its screens here. */
    private Parent buildScreen(Screen screen) {
        return switch (screen) {
            case BOARD -> Views.load("bug-board.fxml", new BugBoardController(session));
            case REPORT_BUG -> Views.load("report-bug.fxml", new ReportBugController(session));
            case REPORTS -> Views.load("reports.fxml", new ReportsController(session));
            case GITHUB_SYNC -> Views.load("github-sync.fxml", new GitHubSyncController(session));
            case NOTIFICATIONS -> Views.load("notifications.fxml", new NotificationsController(session));
            case PROJECTS -> Views.load("projects.fxml", new ProjectsController(session));
            case USERS -> Views.load("users.fxml", new UsersController(session));
            default -> placeholder(screen);
        };
    }

    private Parent placeholder(Screen screen) {
        Label title = new Label(screen.title() + ".");
        title.getStyleClass().add("headline");
        Label note = new Label("This screen is built in an upcoming branch.");
        note.getStyleClass().add("tagline");
        VBox box = new VBox(10, title, note);
        box.setPadding(new Insets(40));
        box.setAlignment(Pos.TOP_LEFT);
        return box;
    }
}