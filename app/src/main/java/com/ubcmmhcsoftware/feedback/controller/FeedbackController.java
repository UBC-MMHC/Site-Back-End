package com.ubcmmhcsoftware.feedback.controller;

import com.ubcmmhcsoftware.feedback.dto.SubmitFeedbackRequest;
import com.ubcmmhcsoftware.feedback.ratelimit.FeedbackRateLimiter;
import com.ubcmmhcsoftware.feedback.service.FeedbackService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Comparator;
import java.util.Map;

/**
 * Public, anonymous feedback. No sign-in. The handler never reads the security principal,
 * cookies, IP address or user agent into anything that is stored; the client address is only
 * used (hashed, in memory) for rate limiting.
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/feedback")
public class FeedbackController {

    private static final Map<String, String> RECEIVED = Map.of("message", "Thanks for your feedback");

    private final FeedbackService feedbackService;
    private final FeedbackRateLimiter rateLimiter;
    private final Validator validator;

    @PostMapping
    public ResponseEntity<Map<String, String>> submit(@RequestBody SubmitFeedbackRequest request,
                                                      HttpServletRequest httpRequest) {
        if (!rateLimiter.tryAcquire(httpRequest.getRemoteAddr())) {
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                    .body(Map.of("error", "Too many submissions. Please wait a few minutes and try again."));
        }

        // Honeypot: answer exactly like a real submission so bots learn nothing, but store nothing.
        // Checked before validation so a filled honeypot always gets a 2xx.
        if (request.isHoneypotFilled()) {
            return ResponseEntity.status(HttpStatus.CREATED).body(RECEIVED);
        }

        String violation = validator.validate(request).stream()
                .min(Comparator.comparing(v -> v.getPropertyPath().toString()))
                .map(ConstraintViolation::getMessage)
                .orElse(null);
        if (violation != null) {
            return ResponseEntity.badRequest().body(Map.of("error", violation));
        }

        feedbackService.submit(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(RECEIVED);
    }
}
