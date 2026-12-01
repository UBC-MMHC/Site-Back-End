package com.ubcmmhcsoftware.feedback.service;

import com.ubcmmhcsoftware.feedback.dto.SubmitFeedbackRequest;
import com.ubcmmhcsoftware.feedback.entity.Feedback;
import com.ubcmmhcsoftware.feedback.enums.FeedbackStatus;
import com.ubcmmhcsoftware.feedback.enums.FeedbackType;
import com.ubcmmhcsoftware.feedback.exception.FeedbackNotFoundException;
import com.ubcmmhcsoftware.feedback.repository.FeedbackRepository;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class FeedbackService {

    public static final int MAX_PAGE_SIZE = 100;

    private final FeedbackRepository feedbackRepository;

    /**
     * Stores the content only. Callers must not pass anything that identifies the sender, and the
     * timestamp is rounded down to the hour so it can't be lined up with access logs.
     */
    @Transactional
    public void submit(SubmitFeedbackRequest request) {
        Feedback feedback = Feedback.builder()
                .type(request.getType())
                .eventName(request.getType() == FeedbackType.EVENT ? request.getEventName() : null)
                .rating(request.getRating())
                .message(request.getMessage())
                .status(FeedbackStatus.NEW)
                .createdAt(Instant.now().truncatedTo(ChronoUnit.HOURS))
                .build();
        feedbackRepository.save(feedback);
        log.info("Stored anonymous {} feedback", request.getType());
    }

    @Transactional(readOnly = true)
    public Page<Feedback> list(FeedbackType type, FeedbackStatus status, int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        Specification<Feedback> filters = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (type != null) {
                predicates.add(cb.equal(root.get("type"), type));
            }
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
        Sort newestFirst = Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by(Sort.Direction.DESC, "id"));
        return feedbackRepository.findAll(filters, PageRequest.of(safePage, safeSize, newestFirst));
    }

    @Transactional
    public Feedback updateStatus(UUID id, FeedbackStatus status) {
        Feedback feedback = feedbackRepository.findById(id)
                .orElseThrow(() -> new FeedbackNotFoundException(id));
        feedback.setStatus(status);
        return feedbackRepository.save(feedback);
    }
}
