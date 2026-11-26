package com.bugtrack.controller.support;

import java.io.IOException;
import java.io.InputStream;
import javafx.scene.text.Font;

/** Registers the bundled fonts with JavaFX. A missing file only means a fallback font is used. */
public final class Fonts {

    private static final String[] FILES = {
            "Outfit-Regular.ttf", "Outfit-Bold.ttf", "DMMono-Regular.ttf", "DMMono-Medium.ttf",
            "InstrumentSerif-Italic.ttf"
    };

    private Fonts() {
    }

    /** Loads every bundled font. */
    public static void load() {
        for (String file : FILES) {
            try (InputStream in = Fonts.class.getResourceAsStream("/com/bugtrack/view/fonts/" + file)) {
                if (in != null) {
                    Font.loadFont(in, 12);
                }
            } catch (IOException e) {
                // The theme falls back to the system font.
            }
        }
    }
}