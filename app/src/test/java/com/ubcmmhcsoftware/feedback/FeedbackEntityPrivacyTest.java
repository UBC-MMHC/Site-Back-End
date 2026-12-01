package com.ubcmmhcsoftware.feedback;

import com.ubcmmhcsoftware.feedback.entity.Feedback;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Feedback is promised to be anonymous. If you need a new column, make sure it can't identify the
 * sender (no user id, email, IP, user agent, cookie or session), then update this list and the
 * privacy note on /feedback.
 */
class FeedbackEntityPrivacyTest {

    @Test
    void feedbackStoresContentOnly() {
        String[] columns = Arrays.stream(Feedback.class.getDeclaredFields())
                .filter(f -> !Modifier.isStatic(f.getModifiers()))
                .map(Field::getName)
                .toArray(String[]::new);

        assertThat(columns).containsExactlyInAnyOrder(
                "id", "type", "eventName", "rating", "message", "status", "createdAt");
    }
}
