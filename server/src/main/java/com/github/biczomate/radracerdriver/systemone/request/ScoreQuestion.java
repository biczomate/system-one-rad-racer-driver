package com.github.biczomate.radracerdriver.systemone.request;

import lombok.Builder;
import lombok.Singular;

import java.util.List;

/**
 * Rates the state on an ordinal scale.
 *
 * @param criteria descriptions of the scale levels, from lowest to highest
 */
@Builder
public record ScoreQuestion(String instructions, @Singular("criterion") List<String> criteria) implements Question {
}
