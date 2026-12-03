package com.ubcmmhcsoftware.feedback.entity;

import com.ubcmmhcsoftware.feedback.enums.FeedbackStatus;
import com.ubcmmhcsoftware.feedback.enums.FeedbackType;
import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.UUID;

/**
 * Anonymous feedback about the website, an event or the club in general.
 * <p>
 * Privacy: this entity deliberately has no user id, email, IP address, user agent or cookie
 * columns. {@code FeedbackEntityPrivacyTest} fails if one is added. {@code createdAt} is rounded
 * down to the hour so a row can't be matched to a request in hosting access logs.
 */
@Entity
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "feedback")
public class Feedback {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private FeedbackType type;

    @Column(name = "event_name", length = 200)
    private String eventName;

    private Integer rating;

    @Column(nullable = false, length = 2000)
    private String message;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private FeedbackStatus status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
}
