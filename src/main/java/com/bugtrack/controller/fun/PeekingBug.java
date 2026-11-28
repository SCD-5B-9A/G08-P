package com.bugtrack.controller.fun;

import java.util.ArrayList;
import java.util.List;
import javafx.animation.Animation;
import javafx.animation.Timeline;
import javafx.scene.Group;
import javafx.scene.layout.Pane;
import javafx.scene.shape.Rectangle;
import javafx.scene.transform.Scale;

/**
 * A small beetle that peeks out of a mound of mud and twitches its antennae. It sits above the user
 * strip of the sidebar. The animation only runs while the picture is on screen.
 */
public final class PeekingBug extends Pane {

    private static final double DESIGN_WIDTH = 230;
    private static final double DESIGN_HEIGHT = 92;

    /**
     * Creates the picture.
     *
     * @param width the width to draw it at; the height follows from the proportions
     */
    public PeekingBug(double width) {
        double scale = width / DESIGN_WIDTH;
        double height = DESIGN_HEIGHT * scale;
        List<Timeline> loops = new ArrayList<>();
        Group art = BugArt.peek(loops);
        art.getTransforms().add(new Scale(scale, scale, 0, 0));
        getChildren().add(art);
        setPrefSize(width, height);
        setMinSize(width, height);
        setMaxSize(width, height);
        setClip(new Rectangle(width, height));
        setMouseTransparent(true);
        setAccessibleText("A beetle peeking out of the mud");
        sceneProperty().addListener((observable, before, now) -> {
            if (now == null) {
                loops.forEach(Animation::stop);
            } else {
                loops.forEach(Animation::play);
            }
        });
    }
}
