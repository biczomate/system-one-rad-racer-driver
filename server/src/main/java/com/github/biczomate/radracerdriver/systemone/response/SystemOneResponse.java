package com.github.biczomate.radracerdriver.systemone.response;

import com.github.biczomate.radracerdriver.systemone.request.SystemOneRequest;

import java.util.Map;

/**
 * Response body of System One's {@code POST /v1/systemone} endpoint.
 *
 * @param model   name of the model that answered
 * @param answers answers keyed by the question names of the {@link SystemOneRequest}
 * @param usage   token usage of the request
 */
public record SystemOneResponse(String model, Map<String, Answer> answers, Usage usage) {
    public ChoiceAnswer choiceAnswer(String questionId) {
        return (ChoiceAnswer) answers.get(questionId);
    }

    public NoulAnswer noulAnswer(String questionId) {
        return (NoulAnswer) answers.get(questionId);
    }

    public ScoreAnswer scoreAnswer(String questionId) {
        return (ScoreAnswer) answers.get(questionId);
    }
}
