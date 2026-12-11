package com.github.biczomate.radracerdriver.bridge;

/**
 * An obstacle lane of a {@link GameState}.
 *
 * @param dist distance of the obstacle, 0 when the lane is clear
 */
public record Lane(int dist) {
}
