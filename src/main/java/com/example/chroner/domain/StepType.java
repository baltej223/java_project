package com.example.chroner.domain;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

public enum StepType {
    HTTP("http"),
    DELAY("delay"),
    CONDITION("condition"),
    SQL("sql"),
    SHELL("shell");

    private final String jsonName;

    StepType(String jsonName) {
        this.jsonName = jsonName;
    }

    @JsonValue
    public String getJsonName() {
        return jsonName;
    }

    @JsonCreator
    public static StepType parse(String text) {
        if (text == null || text.isBlank()) {
            return HTTP;
        }
        for (StepType type : values()) {
            if (type.jsonName.equalsIgnoreCase(text.trim())) {
                return type;
            }
        }
        throw new DomainException("step_type must be http, delay, condition, sql or shell");
    }
}
