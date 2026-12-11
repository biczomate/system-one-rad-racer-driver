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
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class DriverTest {

    private static final GameState STATE = new GameState(10, -60, 170, 294,
            List.of(new Lane(50), new Lane(0), new Lane(115)));

    @Test
    void buildsRequestFromRoadView() {
        SystemOneRequest request = Driver.buildRequest("test-model", STATE);

        assertEquals("test-model", request.model());
        assertEquals(Map.of(
                "yourLane", "left lane",
                "aheadOfYou", "a car far ahead",
                "laneToYourLeft", "no lane, edge of the road",
                "laneToYourRight", "empty",
                "roadEdge", "far",
                "yourSpeed", 170,
                "yourPositionCoordinate", -60
        ), request.state());
    }

    @Test
    void asksSteerAndGasChoices() {
        SystemOneRequest request = Driver.buildRequest("test-model", STATE);

        assertEquals(List.of("steer", "gas"), List.copyOf(request.questions().keySet()));
        var steer = assertInstanceOf(ChoiceQuestion.class, request.questions().get("steer"));
        assertEquals(List.of("left", "stay", "right"), List.copyOf(steer.criteria().keySet()));
        var gas = assertInstanceOf(ChoiceQuestion.class, request.questions().get("gas"));
        assertEquals(List.of("gas", "coast", "brake"), List.copyOf(gas.criteria().keySet()));
    }

    @Test
    void doesNotSendScoreToModel() {
        SystemOneRequest request = Driver.buildRequest("test-model", STATE);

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
        assertEquals(Driver.buildRequest("test-model", STATE), sent.get());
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
