package com.github.biczomate.radracerdriver.driver;

import com.github.biczomate.radracerdriver.bridge.BridgeResponse;
import com.github.biczomate.radracerdriver.bridge.GameState;
import com.github.biczomate.radracerdriver.bridge.Lane;
import com.github.biczomate.radracerdriver.systemone.SystemOneClient;
import com.github.biczomate.radracerdriver.systemone.request.ChoiceQuestion;
import com.github.biczomate.radracerdriver.systemone.request.SystemOneRequest;
import com.github.biczomate.radracerdriver.systemone.response.Answer;
import com.github.biczomate.radracerdriver.systemone.response.ChoiceAnswer;
import com.github.biczomate.radracerdriver.systemone.response.SystemOneResponse;
import com.github.biczomate.radracerdriver.systemone.response.Usage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class DriverTest {

    private static final GameState STATE = new GameState(10, -70, 170, 294,
            List.of(new Lane(50), new Lane(0), new Lane(115)));

    @Test
    void buildsRequestFromRoadView() {
        SystemOneRequest request = Driver.buildRequest("test-model", STATE, "none");

        assertEquals("test-model", request.model());
        assertEquals(Map.of(
                "yourLane", "left lane",
                "aheadOfYou", "a car far ahead",
                "laneToYourLeft", "no lane, edge of the road",
                "laneToYourRight", "empty",
                "roadEdge", "far",
                "yourSpeed", 170,
                "yourPositionCoordinate", -70,
                "drift", "none"
        ), request.state());
    }

    @Test
    void asksSteerAndGasChoices() {
        SystemOneRequest request = Driver.buildRequest("test-model", STATE, "none");

        assertEquals(List.of("steer", "gas"), List.copyOf(request.questions().keySet()));
        var steer = assertInstanceOf(ChoiceQuestion.class, request.questions().get("steer"));
        assertEquals(List.of("left", "stay", "right"), List.copyOf(steer.criteria().keySet()));
        var gas = assertInstanceOf(ChoiceQuestion.class, request.questions().get("gas"));
        assertEquals(List.of("gas", "coast", "brake"), List.copyOf(gas.criteria().keySet()));
    }

    @Test
    void doesNotSendScoreToModel() {
        SystemOneRequest request = Driver.buildRequest("test-model", STATE, "none");

        assertFalse(request.state().containsValue(294), request.state().toString());
    }

    @ParameterizedTest
    @CsvSource({
            "left,  gas,   true,  false, true,  false",
            "right, gas,   false, true,  true,  false",
            "stay,  gas,   false, false, true,  false",
            "left,  brake, true,  false, false, true",
            "stay,  coast, false, false, false, false",
            "right, brake, false, true,  false, true",
    })
    void mapsAnswersToButtons(String steer, String gas, boolean left, boolean right, boolean a, boolean b) {
        BridgeResponse response = Driver.toBridgeResponse(response(steer, gas));

        assertEquals(new BridgeResponse(left, right, a, b), response);
    }

    @Test
    void ignoresUnexpectedChoices() {
        BridgeResponse response = Driver.toBridgeResponse(response("backwards", "nitro"));

        assertEquals(new BridgeResponse(false, false, false, false), response);
    }

    @Test
    void driveAsksClientWithConfiguredModel() throws IOException {
        var sent = new AtomicReference<SystemOneRequest>();
        var driver = new Driver(new FakeClient(sent, response("right", "brake")), "test-model");

        BridgeResponse result = driver.drive(STATE);

        assertEquals("test-model", sent.get().model());
        assertEquals(Driver.buildRequest("test-model", STATE, "none"), sent.get());
        assertEquals(new BridgeResponse(false, true, false, true), result);
    }

    @Test
    void drivePropagatesClientFailure() {
        var driver = new Driver(new SystemOneClient() {
            @Override
            public SystemOneResponse ask(SystemOneRequest request) throws IOException {
                throw new IOException("down");
            }

            @Override
            public void close() {
            }
        }, "test-model");

        var e = assertThrows(IOException.class, () -> driver.drive(STATE));
        assertEquals("down", e.getMessage());
    }

    @Test
    void gasCriteriaUseDrift() {
        SystemOneRequest request = Driver.buildRequest("test-model", STATE, "none");

        var gas = assertInstanceOf(ChoiceQuestion.class, request.questions().get("gas"));
        assertEquals("drift is none, and yourLane is on the road or yourSpeed is below 150", gas.criteria().get("gas"));
        assertTrue(gas.criteria().get("coast").endsWith("; or drift is not none and yourSpeed is 180 or below"),
                gas.criteria().get("coast"));
        assertTrue(gas.criteria().get("brake").contains("; or drift is not none and yourSpeed is above 180"),
                gas.criteria().get("brake"));
    }

    @Test
    void driveSendsDriftFromPreviousAnswer() throws IOException {
        var sent = new ArrayList<SystemOneRequest>();
        var driver = new Driver(client(request -> {
            sent.add(request);
            return response("left", "gas");
        }), "test-model");

        driver.drive(state(1, 0));
        driver.drive(state(2, 0));
        driver.drive(state(3, 5));

        assertEquals("none", sent.get(1).state().get("drift"));
        assertEquals("sliding right while you steer left", sent.get(2).state().get("drift"));
    }

    @Test
    void resetClearsDrift() throws IOException {
        var sent = new ArrayList<SystemOneRequest>();
        var driver = new Driver(client(request -> {
            sent.add(request);
            return response("left", "gas");
        }), "test-model");

        driver.drive(state(1, 0));
        driver.drive(state(2, 0));
        driver.reset();
        driver.drive(state(3, 5));

        assertEquals("none", sent.get(2).state().get("drift"));
    }

    @Test
    void failedAskIsNotRemembered() throws IOException {
        var sent = new ArrayList<SystemOneRequest>();
        var driver = new Driver(client(request -> {
            sent.add(request);
            if (sent.size() == 3) {
                throw new IOException("down");
            }
            return response("left", "gas");
        }), "test-model");

        driver.drive(state(1, 0));
        driver.drive(state(2, 0));
        // if the failed state (pos 10) were remembered, pos 5 would read as moving left: "none"
        assertThrows(IOException.class, () -> driver.drive(state(3, 10)));
        driver.drive(state(4, 5));

        assertEquals("sliding right while you steer left", sent.get(3).state().get("drift"));
    }

    private static SystemOneClient client(Asker asker) {
        return new SystemOneClient() {
            @Override
            public SystemOneResponse ask(SystemOneRequest request) throws IOException {
                return asker.ask(request);
            }

            @Override
            public void close() {
            }
        };
    }

    private interface Asker {
        SystemOneResponse ask(SystemOneRequest request) throws IOException;
    }

    private static GameState state(long frame, int pos) {
        return new GameState(frame, pos, 100, 0, List.of(new Lane(0), new Lane(0), new Lane(0)));
    }

    private static SystemOneResponse response(String steer, String gas) {
        Map<String, Answer> answers = Map.of(
                "steer", new ChoiceAnswer(steer, Map.of(steer, 1.0), 1.0),
                "gas", new ChoiceAnswer(gas, Map.of(gas, 1.0), 1.0));
        return new SystemOneResponse("test-model", answers, new Usage(1, 1));
    }

    private record FakeClient(AtomicReference<SystemOneRequest> sent,
                              SystemOneResponse response) implements SystemOneClient {
        @Override
        public SystemOneResponse ask(SystemOneRequest request) {
            sent.set(request);
            return response;
        }

        @Override
        public void close() {
        }
    }
}
