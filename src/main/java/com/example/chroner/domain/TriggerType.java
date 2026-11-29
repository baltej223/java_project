package com.example.chroner.domain;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

public enum TriggerType {
    CRON("cron"),
    WEBHOOK("webhook"),
    MANUAL("manual"),
    AFTER_TASK("after_task");

    private final String jsonName;

    TriggerType(String jsonName) {
        this.jsonName = jsonName;
    }

    @JsonValue
    public String getJsonName() {
        return jsonName;
    }

    @JsonCreator
    public static TriggerType parse(String text) {
        if (text == null || text.isBlank()) {
            return CRON;
        }
        for (TriggerType type : values()) {
            if (type.jsonName.equalsIgnoreCase(text.trim())) {
                return type;
            }
        }
        throw new DomainException("trigger_type must be cron, webhook, manual or after_task");
    }
}
