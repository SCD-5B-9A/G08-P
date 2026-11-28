package com.bugtrack.controller.fun;

import javafx.geometry.Orientation;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;

/**
 * Holds one fixed-size picture and shrinks it to fit the space it is given, keeping its proportions.
 * It never makes the picture larger than its design size. Mouse positions inside the picture stay in
 * the picture's own coordinates, so a scene drawn for 620 by 440 keeps working when it is shown smaller.
 */
public final class ScaledBox extends Pane {

    private static final double MIN_SIDE = 120;

    private final Region content;
    private final double designWidth;
    private final double designHeight;
    private final boolean centered;

    /**
     * Creates the box.
     *
     * @param content      the picture; it is resized to its design size
     * @param designWidth  the width the picture was drawn for
     * @param designHeight the height the picture was drawn for
     * @param centered     {@code true} to center the picture horizontally, {@code false} to keep it at the left
     */
    public ScaledBox(Region content, double designWidth, double designHeight, boolean centered) {
        this.content = content;
        this.designWidth = designWidth;
        this.designHeight = designHeight;
        this.centered = centered;
        getChildren().add(content);
    }

    @Override
    protected void layoutChildren() {
        double width = getWidth();
        double height = getHeight();
        if (width <= 0) {
            return;
        }
        double scale = Math.min(1.0, width / designWidth);
        if (height > 0) {
            scale = Math.min(scale, height / designHeight);
        }
        content.resize(designWidth, designHeight);
        content.setScaleX(scale);
        content.setScaleY(scale);
        double left = centered ? (width - designWidth * scale) / 2 : 0;
        content.setLayoutX(left - (designWidth - designWidth * scale) / 2);
        content.setLayoutY(-(designHeight - designHeight * scale) / 2);
    }

    @Override
    public Orientation getContentBias() {
        return Orientation.HORIZONTAL;
    }

    @Override
    protected double computePrefWidth(double height) {
        return designWidth;
    }

    @Override
    protected double computePrefHeight(double width) {
        if (width < 0) {
            return designHeight;
        }
        return designHeight * Math.min(1.0, width / designWidth);
    }

    @Override
    protected double computeMinWidth(double height) {
        return MIN_SIDE;
    }

    @Override
    protected double computeMinHeight(double width) {
        return MIN_SIDE;
    }
}
