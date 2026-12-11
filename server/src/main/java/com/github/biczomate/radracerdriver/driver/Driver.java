package com.github.biczomate.radracerdriver.driver;

import com.github.biczomate.radracerdriver.bridge.BridgeResponse;
import com.github.biczomate.radracerdriver.bridge.GameState;
import com.github.biczomate.radracerdriver.bridge.RoadView;
import com.github.biczomate.radracerdriver.systemone.SystemOneClient;
import com.github.biczomate.radracerdriver.systemone.request.ChoiceQuestion;
import com.github.biczomate.radracerdriver.systemone.request.SystemOneRequest;
import com.github.biczomate.radracerdriver.systemone.response.SystemOneResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.io.IOException;

/**
 * Decides how to drive: asks System One about the current {@link GameState} and turns its answers into button presses.
 */
@Slf4j
@RequiredArgsConstructor
public class Driver {
    private final SystemOneClient systemOneClient;
    private final String model;
    private final DriftTracker driftTracker = new DriftTracker();

    public BridgeResponse drive(GameState gameState) throws IOException {
        SystemOneRequest systemOneRequest = buildRequest(model, gameState, driftTracker.describe(gameState));
        log.info("Request: {}", systemOneRequest);
        SystemOneResponse systemOneResponse = systemOneClient.ask(systemOneRequest);
        log.info("AI response: {}", systemOneResponse);
        driftTracker.remember(gameState, systemOneResponse.choiceAnswer("steer").choice());
        return toBridgeResponse(systemOneResponse);
    }

    /**
     * Forgets the previous state and answer, e.g. when a new bridge connection starts.
     */
    public void reset() {
        driftTracker.reset();
    }

    static SystemOneRequest buildRequest(String model, GameState gameState, String drift) {
        var view = new RoadView(gameState);
        return SystemOneRequest.builder()
                .model(model)
                .state("yourLane", view.positionDescription())
                .state("aheadOfYou", view.aheadDescription())
                .state("laneToYourLeft", view.leftDescription())
                .state("laneToYourRight", view.rightDescription())
                .state("roadEdge", view.roadEdgeDescription())
                .state("yourSpeed", gameState.speed())
                .state("yourPositionCoordinate", gameState.pos())
                .state("drift", drift)
                .question("steer", ChoiceQuestion.builder()
                        .instructions("Choose which way to steer. When a car is ahead of you in the middle lane and both side lanes are empty, "
                                + "always pick left, wherever you are in the lane, and keep going left until you are in the left lane. "
                                + "Only when aheadOfYou is empty or a car behind you, prefer driving in the middle lane and try to make yourPositionCoordinate close to 0. "
                                + "When roadEdge is close, steer away from it, even when the middle lane is blocked. "
                                + "If you are off the road, steer back onto it.")
                        .criterion("left", "yourLane is off the road on the right side; or roadEdge is close on your right; "
                                + "or yourLane is the middle lane, aheadOfYou is a car far ahead, a car really close ahead or a car beside you, and laneToYourLeft is empty; "
                                + "or yourLane is the middle lane, aheadOfYou is empty or a car behind you, and yourPositionCoordinate is above 0; "
                                + "or yourLane is the right lane and laneToYourLeft is not blocked; "
                                + "or yourLane is the right lane, aheadOfYou is a car far ahead, a car really close ahead or a car beside you, and laneToYourLeft is blocked by a car far ahead. "
                                + "This will decrease yourPositionCoordinate!")
                        .criterion("stay", "yourLane is the left lane, roadEdge is far, aheadOfYou is empty, and laneToYourRight is blocked; "
                                + "or yourLane is the right lane, roadEdge is far, aheadOfYou is empty, and laneToYourLeft is blocked; "
                                + "or yourLane is the middle lane, aheadOfYou is empty or a car behind you, and yourPositionCoordinate is close to 0")
                        .criterion("right", "yourLane is off the road on the left side; or roadEdge is close on your left; "
                                + "or yourLane is the middle lane, aheadOfYou is a car far ahead, a car really close ahead or a car beside you, laneToYourRight is empty, and laneToYourLeft is not empty; "
                                + "or yourLane is the middle lane, aheadOfYou is empty or a car behind you, and yourPositionCoordinate is below 0; "
                                + "or yourLane is the left lane and laneToYourRight is not blocked; "
                                + "or yourLane is the left lane, aheadOfYou is a car far ahead, a car really close ahead or a car beside you, and laneToYourRight is blocked by a car far ahead. "
                                + "This will increase yourPositionCoordinate!")
                        .build())
                .question("gas", ChoiceQuestion.builder()
                        .instructions("Choose a pedal. Drive as fast as possible on the road. Off the road, keep yourSpeed around 150.")
                        .criterion("gas", "drift is none, and yourLane is on the road or yourSpeed is below 150")
                        .criterion("coast", "yourLane is off the road and yourSpeed is a little above 150; or yourPositionCoordinate is close 110 or -110 so you are close to the edge of the road; or drift is not none and yourSpeed is 180 or below")
                        .criterion("brake", "yourLane is off the road and yourSpeed is well above 150; or drift is not none and yourSpeed is above 180; ")
                        //+ "or aheadOfYou is a car really close ahead and neither side lane is empty")
                        .build())
                .build();
    }

    static BridgeResponse toBridgeResponse(SystemOneResponse systemOneResponse) {
        var responseBuilder = BridgeResponse.builder();
        String steer = systemOneResponse.choiceAnswer("steer").choice();
        switch (steer) {
            case "left" -> responseBuilder.leftButton(true);
            case "right" -> responseBuilder.rightButton(true);
            case "stay" -> {
            }
            default -> log.warn("Unexpected steer answer: {}", steer);
        }

        String gas = systemOneResponse.choiceAnswer("gas").choice();
        switch (gas) {
            case "gas" -> responseBuilder.aButton(true);
            case "brake" -> responseBuilder.bButton(true);
            case "coast" -> {
            }
            default -> log.warn("Unexpected gas answer: {}", gas);
        }
        return responseBuilder.build();
    }
}
