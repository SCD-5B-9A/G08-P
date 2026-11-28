package com.bugtrack.controller.fun;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class CaptionsTest {

    @Test
    void hitCaptionsRepeatAfterTheLastOne() {
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < 8; i++) {
            seen.add(Captions.hit(i));
        }
        assertEquals(8, seen.size());
        assertEquals(Captions.hit(0), Captions.hit(8));
    }

    @Test
    void missCaptionsDifferFromHitCaptions() {
        assertNotEquals(Captions.hit(0), Captions.miss(0));
        assertEquals(Captions.miss(1), Captions.miss(6));
    }

    @Test
    void shoutsMatchTheTool() {
        assertEquals("THWACK!", Captions.pop(0, true));
        assertEquals("STOMP!", Captions.pop(0, false));
    }

    @Test
    void loadingLinesRepeat() {
        assertEquals(Captions.loading(0), Captions.loading(6));
        assertTrue(Captions.loading(3).endsWith("..."));
    }

    @Test
    void negativeCountersDoNotFail() {
        assertFalse(Captions.hit(-1).isBlank());
        assertFalse(Captions.miss(-1).isBlank());
        assertFalse(Captions.loading(-1).isBlank());
    }

    @Test
    void emptyStatesAreNeverBlank() {
        for (String text : new String[] {Captions.emptyBoard(), Captions.emptyNotifications(),
                Captions.emptyProjects(), Captions.emptyComments(), Captions.emptyResolutions(),
                Captions.noActions(), Captions.emptySyncLog(), Captions.BUG_CLOSED, Captions.READY}) {
            assertFalse(text.isBlank());
        }
    }
}
