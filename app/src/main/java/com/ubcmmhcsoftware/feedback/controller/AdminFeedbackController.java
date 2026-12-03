package com.ubcmmhcsoftware.feedback.controller;

import com.ubcmmhcsoftware.feedback.dto.FeedbackPageResponse;
import com.ubcmmhcsoftware.feedback.dto.FeedbackResponse;
import com.ubcmmhcsoftware.feedback.dto.UpdateFeedbackStatusRequest;
import com.ubcmmhcsoftware.feedback.entity.Feedback;
import com.ubcmmhcsoftware.feedback.enums.FeedbackStatus;
import com.ubcmmhcsoftware.feedback.enums.FeedbackType;
import com.ubcmmhcsoftware.feedback.service.FeedbackService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.Locale;
import java.util.UUID;

/**
 * Admin triage of anonymous feedback. Requires ROLE_ADMIN (SecurityConfig, /api/admin/**).
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/admin/feedback")
@Slf4j
public class AdminFeedbackController {

    private final FeedbackService feedbackService;

    @GetMapping
    public ResponseEntity<FeedbackPageResponse> listFeedback(
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        var result = feedbackService.list(parseType(type), parseStatus(status), page, size);
        return ResponseEntity.ok(FeedbackPageResponse.from(result));
    }

    @PatchMapping("/{id}")
    public ResponseEntity<FeedbackResponse> updateStatus(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateFeedbackStatusRequest request,
            @AuthenticationPrincipal UserDetails adminDetails) {
        Feedback updated = feedbackService.updateStatus(id, request.getStatus());
        log.info("Admin {} marked feedback {} as {}",
                adminDetails != null ? adminDetails.getUsername() : "unknown", id, request.getStatus());
        return ResponseEntity.ok(FeedbackResponse.from(updated));
    }

    private static FeedbackType parseType(String type) {
        if (type == null || type.isBlank()) {
            return null;
        }
        try {
            return FeedbackType.fromJson(type);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Invalid type. Must be website, event or general");
        }
    }

    private static FeedbackStatus parseStatus(String status) {
        if (status == null || status.isBlank()) {
            return null;
        }
        try {
            return FeedbackStatus.valueOf(status.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Invalid status. Must be NEW, REVIEWED, or ARCHIVED");
        }
    }
}
