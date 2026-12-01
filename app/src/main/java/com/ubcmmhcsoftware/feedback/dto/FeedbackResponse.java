package com.ubcmmhcsoftware.feedback.dto;

import com.ubcmmhcsoftware.feedback.entity.Feedback;
import com.ubcmmhcsoftware.feedback.enums.FeedbackStatus;
import com.ubcmmhcsoftware.feedback.enums.FeedbackType;

import java.time.Instant;
import java.util.UUID;

/** Admin view of one feedback entry. */
public record FeedbackResponse(
        UUID id,
        FeedbackType type,
        String eventName,
        Integer rating,
        String message,
        FeedbackStatus status,
        Instant createdAt) {

    public static FeedbackResponse from(Feedback feedback) {
        return new FeedbackResponse(
                feedback.getId(),
                feedback.getType(),
                feedback.getEventName(),
                feedback.getRating(),
                feedback.getMessage(),
                feedback.getStatus(),
                feedback.getCreatedAt());
    }
}
