package com.github.biczomate.radracerdriver.driver;

import com.github.biczomate.radracerdriver.bridge.GameState;
import com.github.biczomate.radracerdriver.bridge.Lane;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DriftTrackerTest {

    @ParameterizedTest
    @CsvSource({
            "left,      0,  2, sliding right while you steer left",
            "left,      0,  1, none",
            "left,      0, -5, none",
            "right,     0, -2, sliding left while you steer right",
            "right,     0, -1, none",
            "right,     0,  5, none",
            "stay,      0,  5, none",
            "stay,      0, -5, none",
            "backwards, 0,  5, none",
    })
    void describesDriftAgainstSteerHeldForTwoAnswers(String steer, int fromPos, int toPos, String expected) {
        var tracker = new DriftTracker();
        tracker.remember(state(1, fromPos), steer);
        tracker.remember(state(2, fromPos), steer);

        assertEquals(expected, tracker.describe(state(3, toPos)));
    }

    @Test
    void oneAnswerIsNotEnough() {
        var tracker = new DriftTracker();
        tracker.remember(state(1, 0), "left");

        assertEquals("none", tracker.describe(state(2, 10)));
    }

    @ParameterizedTest
    @CsvSource({
            "right, left,  10",
            "left,  right, -10",
            "stay,  left,  10",
    })
    void steerFlipIsNotDrift(String previous, String last, int toPos) {
        var tracker = new DriftTracker();
        tracker.remember(state(1, 0), previous);
        tracker.remember(state(2, 0), last);

        assertEquals("none", tracker.describe(state(3, toPos)));
    }

    @Test
    void noMemoryIsNone() {
        assertEquals("none", new DriftTracker().describe(state(1, 50)));
    }

    @Test
    void frameNotAdvancingForgetsMemory() {
        var tracker = new DriftTracker();
        tracker.remember(state(4, 0), "left");
        tracker.remember(state(5, 0), "left");
        assertEquals("none", tracker.describe(state(5, 10)));
        tracker.remember(state(6, 0), "left");
        assertEquals("none", tracker.describe(state(7, 20)), "answers before the frame reset should be forgotten");

        tracker.remember(state(4, 0), "left");
        tracker.remember(state(5, 0), "left");
        assertEquals("none", tracker.describe(state(3, 10)));
    }

    @Test
    void resetForgetsMemory() {
        var tracker = new DriftTracker();
        tracker.remember(state(1, 0), "left");
        tracker.remember(state(2, 0), "left");
        tracker.reset();
        tracker.remember(state(3, 0), "left");

        assertEquals("none", tracker.describe(state(4, 10)));
    }

    private static GameState state(long frame, int pos) {
        return new GameState(frame, pos, 100, 0, List.of(new Lane(0), new Lane(0), new Lane(0)));
    }
}
