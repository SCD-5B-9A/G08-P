package com.bugtrack.app;

import com.bugtrack.controller.LoginController;
import com.bugtrack.controller.Navigator;
import com.bugtrack.controller.ShellController;
import com.bugtrack.controller.support.Async;
import com.bugtrack.controller.support.Dialogs;
import com.bugtrack.controller.support.Fonts;
import com.bugtrack.controller.support.Views;
import com.bugtrack.domain.model.User;
import com.bugtrack.util.DbConfig;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

/**
 * The JavaFX application. It opens the window at once, connects to the database in the
 * background, shows the login screen, and releases everything when the window closes.
 */
public class BugTrackApp extends Application implements Navigator {

    private Stage stage;
    private Scene scene;
    private AppContext context;

    /** Creates the application; JavaFX calls this constructor. */
    public BugTrackApp() {
        super();
    }

    @Override
    public void start(Stage primaryStage) {
        stage = primaryStage;
        Fonts.load();
        Label starting = new Label("starting BugTrack...");
        starting.getStyleClass().add("tagline");
        scene = new Scene(new StackPane(starting), 1200, 760);
        scene.getStylesheets().add(Views.stylesheet());
        stage.setTitle("BugTrack");
        stage.setMinWidth(1000);
        stage.setMinHeight(640);
        stage.setScene(scene);
        stage.show();
        Async.run(() -> AppContext.start(DbConfig.load(), AppContext.defaultSettingsDirectory()),
                started -> {
                    context = started;
                    showLogin();
                },
                error -> {
                    Dialogs.info("BugTrack could not start: " + error.getMessage());
                    Platform.exit();
                });
    }

    @Override
    public void showLogin() {
        scene.setRoot(Views.load("login.fxml", new LoginController(context.authService(), this)));
        stage.setTitle("BugTrack - Sign in");
    }

    @Override
    public void showShell(User user) {
        scene.setRoot(Views.load("shell.fxml", new ShellController(context, this, user)));
        stage.setTitle("BugTrack");
    }

    @Override
    public void stop() {
        Async.shutdown();
        if (context != null) {
            context.close();
        }
    }
}