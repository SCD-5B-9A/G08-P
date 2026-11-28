package com.bugtrack.app;

import com.bugtrack.controller.LoginController;
import com.bugtrack.controller.Navigator;
import com.bugtrack.controller.ShellController;
import com.bugtrack.controller.fun.SplashView;
import com.bugtrack.controller.support.Async;
import com.bugtrack.controller.support.Dialogs;
import com.bugtrack.controller.support.Fonts;
import com.bugtrack.controller.support.Views;
import com.bugtrack.domain.model.User;
import com.bugtrack.util.DbConfig;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.stage.Stage;
import javafx.geometry.Rectangle2D;

/**
 * The JavaFX application. It opens the window at once with the start screen, connects to the
 * database in the background, shows the login screen when the user continues, and releases
 * everything when the window closes.
 */
public class BugTrackApp extends Application implements Navigator {

    private Stage stage;
    private Scene scene;
    private AppContext context;
    private SplashView splash;

    /** Creates the application; JavaFX calls this constructor. */
    public BugTrackApp() {
        super();
    }

    @Override
    public void start(Stage primaryStage) {
        stage = primaryStage;
        Fonts.load();
        splash = new SplashView(this::showLogin);
        Rectangle2D area = javafx.stage.Screen.getPrimary().getVisualBounds();
        double width = Math.min(1200, area.getWidth() - 40);
        double height = Math.min(760, area.getHeight() - 60);
        scene = new Scene(splash, width, height);
        scene.getStylesheets().add(Views.stylesheet());
        stage.setTitle("BugTrack");
        stage.setMinWidth(Math.min(900, width));
        stage.setMinHeight(Math.min(560, height));
        stage.setScene(scene);
        stage.show();
        Async.run(() -> AppContext.start(DbConfig.load(), AppContext.defaultSettingsDirectory()),
                started -> {
                    context = started;
                    splash.ready();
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