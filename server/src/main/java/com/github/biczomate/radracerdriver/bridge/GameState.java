package com.github.biczomate.radracerdriver.bridge;

import java.util.List;

/**
 * Game state sent by the FCEUX Lua bridge as one JSON object per line.
 *
 * @param frame emulator frame count
 * @param pos   signed position on the road, 0 is the center
 * @param speed current speed
 * @param score game score, null when not readable
 * @param lanes the obstacle lanes, in RAM order
 */
public record GameState(long frame, int pos, int speed, Integer score, List<Lane> lanes) {
}
