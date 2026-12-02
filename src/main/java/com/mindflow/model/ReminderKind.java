package com.mindflow.model;

import com.fasterxml.jackson.annotation.JsonValue;

public enum ReminderKind {
    HEADS_UP("heads_up"),
    PRE("pre"),
    DUE("due"),
    OVERDUE("overdue"),
    RECURRING("recurring"),
    SLOT("slot");

    private final String value;

    ReminderKind(String value) {
        this.value = value;
    }

    @JsonValue
    public String getValue() {
        return value;
    }
}
