package com.github.biczomate.radracerdriver.bridge;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class GameStateTest {

    private static final JsonMapper JSON_MAPPER = JsonMapper.builder().build();

    @Test
    void parsesBridgeLine() {
        String line = "{\"frame\":1234,\"pos\":-12,\"speed\":120,\"score\":294,\"lanes\":[{\"dist\":0},{\"dist\":40}]}";

        GameState state = JSON_MAPPER.readValue(line, GameState.class);

        assertEquals(new GameState(1234, -12, 120, 294, List.of(new Lane(0), new Lane(40))), state);
    }

    @Test
    void parsesZeroScore() {
        GameState state = JSON_MAPPER.readValue("{\"frame\":1,\"pos\":0,\"speed\":0,\"score\":0,\"lanes\":[]}", GameState.class);

        assertEquals(0, state.score());
    }

    @Test
    void parsesNullScore() {
        GameState state = JSON_MAPPER.readValue("{\"frame\":1,\"pos\":0,\"speed\":0,\"score\":null,\"lanes\":[]}", GameState.class);

        assertNull(state.score());
    }

    @Test
    void parsesMissingScore() {
        GameState state = JSON_MAPPER.readValue("{\"frame\":1,\"pos\":0,\"speed\":0,\"lanes\":[]}", GameState.class);

        assertNull(state.score());
    }
}
