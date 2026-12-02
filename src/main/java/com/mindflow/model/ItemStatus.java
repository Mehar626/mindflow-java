package com.mindflow.model;

import com.fasterxml.jackson.annotation.JsonValue;

public enum ItemStatus {
    OPEN("open"),
    DONE("done"),
    SNOOZED("snoozed"),
    DISMISSED("dismissed");

    private final String value;

    ItemStatus(String value) {
        this.value = value;
    }

    @JsonValue
    public String getValue() {
        return value;
    }
}
