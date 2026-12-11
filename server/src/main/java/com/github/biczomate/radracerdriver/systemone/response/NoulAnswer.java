package com.github.biczomate.radracerdriver.systemone.response;

import com.github.biczomate.radracerdriver.systemone.request.NoulQuestion;

/**
 * Answer to a {@link NoulQuestion}.
 *
 * @param noul probability of yes, between 0 and 1
 */
public record NoulAnswer(double noul) implements Answer {
}
