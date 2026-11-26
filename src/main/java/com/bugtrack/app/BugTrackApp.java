package com.bugtrack.app;

import com.bugtrack.util.DbConfig;
import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

/**
 * The JavaFX application. It builds the {@link AppContext} when it starts and releases it when
 * the last window closes.
 */
public class BugTrackApp extends Application {

    private AppContext context;

    /** Creates the application; JavaFX calls this constructor. */
    public BugTrackApp() {
        super();
    }

    @Override
    public void start(Stage stage) {
        DbConfig config = DbConfig.load();
        context = AppContext.start(config, AppContext.defaultSettingsDirectory());

        Label title = new Label("BugTrack");
        title.setStyle("-fx-font-size: 28px; -fx-font-weight: bold;");
        Label status = new Label("Database connected: " + config.getUrl());
        VBox root = new VBox(12, title, status);
        root.setPadding(new Insets(24));

        stage.setTitle("BugTrack");
        stage.setScene(new Scene(root, 520, 220));
        stage.show();
    }

    @Override
    public void stop() {
        if (context != null) {
            context.close();
        }
    }
}