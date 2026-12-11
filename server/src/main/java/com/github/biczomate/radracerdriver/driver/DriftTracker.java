package com.github.biczomate.radracerdriver.driver;

import com.github.biczomate.radracerdriver.bridge.GameState;

/**
 * Tells whether the car is drifting: moving against the steer answer the model gave for the previous state,
 * for example still sliding right after it chose left. Each request holds a single {@link GameState},
 * so the model can't see this by itself.
 * <p>
 * The last two answers must steer the same way. Right after a flip the car may still move the old way,
 * from its own momentum, or because without SYNC the bridge hasn't pressed the newest answer yet.
 * <p>
 * Not thread-safe: meant for one connection at a time.
 */
public class DriftTracker {
    /**
     * Position changes up to this size are jitter between two states, not drift.
     */
    static final int DRIFT_MIN_DELTA = 1;

    private record Memory(long frame, int pos, String steer, String previousSteer) {
        boolean steeredTwice(String direction) {
            return direction.equals(steer) && direction.equals(previousSteer);
        }
    }

    private Memory memory;

    public String describe(GameState state) {
        if (memory == null || state.frame() <= memory.frame()) {
            memory = null;
            return "none";
        }
        int delta = state.pos() - memory.pos();
        if (memory.steeredTwice("left") && delta > DRIFT_MIN_DELTA) {
            return "sliding right while you steer left";
        }
        if (memory.steeredTwice("right") && delta < -DRIFT_MIN_DELTA) {
            return "sliding left while you steer right";
        }
        return "none";
    }

    public void remember(GameState state, String steer) {
        String previousSteer = memory == null ? null : memory.steer();
        memory = new Memory(state.frame(), state.pos(), steer, previousSteer);
    }

    public void reset() {
        memory = null;
    }
}
