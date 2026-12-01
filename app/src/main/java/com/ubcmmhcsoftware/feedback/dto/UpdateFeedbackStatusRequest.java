package com.ubcmmhcsoftware.feedback.dto;

import com.ubcmmhcsoftware.feedback.enums.FeedbackStatus;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class UpdateFeedbackStatusRequest {

    @NotNull(message = "status is required (NEW, REVIEWED, or ARCHIVED)")
    private FeedbackStatus status;
}
