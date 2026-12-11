package com.github.biczomate.radracerdriver.systemone.response;

import com.github.biczomate.radracerdriver.systemone.request.ScoreQuestion;

import java.util.Map;

/**
 * Answer to a {@link ScoreQuestion}.
 *
 * @param score         expected level, between 0 and the highest level index
 * @param legend        level index to its criterion
 * @param probabilities level index to its probability
 * @param confidence    confidence of the score, between 0 and 1
 */
public record ScoreAnswer(double score, Map<Integer, String> legend, Map<Integer, Double> probabilities,
                          double confidence) implements Answer {
}
