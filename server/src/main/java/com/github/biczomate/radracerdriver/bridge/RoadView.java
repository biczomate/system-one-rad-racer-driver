package com.github.biczomate.radracerdriver.bridge;

/**
 * Describes a {@link GameState} from the driver's point of view in plain words, so the model
 * doesn't have to compare raw RAM values against thresholds.
 * Assumes {@link GameState#lanes()} is ordered left, middle, right.
 */
public record RoadView(GameState state) {
    private static final int ROAD_EDGE = 138;
    private static final int MIDDLE_LANE_EDGE = 45;
    private static final int SAFE_POSITION_LIMIT = 100;

    private static final int FAR_MAX_DIST = 90;
    private static final int CLOSE_MAX_DIST = 111;
    private static final int BESIDE_MAX_DIST = 123;

    /**
     * @return index of the lane the car is in, or the nearest one when it is off the road
     */
    public int laneIndex() {
        int pos = state.pos();
        if (pos < -MIDDLE_LANE_EDGE) {
            return 0;
        }
        if (pos > MIDDLE_LANE_EDGE) {
            return 2;
        }
        return 1;
    }

    public String positionDescription() {
        int pos = state.pos();
        if (pos < -ROAD_EDGE) {
            return "off the road on the left side";
        }
        if (pos > ROAD_EDGE) {
            return "off the road on the right side";
        }
        return switch (laneIndex()) {
            case 0 -> "left lane";
            case 1 -> "middle lane";
            default -> "right lane";
        };
    }

    /**
     * Says in words whether the car left the safe part of the road, as the model can't reliably compare the raw position.
     */
    public String roadEdgeDescription() {
        int pos = state.pos();
        if (pos < -SAFE_POSITION_LIMIT) {
            return "close on your left";
        }
        if (pos > SAFE_POSITION_LIMIT) {
            return "close on your right";
        }
        return "far";
    }

    public String aheadDescription() {
        return laneDescription(laneIndex());
    }

    public String leftDescription() {
        int index = laneIndex() - 1;
        return index < 0 ? "no lane, edge of the road" : sideLaneDescription(state.lanes().get(index));
    }

    public String rightDescription() {
        int index = laneIndex() + 1;
        return index > 2 ? "no lane, edge of the road" : sideLaneDescription(state.lanes().get(index));
    }

    /**
     * Occupied neighbouring lanes read as "blocked", otherwise the model tends to steer into a close car.
     */
    static String sideLaneDescription(Lane lane) {
        int dist = lane.dist();
        if (dist == 0 || dist == 1) {
            return "empty";
        }
        if (dist <= FAR_MAX_DIST) {
            return "blocked by a car far ahead";
        }
        if (dist <= CLOSE_MAX_DIST) {
            return "blocked by a car close";
        }
        if (dist <= BESIDE_MAX_DIST) {
            return "blocked by a car next to you";
        }
        return "a car behind you";
    }

    static String laneDescription(Lane lane) {
        int dist = lane.dist();
        if (dist == 0 || dist == 1) {
            return "empty";
        }
        if (dist <= FAR_MAX_DIST) {
            return "a car far ahead";
        }
        if (dist <= CLOSE_MAX_DIST) {
            return "a car really close ahead";
        }
        if (dist <= BESIDE_MAX_DIST) {
            return "a car beside you";
        }
        return "a car behind you";
    }

    private String laneDescription(int index) {
        return laneDescription(state.lanes().get(index));
    }
}
