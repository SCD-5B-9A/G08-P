package com.bugtrack.controller.fun;

import java.util.List;

/**
 * All the funny texts of the interface in one place, so a caption can be changed without touching
 * a screen. The class is plain Java without any JavaFX type, so it is easy to test.
 */
public final class Captions {

    /** What the beetle scene says when it first appears. */
    public static final String SCENE_START =
            "Something is stirring in the mud... whack it before it files a ticket.";

    /** What the scene says when the bug is hit again while it is still flat. */
    public static final String ALREADY_FLAT = "Already flat. Show some respect.";

    /** What a closed bug says in its detail page. */
    public static final String BUG_CLOSED = "Squashed. Verified. Closed. It is not coming back. (Unless it does.)";

    /** The status line of the start screen once the database is connected. */
    public static final String READY = "ready. go squash things.";

    private static final List<String> HIT = List.of(
            "Nope. Back in the mud.",
            "Regression? Not today.",
            "\"Works on my machine.\" Not anymore.",
            "Verified by QA. Closed by hammer.",
            "Duplicate detected. Squished anyway.",
            "That was not a feature.",
            "Fixed in v2.0. Probably.",
            "One less ticket for Monday.");

    private static final List<String> MISS = List.of(
            "You hit the mud. The mud is fine.",
            "Too slow. Bugs do not wait for sprints.",
            "Missed! It is laughing at your commit history.",
            "Whoosh. Wrong line number.",
            "That one just moved to the backlog.");

    private static final List<String> HAMMER_POPS = List.of("THWACK!", "SPLAT!", "CRUNCH!");

    private static final List<String> STOMP_POPS = List.of("STOMP!", "SQUISH!", "CRUNCH!");

    private static final List<String> LOADING = List.of(
            "waking up the database...",
            "asking github who broke it...",
            "digging through the mud...",
            "counting legs (all six, hopefully)...",
            "teaching the hammer some manners...",
            "polishing the magnifying glass...");

    private Captions() {
    }

    /**
     * Returns the caption for a successful hit.
     *
     * @param hits how many bugs were squashed before this one, zero or more
     * @return a caption; the list repeats after the last one
     */
    public static String hit(int hits) {
        return HIT.get(Math.floorMod(hits, HIT.size()));
    }

    /**
     * Returns the caption for a swing that missed the bug.
     *
     * @param swings how many swings were made before this one, zero or more
     * @return a caption; the list repeats after the last one
     */
    public static String miss(int swings) {
        return MISS.get(Math.floorMod(swings, MISS.size()));
    }

    /**
     * Returns the word that pops up when the bug is hit.
     *
     * @param hits   how many bugs were squashed before this one
     * @param hammer {@code true} for the hammer, {@code false} for the stomp
     * @return a short shout such as {@code THWACK!}
     */
    public static String pop(int hits, boolean hammer) {
        List<String> words = hammer ? HAMMER_POPS : STOMP_POPS;
        return words.get(Math.floorMod(hits, words.size()));
    }

    /**
     * Returns a status line to show while the application connects to the database.
     *
     * @param step how many lines were shown before this one, zero or more
     * @return a status line; the list repeats after the last one
     */
    public static String loading(int step) {
        return LOADING.get(Math.floorMod(step, LOADING.size()));
    }

    /** {@return the text of an empty bug board} */
    public static String emptyBoard() {
        return "No bugs match these filters. Suspiciously clean.";
    }

    /** {@return the text of an empty notification list} */
    public static String emptyNotifications() {
        return "Nothing yet. The bugs are quiet... too quiet. Notifications appear when your bugs change.";
    }

    /** {@return the text of an empty project list} */
    public static String emptyProjects() {
        return "No projects yet. Dig the first hole: create one.";
    }

    /** {@return the text of an empty comment thread} */
    public static String emptyComments() {
        return "No comments yet. The bug is listening.";
    }

    /** {@return the text shown when a bug has no resolution yet} */
    public static String emptyResolutions() {
        return "No resolution yet. The bug is still at large.";
    }

    /** {@return the text shown when the user has no action on a bug} */
    public static String noActions() {
        return "Nothing for you to do on this bug right now. Enjoy the quiet.";
    }

    /** {@return the text of an empty synchronization log} */
    public static String emptySyncLog() {
        return "Nothing has happened yet. Press SYNC NOW to wake the wires.";
    }
}
