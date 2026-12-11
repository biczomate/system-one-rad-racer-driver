package com.github.biczomate.radracerdriver.systemone.response;

import com.github.biczomate.radracerdriver.systemone.request.ChoiceQuestion;

import java.util.Map;

/**
 * Answer to a {@link ChoiceQuestion}.
 *
 * @param choice        the most probable option
 * @param probabilities option name to its probability
 * @param confidence    confidence of the choice, between 0 and 1
 */
public record ChoiceAnswer(String choice, Map<String, Double> probabilities, double confidence) implements Answer {
}
