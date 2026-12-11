package com.github.biczomate.radracerdriver.systemone.response;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.github.biczomate.radracerdriver.systemone.request.SystemOneRequest;

/**
 * Token usage of a {@link SystemOneRequest}.
 */
public record Usage(@JsonProperty("input_tokens") int inputTokens, @JsonProperty("output_tokens") int outputTokens) {
}
