package com.ubcmmhcsoftware.feedback.dto;

import com.ubcmmhcsoftware.feedback.enums.FeedbackType;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Public, anonymous feedback submission. Text fields are trimmed on the way in so whitespace
 * can't pad a message past the minimum length.
 */
@Data
@NoArgsConstructor
public class SubmitFeedbackRequest {

    public static final int MESSAGE_MIN = 10;
    public static final int MESSAGE_MAX = 2000;
    public static final int EVENT_NAME_MAX = 200;

    @NotNull(message = "Choose what your feedback is about (website, event or general)")
    private FeedbackType type;

    @Size(max = EVENT_NAME_MAX, message = "Event name must be at most 200 characters")
    private String eventName;

    @Min(value = 1, message = "Rating must be between 1 and 5")
    @Max(value = 5, message = "Rating must be between 1 and 5")
    private Integer rating;

    @NotBlank(message = "Message is required")
    @Size(min = MESSAGE_MIN, max = MESSAGE_MAX, message = "Message must be between 10 and 2000 characters")
    private String message;

    /** Honeypot. Hidden from people; bots that fill every field set it. Never stored. */
    private String website;

    public void setEventName(String eventName) {
        this.eventName = blankToNull(eventName);
    }

    public void setMessage(String message) {
        this.message = message == null ? null : message.trim();
    }

    public boolean isHoneypotFilled() {
        return website != null && !website.isBlank();
    }

    private static String blankToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
