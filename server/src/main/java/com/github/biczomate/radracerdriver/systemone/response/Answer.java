package com.github.biczomate.radracerdriver.systemone.response;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import com.github.biczomate.radracerdriver.systemone.request.Question;

/**
 * An answer in a {@link SystemOneResponse}. The concrete type is read from the {@code type} JSON property
 * and matches the type of the {@link Question} it answers.
 */
@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "type")
@JsonSubTypes({
        @JsonSubTypes.Type(value = ChoiceAnswer.class, name = "choice"),
        @JsonSubTypes.Type(value = ScoreAnswer.class, name = "score"),
        @JsonSubTypes.Type(value = NoulAnswer.class, name = "noul")
})
public sealed interface Answer permits ChoiceAnswer, ScoreAnswer, NoulAnswer {
}
