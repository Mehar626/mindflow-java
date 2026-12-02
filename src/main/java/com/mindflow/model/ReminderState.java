package com.mindflow.model;

import com.fasterxml.jackson.annotation.JsonValue;

public enum ReminderState {
    SCHEDULED("scheduled"),
    FIRED("fired"),
    ACKNOWLEDGED("acknowledged"),
    SNOOZED("snoozed"),
    CANCELLED("cancelled");

    private final String value;

    ReminderState(String value) {
        this.value = value;
    }

    @JsonValue
    public String getValue() {
        return value;
    }
}
