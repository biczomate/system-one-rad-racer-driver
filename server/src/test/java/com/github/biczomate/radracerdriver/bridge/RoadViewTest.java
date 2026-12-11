package com.github.biczomate.radracerdriver.bridge;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RoadViewTest {

    @ParameterizedTest
    @CsvSource({
            "-139, off the road on the left side",
            "-138, left lane",
            "-61, left lane",
            "-60, middle lane",
            "-46, middle lane",
            "0, middle lane",
            "46, middle lane",
            "60, middle lane",
            "61, right lane",
            "138, right lane",
            "139, off the road on the right side",
    })
    void describesPosition(int pos, String expected) {
        assertEquals(expected, view(pos, 0, 0, 0).positionDescription());
    }

    @ParameterizedTest
    @CsvSource({
            "-139, close on your left",
            "-101, close on your left",
            "-100, far",
            "0, far",
            "100, far",
            "101, close on your right",
            "139, close on your right",
    })
    void describesRoadEdge(int pos, String expected) {
        assertEquals(expected, view(pos, 0, 0, 0).roadEdgeDescription());
    }

    @ParameterizedTest
    @CsvSource({
            "0, empty",
            "1, empty",
            "2, a car far ahead",
            "90, a car far ahead",
            "91, a car really close ahead",
            "111, a car really close ahead",
            "112, a car beside you",
            "123, a car beside you",
            "124, a car behind you",
            "255, a car behind you",
    })
    void describesLane(int dist, String expected) {
        assertEquals(expected, RoadView.laneDescription(new Lane(dist)));
    }

    @ParameterizedTest
    @CsvSource({
            "0, empty",
            "1, empty",
            "2, blocked by a car far ahead",
            "90, blocked by a car far ahead",
            "91, blocked by a car close",
            "111, blocked by a car close",
            "112, blocked by a car next to you",
            "123, blocked by a car next to you",
            "124, a car behind you",
            "255, a car behind you",
    })
    void describesSideLane(int dist, String expected) {
        assertEquals(expected, RoadView.sideLaneDescription(new Lane(dist)));
    }

    @ParameterizedTest
    @CsvSource({
            "-200, 0",
            "-61, 0",
            "-60, 1",
            "-46, 1",
            "46, 1",
            "60, 1",
            "61, 2",
            "200, 2",
    })
    void picksNearestLane(int pos, int expected) {
        assertEquals(expected, view(pos, 0, 0, 0).laneIndex());
    }

    @ParameterizedTest
    @CsvSource({
            "-100, 'no lane, edge of the road', a car far ahead, blocked by a car close",
            "0, blocked by a car far ahead, a car really close ahead, a car behind you",
            "100, blocked by a car close, a car behind you, 'no lane, edge of the road'",
            "-200, 'no lane, edge of the road', a car far ahead, blocked by a car close",
    })
    void describesLanesRelativeToCar(int pos, String left, String ahead, String right) {
        RoadView view = view(pos, 50, 105, 200);

        assertEquals(left, view.leftDescription());
        assertEquals(ahead, view.aheadDescription());
        assertEquals(right, view.rightDescription());
    }

    private static RoadView view(int pos, int left, int middle, int right) {
        return new RoadView(new GameState(0, pos, 0, null, List.of(new Lane(left), new Lane(middle), new Lane(right))));
    }
}
