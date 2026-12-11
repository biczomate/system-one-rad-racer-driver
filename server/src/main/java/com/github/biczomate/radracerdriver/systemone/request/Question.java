package com.github.biczomate.radracerdriver.systemone.request;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;

/**
 * A question in a {@link SystemOneRequest}. The concrete type is written to the {@code type} JSON property.
 */
@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "type")
@JsonSubTypes({
        @JsonSubTypes.Type(value = ChoiceQuestion.class, name = "choice"),
        @JsonSubTypes.Type(value = ScoreQuestion.class, name = "score"),
        @JsonSubTypes.Type(value = NoulQuestion.class, name = "noul")
})
public sealed interface Question permits ChoiceQuestion, ScoreQuestion, NoulQuestion {
    String instructions();
}
