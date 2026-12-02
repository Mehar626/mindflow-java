package com.mindflow.model;

import com.fasterxml.jackson.annotation.JsonValue;

public enum ItemType {
    DEADLINE("deadline"),
    EVENT("event"),
    FOLLOW_UP("follow_up"),
    HABIT("habit"),
    GOAL("goal"),
    NOTE("note");

    private final String value;

    ItemType(String value) {
        this.value = value;
    }

    @JsonValue
    public String getValue() {
        return value;
    }
}
