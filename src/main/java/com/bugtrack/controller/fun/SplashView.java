package com.bugtrack.controller.fun;

import com.bugtrack.controller.support.Ui;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

/**
 * The first screen. It is shown while the application connects to the database in the background and
 * lets the user squash a beetle meanwhile. The button that leaves the screen stays disabled until the
 * connection is ready, so the screen never hides a failed start.
 */
public final class SplashView extends BorderPane {

    private final Label topStatus = Ui.label("BOOTING...", "mono");
    private final Label status = Ui.label(Captions.loading(0), "mono");
    private final Button enter;
    private final Timeline cycle;
    private int step;

    /**
     * Creates the screen.
     *
     * @param onEnter runs when the user presses the enter button, after the connection is ready
     */
    public SplashView(Runnable onEnter) {
        setPadding(new Insets(24, 40, 24, 40));

        VBox left = new VBox(2, Ui.label("BUGTRACK / 01", "mono"), topStatus);
        VBox right = new VBox(2, Ui.label("JAVA 17 · JAVAFX", "mono"), Ui.label("WHACK WHILE YOU WAIT", "mono"));
        right.setAlignment(Pos.TOP_RIGHT);
        HBox top = new HBox(left, Ui.grow(), right);
        setTop(top);

        Label headline = Ui.label("digging up bugs", "headline");
        Label dot = Ui.label(".", "headline");
        dot.setStyle("-fx-text-fill: -pink;");
        HBox title = new HBox(headline, dot);
        title.setAlignment(Pos.CENTER);
        Label tagline = Ui.label("Something is crawling out of the mud. Grab a hammer.", "tagline");
        ScaledBox scene = MudScene.fitted(Captions.SCENE_START, true);
        VBox center = new VBox(8, title, tagline, scene);
        center.setAlignment(Pos.TOP_CENTER);
        center.setPadding(new Insets(10, 0, 10, 0));
        VBox.setVgrow(scene, Priority.ALWAYS);
        setCenter(center);

        enter = Ui.darkPill("ENTER BUGTRACK  →", onEnter);
        enter.setDefaultButton(true);
        enter.setDisable(true);
        HBox bottom = new HBox(status, Ui.grow(), enter);
        bottom.setAlignment(Pos.CENTER_LEFT);
        setBottom(bottom);

        cycle = new Timeline(new KeyFrame(Duration.seconds(1.1), event -> status.setText(Captions.loading(++step))));
        cycle.setCycleCount(Animation.INDEFINITE);
        cycle.play();
    }

    /** Call this when the database connection is ready: it stops the waiting lines and enables the button. */
    public void ready() {
        cycle.stop();
        status.setText(Captions.READY);
        topStatus.setText("READY");
        enter.setDisable(false);
        enter.requestFocus();
    }
}
