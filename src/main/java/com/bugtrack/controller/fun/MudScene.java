package com.bugtrack.controller.fun;

import java.util.ArrayList;
import java.util.List;
import javafx.animation.Animation;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.PauseTransition;
import javafx.animation.Timeline;
import javafx.beans.value.WritableValue;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.scene.transform.Rotate;
import javafx.scene.transform.Scale;
import javafx.util.Duration;

/**
 * A beetle that claws its way out of a hole in the mud and can be squashed with a hammer or a boot.
 * It is only for fun: it never touches a service or the database. The picture is drawn for a
 * {@value #WIDTH} by {@value #HEIGHT} area; wrap it in a {@link ScaledBox} to fit smaller spaces. All
 * animations stop when the scene leaves the window and start again when it comes back.
 */
public final class MudScene extends Pane {

    /** The width the scene is drawn for. */
    public static final double WIDTH = 620;

    /** The height the scene is drawn for. */
    public static final double HEIGHT = 440;

    private enum Phase { IN, IDLE, HIT }

    private final BugArt.Beetle beetle = BugArt.beetle();
    private final Group bug = beetle.node();
    private final Rotate tilt = new Rotate(0, 310, 330);
    private final Scale squash = new Scale(1, 1, 310, 330);
    private final Group splat = BugArt.splat();
    private final Scale splatScale = new Scale(1, 1, 310, 336);
    private final Group debris = BugArt.debris();

    private final Group hammerHolder = new Group();
    private final Rotate swing = new Rotate(0, 0, 0);
    private final Group bootHolder = new Group();
    private final Group bootArt = BugArt.boot();
    private final Scale bootScale = new Scale(1, 1, 50, 60);

    private final Label pop = new Label();
    private final Label caption = new Label();
    private final Label counter = new Label();
    private final ToggleButton hammerButton = new ToggleButton("HAMMER");
    private final ToggleButton stompButton = new ToggleButton("STOMP");

    private final List<Animation> pending = new ArrayList<>();
    private Animation bugAnimation;
    private Animation toolAnimation;
    private Animation popAnimation;
    private Phase phase = Phase.IN;
    private int squashed;
    private int swings;

    /**
     * Creates the scene.
     *
     * @param startCaption the first caption, shown at the bottom
     */
    public MudScene(String startCaption) {
        setPrefSize(WIDTH, HEIGHT);
        setMinSize(WIDTH, HEIGHT);
        setMaxSize(WIDTH, HEIGHT);
        setCursor(Cursor.CROSSHAIR);
        setAccessibleText("A glossy beetle clawing its way out of a hole in the mud");
        Rectangle clip = new Rectangle(WIDTH, HEIGHT);
        clip.setArcWidth(28);
        clip.setArcHeight(28);
        setClip(clip);

        Rectangle backdrop = new Rectangle(WIDTH, HEIGHT, Color.web("#f3f1ec"));
        bug.getTransforms().addAll(tilt, squash);
        splat.getTransforms().add(splatScale);

        Group hammerArt = BugArt.hammer();
        hammerArt.setLayoutX(-140);
        hammerArt.setLayoutY(-60);
        Group hammerSwing = new Group(hammerArt);
        hammerSwing.getTransforms().add(swing);
        hammerHolder.getChildren().add(hammerSwing);
        bootArt.setLayoutX(-50);
        bootArt.setLayoutY(-60);
        bootArt.getTransforms().add(bootScale);
        bootHolder.getChildren().add(bootArt);
        hammerHolder.setMouseTransparent(true);
        bootHolder.setMouseTransparent(true);
        hideTools();

        pop.getStyleClass().add("scene-pop");
        pop.setRotate(-7);
        pop.setVisible(false);
        pop.setMouseTransparent(true);

        ToggleGroup tools = new ToggleGroup();
        hammerButton.setToggleGroup(tools);
        stompButton.setToggleGroup(tools);
        hammerButton.getStyleClass().add("chip");
        stompButton.getStyleClass().add("chip");
        hammerButton.setSelected(true);
        tools.selectedToggleProperty().addListener((observable, before, now) -> {
            if (now == null) {
                tools.selectToggle(before);
            }
        });
        hammerHolder.visibleProperty().bind(hammerButton.selectedProperty());
        bootHolder.visibleProperty().bind(stompButton.selectedProperty());
        HBox toolRow = new HBox(6, hammerButton, stompButton);
        toolRow.relocate(14, 12);

        counter.getStyleClass().add("scene-counter");
        showCount();
        StackPane counterBox = box(counter, Pos.TOP_RIGHT, WIDTH - 214, 14, 200, 24);

        caption.getStyleClass().add("scene-caption");
        caption.setWrapText(true);
        caption.setText(startCaption);
        caption.setMaxWidth(430);
        StackPane captionBox = box(caption, Pos.BOTTOM_LEFT, 24, HEIGHT - 104, 440, 90);
        captionBox.setMouseTransparent(true);

        Button smash = new Button("SMASH");
        smash.getStyleClass().add("scene-button");
        smash.setOnAction(event -> strike(310, 240, true));
        StackPane smashBox = box(smash, Pos.CENTER_RIGHT, WIDTH - 146, HEIGHT - 58, 130, 40);

        for (Node control : List.of(hammerButton, stompButton, smash)) {
            control.addEventHandler(MouseEvent.MOUSE_CLICKED, MouseEvent::consume);
        }

        getChildren().addAll(backdrop, BugArt.mudBack(), bug, splat, BugArt.mudFront(), debris,
                hammerHolder, bootHolder, pop, captionBox, counterBox, toolRow, smashBox);

        setOnMouseMoved(event -> moveTool(event.getX(), event.getY()));
        setOnMouseExited(event -> hideTools());
        setOnMouseClicked(event -> strike(event.getX(), event.getY(), isOnBug(event.getX(), event.getY())));
        sceneProperty().addListener((observable, before, now) -> {
            if (now == null) {
                halt();
            } else {
                wake();
            }
        });
    }

    /**
     * Wraps a new scene in a box that shrinks it to the available space.
     *
     * @param startCaption the first caption
     * @param centered     {@code true} to center the scene horizontally, {@code false} to keep it at the left
     * @return the box to place on a screen
     */
    public static ScaledBox fitted(String startCaption, boolean centered) {
        return new ScaledBox(new MudScene(startCaption), WIDTH, HEIGHT, centered);
    }

    /** {@return how many times the beetle was squashed since the scene was created} */
    public int squashedCount() {
        return squashed;
    }

    private static StackPane box(Node child, Pos alignment, double x, double y, double width, double height) {
        StackPane box = new StackPane(child);
        box.setAlignment(alignment);
        box.setPrefSize(width, height);
        box.setMinSize(width, height);
        box.setMaxSize(width, height);
        box.setPickOnBounds(false);
        box.relocate(x, y);
        return box;
    }

    private static boolean isOnBug(double x, double y) {
        return x > 215 && x < 405 && y > 95 && y < 350;
    }

    private void wake() {
        beetle.start();
        enter(Phase.IN);
    }

    private void halt() {
        beetle.stop();
        stopAll(bugAnimation, toolAnimation, popAnimation);
        new ArrayList<>(pending).forEach(Animation::stop);
        pending.clear();
    }

    private static void stopAll(Animation... animations) {
        for (Animation animation : animations) {
            if (animation != null) {
                animation.stop();
            }
        }
    }

    private void moveTool(double x, double y) {
        hammerHolder.setTranslateX(x + 76);
        hammerHolder.setTranslateY(y - 124);
        bootHolder.setTranslateX(x);
        bootHolder.setTranslateY(y);
    }

    private void hideTools() {
        moveTool(-400, -400);
    }

    private void showCount() {
        counter.setText("SQUASHED · " + squashed);
    }

    private void strike(double x, double y, boolean onBug) {
        int hitsBefore = squashed;
        int swingsBefore = swings;
        swings++;
        moveTool(x, y);
        playSwing();
        if (onBug && phase != Phase.HIT) {
            squashed++;
            showCount();
            caption.setText(Captions.hit(hitsBefore));
            showPop(Captions.pop(hitsBefore, hammerButton.isSelected()), x, y);
            enter(Phase.HIT);
        } else if (onBug) {
            caption.setText(Captions.ALREADY_FLAT);
            pop.setVisible(false);
        } else {
            caption.setText(Captions.miss(swingsBefore));
            pop.setVisible(false);
        }
    }

    /** Switches the beetle to a new phase: climbing out, struggling in the hole, or being squashed. */
    private void enter(Phase next) {
        phase = next;
        stopAll(bugAnimation);
        tilt.setAngle(0);
        squash.setX(1);
        squash.setY(1);
        bug.setTranslateY(0);
        boolean hit = next == Phase.HIT;
        splat.setVisible(hit);
        debris.setVisible(hit);
        switch (next) {
            case IN -> bugAnimation = climbOut();
            case IDLE -> bugAnimation = struggle();
            case HIT -> {
                bugAnimation = flatten();
                playSplat();
                later(2.3, () -> {
                    if (phase == Phase.HIT) {
                        enter(Phase.IN);
                    }
                });
            }
            default -> throw new IllegalStateException("Unknown phase " + next);
        }
        bugAnimation.play();
    }

    private Animation climbOut() {
        Timeline climb = new Timeline(
                frame(0, value(bug.translateYProperty(), 210), value(tilt.angleProperty(), 0)),
                frame(0.84, value(bug.translateYProperty(), 150), value(tilt.angleProperty(), -3)),
                frame(1.32, value(bug.translateYProperty(), 100), value(tilt.angleProperty(), 2)),
                frame(1.8, value(bug.translateYProperty(), 40), value(tilt.angleProperty(), -2)),
                frame(2.4, value(bug.translateYProperty(), 0), value(tilt.angleProperty(), 0)));
        climb.setOnFinished(event -> {
            if (phase == Phase.IN) {
                enter(Phase.IDLE);
            }
        });
        return climb;
    }

    private Animation struggle() {
        Timeline struggle = new Timeline(
                frame(0, value(tilt.angleProperty(), -2.5), value(bug.translateYProperty(), 2)),
                frame(1.6, value(tilt.angleProperty(), 2.5), value(bug.translateYProperty(), -3)));
        struggle.setAutoReverse(true);
        struggle.setCycleCount(Animation.INDEFINITE);
        return struggle;
    }

    private Animation flatten() {
        return new Timeline(
                frame(0, value(squash.xProperty(), 1), value(squash.yProperty(), 1),
                        value(bug.translateYProperty(), 0)),
                frame(0.22, value(squash.xProperty(), 1), value(squash.yProperty(), 1)),
                frame(0.6, value(squash.xProperty(), 1.18), value(squash.yProperty(), 0.14)),
                frame(1.35, value(squash.xProperty(), 1.18), value(squash.yProperty(), 0.14)),
                frame(1.72, value(squash.xProperty(), 1.1), value(squash.yProperty(), 0.14),
                        value(bug.translateYProperty(), 260)));
    }

    /** Shows the green smear and sends the crumbs of mud flying. */
    private void playSplat() {
        splat.setOpacity(0);
        splatScale.setX(0.2);
        splatScale.setY(0.1);
        Timeline smear = new Timeline(
                frame(0.22, value(splatScale.xProperty(), 0.2), value(splatScale.yProperty(), 0.1),
                        value(splat.opacityProperty(), 0)),
                frame(0.62, value(splatScale.xProperty(), 1), value(splatScale.yProperty(), 1),
                        value(splat.opacityProperty(), 1)));
        List<KeyValue> start = new ArrayList<>();
        List<KeyValue> end = new ArrayList<>();
        for (Node holder : debris.getChildren()) {
            Node crumb = ((Group) holder).getChildren().get(0);
            crumb.setTranslateX(0);
            crumb.setOpacity(1);
            start.add(new KeyValue(crumb.translateXProperty(), 0));
            start.add(new KeyValue(crumb.opacityProperty(), 1));
            end.add(new KeyValue(crumb.translateXProperty(), 95, Interpolator.EASE_OUT));
            end.add(new KeyValue(crumb.opacityProperty(), 0));
        }
        Timeline crumbs = new Timeline(
                new KeyFrame(Duration.seconds(0.2), start.toArray(new KeyValue[0])),
                new KeyFrame(Duration.seconds(1.1), end.toArray(new KeyValue[0])));
        track(smear);
        track(crumbs);
        smear.play();
        crumbs.play();
    }

    /** Swings the hammer or stamps the boot once. */
    private void playSwing() {
        stopAll(toolAnimation);
        if (hammerButton.isSelected()) {
            Timeline hit = new Timeline(
                    frame(0, value(swing.angleProperty(), 38)),
                    new KeyFrame(Duration.seconds(0.231),
                            new KeyValue(swing.angleProperty(), -3, Interpolator.EASE_IN)),
                    frame(0.286, value(swing.angleProperty(), 3)),
                    frame(0.42, value(swing.angleProperty(), 38)));
            hit.setOnFinished(event -> swing.setAngle(0));
            toolAnimation = hit;
        } else {
            Timeline stomp = new Timeline(
                    frame(0, value(bootScale.xProperty(), 1.4), value(bootScale.yProperty(), 1.4),
                            value(bootArt.translateYProperty(), -40), value(bootArt.opacityProperty(), 0.85)),
                    frame(0.3, value(bootScale.xProperty(), 1), value(bootScale.yProperty(), 1),
                            value(bootArt.translateYProperty(), 0), value(bootArt.opacityProperty(), 1)),
                    frame(0.42, value(bootScale.xProperty(), 0.97), value(bootScale.yProperty(), 0.97)),
                    frame(0.6, value(bootScale.xProperty(), 1.4), value(bootScale.yProperty(), 1.4),
                            value(bootArt.translateYProperty(), -40), value(bootArt.opacityProperty(), 0.85)));
            stomp.setOnFinished(event -> {
                bootScale.setX(1);
                bootScale.setY(1);
                bootArt.setTranslateY(0);
                bootArt.setOpacity(1);
            });
            toolAnimation = stomp;
        }
        toolAnimation.play();
    }

    /** Shows the shout, such as THWACK, near the place of the hit and lets it fade away. */
    private void showPop(String text, double x, double y) {
        stopAll(popAnimation);
        pop.setText(text);
        pop.relocate(Math.max(10, Math.min(470, x - 50)), Math.max(10, y - 120));
        pop.setVisible(true);
        Timeline shout = new Timeline(
                frame(0, value(pop.opacityProperty(), 0), value(pop.scaleXProperty(), 0.4),
                        value(pop.scaleYProperty(), 0.4), value(pop.translateYProperty(), 0)),
                frame(0.135, value(pop.opacityProperty(), 1), value(pop.scaleXProperty(), 1.15),
                        value(pop.scaleYProperty(), 1.15)),
                frame(0.63, value(pop.opacityProperty(), 1), value(pop.scaleXProperty(), 1.07),
                        value(pop.scaleYProperty(), 1.07)),
                frame(0.9, value(pop.opacityProperty(), 0), value(pop.scaleXProperty(), 1),
                        value(pop.scaleYProperty(), 1), value(pop.translateYProperty(), -26)));
        shout.setOnFinished(event -> pop.setVisible(false));
        popAnimation = shout;
        shout.play();
    }

    private void later(double seconds, Runnable action) {
        PauseTransition pause = new PauseTransition(Duration.seconds(seconds));
        pause.setOnFinished(event -> {
            pending.remove(pause);
            action.run();
        });
        track(pause);
        pause.play();
    }

    private void track(Animation animation) {
        pending.add(animation);
        animation.statusProperty().addListener((observable, before, now) -> {
            if (now == Animation.Status.STOPPED) {
                pending.remove(animation);
            }
        });
    }

    private static KeyFrame frame(double seconds, KeyValue... values) {
        return new KeyFrame(Duration.seconds(seconds), values);
    }

    private static <T> KeyValue value(WritableValue<T> target, T end) {
        return new KeyValue(target, end);
    }
}
