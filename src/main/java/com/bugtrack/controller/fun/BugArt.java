package com.bugtrack.controller.fun;

import java.util.ArrayList;
import java.util.List;
import javafx.animation.Animation;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Paint;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Color;
import javafx.scene.paint.Stop;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Ellipse;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.SVGPath;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.shape.StrokeLineJoin;
import javafx.scene.transform.Rotate;
import javafx.scene.transform.Scale;
import javafx.util.Duration;

/**
 * Draws the beetle, the mud, the hammer and the boot with plain JavaFX shapes. Every method builds a
 * fresh node tree in the coordinates of the 620 by 440 scene, so the same art can be used on several
 * screens at once.
 */
public final class BugArt {

    private static final Paint NONE = null;

    private static final LinearGradient MUD = new LinearGradient(0, 0, 0, 1, true, CycleMethod.NO_CYCLE,
            new Stop(0, Color.web("#735943")), new Stop(1, Color.web("#2a1d15")));

    private static final RadialGradient SHELL = new RadialGradient(0, 0, 0.38, 0.22, 0.95, true,
            CycleMethod.NO_CYCLE, new Stop(0, Color.web("#7cc9b3")), new Stop(0.22, Color.web("#2f7470")),
            new Stop(0.65, Color.web("#0f2527")), new Stop(1, Color.web("#060c0d")));

    private static final RadialGradient PRONOTUM = new RadialGradient(0, 0, 0.4, 0.25, 0.9, true,
            CycleMethod.NO_CYCLE, new Stop(0, Color.web("#b8a456")), new Stop(0.4, Color.web("#4f5a2e")),
            new Stop(1, Color.web("#0f160f")));

    private static final RadialGradient SMALL_SHELL = new RadialGradient(0, 0, 0.4, 0.3, 0.9, true,
            CycleMethod.NO_CYCLE, new Stop(0, Color.web("#5fb0a0")), new Stop(0.6, Color.web("#1c4442")),
            new Stop(1, Color.web("#0a1414")));

    private static final LinearGradient STEEL = new LinearGradient(0, 0, 0, 1, true, CycleMethod.NO_CYCLE,
            new Stop(0, Color.web("#e3e8ec")), new Stop(0.5, Color.web("#8b939b")),
            new Stop(1, Color.web("#4b5158")));

    private BugArt() {
    }

    /**
     * Builds the mud behind the beetle: the ground with the hole it climbs out of and a few pebbles.
     *
     * @return the back layer of the scene
     */
    public static Group mudBack() {
        Group group = new Group();
        group.getChildren().add(fill("M-10 450V320Q30 266 110 262Q172 232 236 262L236 300H384L384 262"
                + "Q448 232 510 262Q590 266 630 320V450z", MUD));
        group.getChildren().add(ellipse(310, 296, 112, 34, Color.web("#150d09")));
        for (double[] p : new double[][] {{204, 284, 22, 12}, {422, 282, 24, 12}, {238, 302, 16, 9},
                {388, 304, 18, 9}}) {
            group.getChildren().add(ellipse(p[0], p[1], p[2], p[3], Color.web("#6a5240")));
        }
        group.getChildren().add(ellipse(200, 280, 12, 3, Color.web("#8f7156", 0.55)));
        group.getChildren().add(ellipse(418, 278, 14, 3, Color.web("#8f7156", 0.55)));
        for (double[] p : new double[][] {{96, 300, 7}, {130, 310, 4}, {520, 296, 8}, {560, 312, 4}}) {
            group.getChildren().add(circle(p[0], p[1], p[2], Color.web("#4b382b")));
        }
        return group;
    }

    /**
     * Builds the mud in front of the beetle, so the bug seems to climb out from behind it.
     *
     * @return the front layer of the scene
     */
    public static Group mudFront() {
        Group group = new Group();
        group.getChildren().add(fill("M-10 450V372Q28 342 92 354Q132 330 192 348Q252 334 300 352"
                + "Q356 332 418 348Q480 330 530 354Q592 342 630 372V450z", MUD));
        group.getChildren().add(fill("M262 346C282 330 338 330 358 346L350 362C320 352 300 352 270 362z",
                Color.web("#5a4432")));
        group.getChildren().add(ellipse(200, 362, 30, 14, Color.web("#5d4533")));
        group.getChildren().add(ellipse(412, 366, 36, 15, Color.web("#523c2c")));
        group.getChildren().add(ellipse(120, 364, 26, 4, Color.web("#ffffff", 0.14)));
        group.getChildren().add(ellipse(450, 360, 34, 4, Color.web("#ffffff", 0.14)));
        group.getChildren().add(ellipse(300, 368, 18, 3, Color.web("#ffffff", 0.14)));
        return group;
    }

    /**
     * Builds the green smear that is left when the beetle is squashed. It starts invisible.
     *
     * @return the splat
     */
    public static Group splat() {
        Group group = new Group();
        group.getChildren().add(ellipse(310, 334, 96, 14, Color.web("#c8cf86")));
        group.getChildren().add(ellipse(318, 332, 58, 8, Color.web("#8b9a4e")));
        group.getChildren().add(stroke("M262 326 l-26 -4 M360 326 l30 -6 M310 322 l-4 -22", Color.web("#c8cf86"), 5));
        group.getChildren().add(ellipse(284, 326, 14, 5, Color.web("#0f2527")));
        group.getChildren().add(ellipse(344, 328, 10, 4, Color.web("#2f7470")));
        group.setVisible(false);
        return group;
    }

    /**
     * Builds the crumbs of mud that fly away when the beetle is hit. Each crumb is a circle inside a
     * rotated group, so moving the circle along x sends it in that group's direction.
     *
     * @return the crumbs, invisible until a hit
     */
    public static Group debris() {
        Group group = new Group();
        double[][] crumbs = {{-165, 7}, {-140, 5}, {-112, 8}, {-70, 6}, {-42, 7}, {-15, 5}};
        for (double[] crumb : crumbs) {
            Group holder = new Group(circle(310, 330, crumb[1], Color.web("#4b382b")));
            holder.getTransforms().add(new Rotate(crumb[0], 310, 330));
            group.getChildren().add(holder);
        }
        group.setVisible(false);
        return group;
    }

    /**
     * Builds the claw hammer. Its coordinates are those of a 200 by 200 box.
     *
     * @return the hammer
     */
    public static Group hammer() {
        Group group = new Group();
        SVGPath dark = stroke("M44 156L140 60", Color.web("#5e3d22"), 15);
        SVGPath wood = stroke("M44 156L140 60", Color.web("#b47f49"), 10);
        SVGPath grip = stroke("M112 88L140 60", Color.web("#222222"), 16);
        Group head = new Group();
        Rectangle face = new Rectangle(-36, -18, 72, 36);
        face.setArcWidth(14);
        face.setArcHeight(14);
        face.setFill(STEEL);
        face.setStroke(Color.web("#2c3137"));
        face.setStrokeWidth(2);
        Rectangle claw = new Rectangle(24, -20, 12, 40);
        claw.setArcWidth(6);
        claw.setArcHeight(6);
        claw.setFill(Color.web("#a7aeb5"));
        claw.setStroke(Color.web("#2c3137"));
        claw.setStrokeWidth(2);
        Rectangle shine = new Rectangle(-32, -13, 52, 5);
        shine.setArcWidth(5);
        shine.setArcHeight(5);
        shine.setFill(Color.web("#ffffff", 0.45));
        head.getChildren().addAll(face, claw, shine);
        head.getTransforms().add(new Rotate(45, 0, 0));
        head.setLayoutX(40);
        head.setLayoutY(160);
        group.getChildren().addAll(dark, wood, grip, head);
        return group;
    }

    /**
     * Builds the boot used for stomping. Its coordinates are those of a 100 by 160 box.
     *
     * @return the boot
     */
    public static Group boot() {
        Group group = new Group();
        Color leather = Color.web("#1c1c1c");
        Color edge = Color.web("#5a5a5a");
        group.getChildren().add(both("M18 24C18 8 38 2 56 4C78 6 84 24 80 50C78 72 70 90 50 94C32 96 20 80 18 60z",
                leather, edge, 2));
        group.getChildren().add(both("M30 110C30 102 40 100 52 101C64 102 70 108 69 120C68 138 62 150 48 150"
                + "C34 150 30 130 30 110z", leather, edge, 2));
        group.getChildren().add(stroke("M26 20H74M22 36H78M22 52H78M26 68H74M32 84H68M36 114H64M34 128H64M38 140H58",
                Color.web("#4d4d4d"), 5));
        return group;
    }

    /**
     * Builds a small beetle seen from above that faces right, used to mark a bug's status. It is 40
     * by 40 and is turned by the caller if needed.
     *
     * @return the small beetle
     */
    public static Group rider() {
        Group group = new Group();
        group.getChildren().add(stroke("M13 14L5 11M13 21L4 22M14 28L6 33M27 14L35 11M27 21L36 22M26 28L34 33"
                + "M17 7L13 2M23 7L27 2", Color.web("#17211f"), 1.6));
        Ellipse shell = new Ellipse(20, 25, 8, 11);
        shell.setFill(SMALL_SHELL);
        group.getChildren().add(shell);
        group.getChildren().add(stroke("M20 15V36", Color.web("#050a0a", 0.5), 1));
        group.getChildren().add(fill("M13 15C15 11 25 11 27 15C28 19 12 19 13 15z", Color.web("#4f5a2e")));
        group.getChildren().add(ellipse(20, 9, 5, 4.5, Color.web("#141b1b")));
        group.setRotate(90);
        return group;
    }

    /**
     * Builds the small squashed bug that marks a closed bug. It is 60 by 30.
     *
     * @return the squashed bug
     */
    public static Group squashedSmall() {
        Group group = new Group();
        group.getChildren().add(ellipse(30, 20, 27, 7, Color.web("#c8cf86")));
        group.getChildren().add(ellipse(32, 19, 16, 4, Color.web("#8b9a4e")));
        group.getChildren().add(ellipse(18, 17, 5, 2, Color.web("#0f2527")));
        group.getChildren().add(stroke("M8 16L2 13M52 16L58 12", Color.web("#c8cf86"), 3));
        return group;
    }

    /**
     * Builds the beetle that peeks out of a mound at the bottom of the sidebar. It is 230 by 92.
     *
     * @param loops receives the animation of the twitching antennae; the caller starts and stops it
     * @return the peeking beetle on its mound
     */
    public static Group peek(List<Timeline> loops) {
        Group group = new Group();
        SVGPath left = stroke("M100 56C88 40 74 32 58 30", Color.web("#1d2a29"), 2.4);
        SVGPath right = stroke("M130 56C142 40 156 32 172 30", Color.web("#1d2a29"), 2.4);
        wiggle(loops, left, 100, 56, -4, 5, 0.9, false);
        wiggle(loops, right, 130, 56, -5, 4, 1.1, true);
        group.getChildren().addAll(left, right,
                both("M86 84C86 56 144 56 144 84z", SMALL_SHELL, Color.web("#060a0a"), 1),
                fill("M100 64C100 44 130 44 130 64z", Color.web("#141b1b")),
                ellipse(100, 60, 4.5, 5.5, Color.web("#3b1f14")),
                ellipse(130, 60, 4.5, 5.5, Color.web("#3b1f14")),
                circle(99, 58, 1.4, Color.WHITE),
                circle(129, 58, 1.4, Color.WHITE),
                fill("M110 50C108 42 112 38 115 36C118 38 122 42 120 50z", Color.web("#2a1c14")),
                fill("M0 92V74Q30 62 62 74Q90 66 115 80Q145 66 168 74Q200 62 230 74V92z", Color.web("#4a3628")),
                fill("M0 92V82Q40 74 80 84Q115 78 150 84Q190 76 230 82V92z", Color.web("#35271c")));
        return group;
    }

    /**
     * The big beetle of the scene together with the animations of its legs and antennae.
     */
    public static final class Beetle {

        private final Group node;
        private final List<Timeline> loops;

        private Beetle(Group node, List<Timeline> loops) {
            this.node = node;
            this.loops = loops;
        }

        /** {@return the node tree of the beetle, in the coordinates of the 620 by 440 scene} */
        public Group node() {
            return node;
        }

        /** Starts the leg and antenna wiggle. */
        public void start() {
            loops.forEach(Animation::play);
        }

        /** Stops the leg and antenna wiggle. */
        public void stop() {
            loops.forEach(Animation::stop);
        }
    }

    /**
     * Builds the big beetle that climbs out of the mud: shell, head, six legs and two antennae.
     *
     * @return the beetle; call {@link Beetle#start()} to make its legs move
     */
    public static Beetle beetle() {
        List<Timeline> loops = new ArrayList<>();
        Group body = new Group();
        body.getChildren().add(side(loops, false));
        body.getChildren().add(side(loops, true));

        body.getChildren().add(fill("M310 214C262 214 238 262 242 320C246 380 280 430 310 440C340 430 374 380 378 320"
                + "C382 262 358 214 310 214z", SHELL));
        Group seams = new Group();
        seams.getChildren().add(stroke("M310 216V438", Color.web("#02090a", 0.5), 2.4));
        for (String d : new String[] {"M292 224C274 270 272 340 292 424", "M276 236C258 282 258 340 276 400",
                "M328 224C346 270 348 340 328 424", "M344 236C362 282 362 340 344 400"}) {
            seams.getChildren().add(stroke(d, Color.web("#02090a", 0.5), 1.3));
        }
        body.getChildren().add(seams);
        body.getChildren().add(stroke("M262 244C250 280 252 330 270 372", Color.web("#9de6d0", 0.45), 3));
        Ellipse glossA = ellipse(278, 268, 12, 46, Color.web("#ffffff", 0.2));
        glossA.setRotate(10);
        Ellipse glossB = ellipse(350, 262, 5, 22, Color.web("#ffffff", 0.12));
        glossB.setRotate(-8);
        body.getChildren().addAll(glossA, glossB);
        body.getChildren().add(fill("M294 292 q10 -16 28 -6 q14 10 4 22 q-16 10 -32 -2 z", Color.web("#4b382b")));
        body.getChildren().add(fill("M330 330 q8 -10 20 -4 q8 8 0 16 q-12 6 -20 -2 z", Color.web("#3e2e23")));
        body.getChildren().add(circle(276, 262, 5, Color.web("#4b382b")));
        body.getChildren().add(circle(346, 246, 4, Color.web("#3e2e23")));
        body.getChildren().add(ellipse(305, 296, 10, 3.5, Color.web("#ffffff", 0.2)));

        body.getChildren().add(both("M266 176C286 164 334 164 354 176C364 190 364 214 356 224C332 236 288 236 264 224"
                + "C256 214 256 190 266 176z", PRONOTUM, Color.web("#070b08"), 1.5));
        body.getChildren().add(stroke("M276 182C296 174 324 174 344 182", Color.web("#e6d58a", 0.4), 3));
        body.getChildren().add(stroke("M310 178V232", Color.web("#05080a", 0.45), 1.6));

        body.getChildren().add(both("M286 150C288 128 332 128 334 150C336 166 326 178 310 178C294 178 284 166 286 150z",
                Color.web("#141b1b"), Color.web("#050808"), 1.2));
        body.getChildren().add(stroke("M296 142C304 134 316 134 324 142", Color.web("#6b8d88", 0.5), 2.4));
        body.getChildren().add(stroke("M297 168 q8 -6 17 0", Color.web("#4b382b"), 5));
        body.getChildren().add(ellipse(285, 148, 9, 11, Color.web("#3b1f14")));
        body.getChildren().add(circle(282, 144, 3, Color.web("#ffffff", 0.85)));
        body.getChildren().add(ellipse(335, 148, 9, 11, Color.web("#3b1f14")));
        body.getChildren().add(circle(332, 144, 3, Color.web("#ffffff", 0.85)));
        body.getChildren().add(both("M300 136C294 120 296 106 308 98C304 110 306 124 308 136z",
                Color.web("#2a1c14"), Color.web("#0c0806"), 1));
        body.getChildren().add(both("M320 136C326 120 324 106 312 98C316 110 314 124 312 136z",
                Color.web("#2a1c14"), Color.web("#0c0806"), 1));
        return new Beetle(body, loops);
    }

    /** Builds the legs and the antenna of one side; the right side is the left one mirrored. */
    private static Group side(List<Timeline> loops, boolean mirrored) {
        Group side = new Group();

        Group antenna = new Group();
        SVGPath feeler = stroke("M298 138C280 104 256 86 222 72", Color.web("#3a5450"), 3.6);
        SVGPath beads = stroke("M298 138C280 104 256 86 222 72", Color.web("#0a1010"), 4.8);
        beads.setStrokeLineCap(StrokeLineCap.BUTT);
        beads.getStrokeDashArray().setAll(1.0, 7.0);
        antenna.getChildren().addAll(feeler, beads);
        wiggle(loops, antenna, 298, 138, -6, 7, 1.2, false);
        side.getChildren().add(antenna);

        Group upper = new Group();
        upper.getChildren().addAll(
                stroke("M276 200L226 186", Color.web("#17211f"), 9),
                stroke("M226 186L190 226", Color.web("#1d2b29"), 6.5),
                stroke("M190 226L178 262", Color.web("#26383a"), 3.6),
                dotted("M226 186L190 226"),
                circle(226, 186, 5.5, Color.web("#2a3f3c")),
                stroke("M178 262 l-8 9 M178 262 l5 10", Color.web("#0e1514"), 2));
        wiggle(loops, upper, 276, 200, -5, 6, 0.55, false);

        Group middle = new Group();
        middle.getChildren().addAll(
                stroke("M266 238L212 244", Color.web("#17211f"), 9),
                stroke("M212 244L174 278", Color.web("#1d2b29"), 6.5),
                stroke("M174 278L162 306", Color.web("#26383a"), 3.6),
                dotted("M212 244L174 278"),
                circle(212, 244, 5.5, Color.web("#2a3f3c")),
                stroke("M162 306 l-8 8 M162 306 l5 10", Color.web("#0e1514"), 2));
        wiggle(loops, middle, 266, 238, -5, 6, 0.5, true);

        Group lower = new Group();
        lower.getChildren().addAll(
                stroke("M262 280L214 304", Color.web("#17211f"), 9),
                stroke("M214 304L184 340", Color.web("#1d2b29"), 6.5),
                stroke("M184 340L170 368", Color.web("#26383a"), 3.6),
                circle(214, 304, 5.5, Color.web("#2a3f3c")));
        wiggle(loops, lower, 262, 280, -5, 6, 0.6, false);

        side.getChildren().addAll(upper, middle, lower);
        if (mirrored) {
            side.getTransforms().add(new Scale(-1, 1, 310, 0));
        }
        return side;
    }

    /**
     * Swings a node back and forth around a pivot.
     *
     * @param loops    collects the animation so it can be started and stopped
     * @param node     the node to swing
     * @param pivotX   x of the pivot
     * @param pivotY   y of the pivot
     * @param from     the first angle in degrees
     * @param to       the second angle in degrees
     * @param seconds  the time of one swing
     * @param reversed swings the other way round
     */
    private static void wiggle(List<Timeline> loops, Node node, double pivotX, double pivotY, double from,
                               double to, double seconds, boolean reversed) {
        Rotate rotate = new Rotate(reversed ? to : from, pivotX, pivotY);
        node.getTransforms().add(rotate);
        Timeline timeline = new Timeline(
                new KeyFrame(Duration.ZERO, new KeyValue(rotate.angleProperty(), reversed ? to : from)),
                new KeyFrame(Duration.seconds(seconds),
                        new KeyValue(rotate.angleProperty(), reversed ? from : to, Interpolator.EASE_BOTH)));
        timeline.setAutoReverse(true);
        timeline.setCycleCount(Animation.INDEFINITE);
        loops.add(timeline);
    }

    private static SVGPath dotted(String d) {
        SVGPath path = stroke(d, Color.web("#8aa39e"), 1.6);
        path.setStrokeLineCap(StrokeLineCap.BUTT);
        path.getStrokeDashArray().setAll(1.0, 6.0);
        return path;
    }

    private static SVGPath fill(String d, Paint paint) {
        SVGPath path = new SVGPath();
        path.setContent(d);
        path.setFill(paint);
        return path;
    }

    private static SVGPath stroke(String d, Color color, double width) {
        SVGPath path = new SVGPath();
        path.setContent(d);
        path.setFill(NONE);
        path.setStroke(color);
        path.setStrokeWidth(width);
        path.setStrokeLineCap(StrokeLineCap.ROUND);
        path.setStrokeLineJoin(StrokeLineJoin.ROUND);
        return path;
    }

    private static SVGPath both(String d, Paint paint, Color outline, double width) {
        SVGPath path = fill(d, paint);
        path.setStroke(outline);
        path.setStrokeWidth(width);
        return path;
    }

    private static Ellipse ellipse(double cx, double cy, double rx, double ry, Paint paint) {
        Ellipse ellipse = new Ellipse(cx, cy, rx, ry);
        ellipse.setFill(paint);
        return ellipse;
    }

    private static Circle circle(double cx, double cy, double radius, Paint paint) {
        Circle circle = new Circle(cx, cy, radius);
        circle.setFill(paint);
        return circle;
    }
}
