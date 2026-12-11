package com.github.biczomate.radracerdriver.systemone.request;

import lombok.Builder;
import lombok.Singular;

import java.util.Map;

/**
 * Request body of System One's {@code POST /v1/systemone} endpoint.
 *
 * @param model     name of the model to use
 * @param state     arbitrary key-value context the questions are evaluated against
 * @param questions questions to answer about the state, keyed by the name used in the response
 */
@Builder
public record SystemOneRequest(
        String model,
        @Singular("state") Map<String, Object> state,
        @Singular Map<String, Question> questions) {
}
