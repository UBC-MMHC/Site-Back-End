package com.ubcmmhcsoftware.feedback.dto;

import com.ubcmmhcsoftware.feedback.entity.Feedback;
import org.springframework.data.domain.Page;

import java.util.List;

/** One page of feedback, newest first. {@code page} is zero-based. */
public record FeedbackPageResponse(
        List<FeedbackResponse> items,
        int page,
        int size,
        long totalElements,
        int totalPages) {

    public static FeedbackPageResponse from(Page<Feedback> page) {
        return new FeedbackPageResponse(
                page.getContent().stream().map(FeedbackResponse::from).toList(),
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages());
    }
}
