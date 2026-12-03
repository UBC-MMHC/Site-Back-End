package com.ubcmmhcsoftware.feedback.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

import java.util.Locale;

/**
 * What a piece of feedback is about. Serialized as lowercase ("website" / "event" / "general")
 * in JSON.
 */
public enum FeedbackType {
    WEBSITE,
    EVENT,
    GENERAL;

    @JsonValue
    public String toJson() {
        return name().toLowerCase(Locale.ROOT);
    }

    @JsonCreator
    public static FeedbackType fromJson(String value) {
        if (value == null) {
            return null;
        }
        return FeedbackType.valueOf(value.trim().toUpperCase(Locale.ROOT));
    }
}
