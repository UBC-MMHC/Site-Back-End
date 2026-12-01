package com.ubcmmhcsoftware.feedback.ratelimit;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

class FeedbackRateLimiterTest {

    private static final Duration WINDOW = Duration.ofMinutes(10);

    /** A clock the test can move forward. */
    private static final class MutableClock extends Clock {
        private Instant now = Instant.parse("2026-12-01T18:00:00Z");

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }

    @Test
    void allowsUpToThePerClientLimitThenBlocks() {
        FeedbackRateLimiter limiter = new FeedbackRateLimiter(3, 100, WINDOW, new MutableClock());

        assertThat(limiter.tryAcquire("203.0.113.7")).isTrue();
        assertThat(limiter.tryAcquire("203.0.113.7")).isTrue();
        assertThat(limiter.tryAcquire("203.0.113.7")).isTrue();
        assertThat(limiter.tryAcquire("203.0.113.7")).isFalse();
        assertThat(limiter.tryAcquire("198.51.100.4")).isTrue();
    }

    @Test
    void forgetsClientsOnceTheWindowPasses() {
        MutableClock clock = new MutableClock();
        FeedbackRateLimiter limiter = new FeedbackRateLimiter(1, 100, WINDOW, clock);

        assertThat(limiter.tryAcquire("203.0.113.7")).isTrue();
        assertThat(limiter.tryAcquire("203.0.113.7")).isFalse();

        clock.advance(WINDOW.minusSeconds(1));
        assertThat(limiter.tryAcquire("203.0.113.7")).isFalse();

        clock.advance(Duration.ofSeconds(1));
        assertThat(limiter.tryAcquire("203.0.113.7")).isTrue();
    }

    @Test
    void globalCeilingAppliesAcrossClients() {
        MutableClock clock = new MutableClock();
        FeedbackRateLimiter limiter = new FeedbackRateLimiter(10, 2, WINDOW, clock);

        assertThat(limiter.tryAcquire("203.0.113.1")).isTrue();
        assertThat(limiter.tryAcquire("203.0.113.2")).isTrue();
        assertThat(limiter.tryAcquire("203.0.113.3")).isFalse();

        clock.advance(WINDOW);
        assertThat(limiter.tryAcquire("203.0.113.3")).isTrue();
    }

    @Test
    void missingAddressIsStillLimited() {
        FeedbackRateLimiter limiter = new FeedbackRateLimiter(1, 100, WINDOW, new MutableClock());

        assertThat(limiter.tryAcquire(null)).isTrue();
        assertThat(limiter.tryAcquire(null)).isFalse();
    }
}
