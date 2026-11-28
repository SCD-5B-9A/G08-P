package com.bugtrack.controller.fun;

import java.util.ArrayList;
import java.util.List;
import javafx.animation.Animation;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.geometry.Bounds;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Rectangle;
import javafx.util.Duration;

/**
 * The lifecycle of a bug drawn as a track with one dot per status. A small beetle crawls to the dot of
 * the current status; when the bug is closed a squashed beetle lies on the last dot. The track only
 * shows the status it is given; it cannot change it.
 */
public final class LifecycleTrack extends Pane {

    private static final double SIDE = 28;
    private static final double LINE_Y = 66;
    private static final double HEIGHT = 124;
    private static final Color INK = Color.web("#141414");
    private static final Color PINK = Color.web("#ff8aa0");
    private static final Color PAPER = Color.web("#f3f1ec");

    private final int count;
    private final int current;
    private final boolean closed;
    private final Rectangle base = new Rectangle();
    private final Rectangle progress = new Rectangle();
    private final List<Circle> dots = new ArrayList<>();
    private final List<Label> labels = new ArrayList<>();
    private final Node marker;
    private final Timeline bob;
    private boolean entered;

    /**
     * Creates the track.
     *
     * @param names   the caption of each status, in lifecycle order; at least two
     * @param current the index of the current status; values outside the list are moved into it
     * @param closed  {@code true} if the bug is closed, so the beetle is shown squashed
     */
    public LifecycleTrack(List<String> names, int current, boolean closed) {
        if (names == null || names.size() < 2) {
            throw new IllegalArgumentException("A track needs at least two statuses");
        }
        this.count = names.size();
        this.current = Math.max(0, Math.min(current, count - 1));
        this.closed = closed;

        base.setFill(Color.web("#141414", 0.18));
        base.setArcWidth(3);
        base.setArcHeight(3);
        progress.setFill(INK);
        progress.setArcWidth(3);
        progress.setArcHeight(3);
        getChildren().addAll(base, progress);

        for (int i = 0; i < count; i++) {
            Circle dot = new Circle(7);
            if (i == this.current) {
                dot.setFill(PINK);
                dot.setStroke(INK);
            } else if (i < this.current) {
                dot.setFill(INK);
                dot.setStroke(INK);
            } else {
                dot.setFill(PAPER);
                dot.setStroke(Color.web("#141414", 0.5));
            }
            dot.setStrokeWidth(2);
            dots.add(dot);
            Label label = new Label(names.get(i));
            label.getStyleClass().add("mono");
            if (i <= this.current) {
                label.setStyle("-fx-text-fill: #141414;");
            }
            labels.add(label);
            getChildren().addAll(dot, label);
        }

        marker = closed ? BugArt.squashedSmall() : BugArt.rider();
        marker.setMouseTransparent(true);
        getChildren().add(marker);

        bob = new Timeline(
                new KeyFrame(Duration.ZERO, new KeyValue(marker.translateYProperty(), 0)),
                new KeyFrame(Duration.seconds(0.8),
                        new KeyValue(marker.translateYProperty(), -3, Interpolator.EASE_BOTH)));
        bob.setAutoReverse(true);
        bob.setCycleCount(Animation.INDEFINITE);
        sceneProperty().addListener((observable, before, now) -> {
            if (now == null) {
                bob.stop();
            } else if (!closed) {
                bob.play();
            }
        });
        setAccessibleText("Lifecycle: " + names.get(this.current));
    }

    @Override
    protected void layoutChildren() {
        double usable = Math.max(1, getWidth() - 2 * SIDE);
        double step = usable / (count - 1);
        base.setX(SIDE);
        base.setY(LINE_Y);
        base.setWidth(usable);
        base.setHeight(3);
        progress.setX(SIDE);
        progress.setY(LINE_Y);
        progress.setWidth(step * current);
        progress.setHeight(3);
        for (int i = 0; i < count; i++) {
            double x = SIDE + step * i;
            dots.get(i).setCenterX(x);
            dots.get(i).setCenterY(LINE_Y + 1.5);
            Label label = labels.get(i);
            label.autosize();
            label.relocate(x - label.getWidth() / 2, LINE_Y + 20);
        }
        double x = SIDE + step * current;
        Bounds box = marker.getLayoutBounds();
        marker.relocate(x - box.getWidth() / 2, LINE_Y - box.getHeight() - 8);
        if (!entered && getWidth() > 0) {
            entered = true;
            enter(x);
        }
    }

    /** Lets the beetle crawl from the first dot to the current one, or fades in the squashed one. */
    private void enter(double targetX) {
        if (closed) {
            marker.setOpacity(0);
            new Timeline(
                    new KeyFrame(Duration.ZERO, new KeyValue(marker.opacityProperty(), 0)),
                    new KeyFrame(Duration.seconds(0.5), new KeyValue(marker.opacityProperty(), 1))).play();
            return;
        }
        if (current == 0) {
            return;
        }
        double from = SIDE - targetX;
        marker.setTranslateX(from);
        Timeline crawl = new Timeline(
                new KeyFrame(Duration.ZERO, new KeyValue(marker.translateXProperty(), from)),
                new KeyFrame(Duration.seconds(0.7),
                        new KeyValue(marker.translateXProperty(), 0, Interpolator.EASE_OUT)));
        crawl.play();
    }

    @Override
    protected double computePrefHeight(double width) {
        return HEIGHT;
    }

    @Override
    protected double computeMinHeight(double width) {
        return HEIGHT;
    }

    @Override
    protected double computePrefWidth(double height) {
        return 600;
    }
}
