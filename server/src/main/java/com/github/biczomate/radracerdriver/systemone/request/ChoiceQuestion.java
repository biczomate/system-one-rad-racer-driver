package com.github.biczomate.radracerdriver.systemone.request;

import lombok.Builder;
import lombok.Singular;

import java.util.Map;

/**
 * Picks exactly one of the given options.
 *
 * @param criteria option name to its description
 */
@Builder
public record ChoiceQuestion(String instructions,
                             @Singular("criterion") Map<String, String> criteria) implements Question {
}
