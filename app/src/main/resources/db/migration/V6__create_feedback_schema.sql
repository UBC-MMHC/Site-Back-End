-- Anonymous feedback (website, events and general suggestions).
-- Privacy: no user_id, email, IP address, user agent or cookie columns, by design.
-- created_at is rounded down to the hour by the application.

CREATE TABLE IF NOT EXISTS feedback (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    type VARCHAR(20) NOT NULL,
    event_name VARCHAR(200),
    rating INTEGER CHECK (rating BETWEEN 1 AND 5),
    message VARCHAR(2000) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'NEW',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_feedback_created_at ON feedback(created_at DESC);
CREATE INDEX IF NOT EXISTS idx_feedback_type_status ON feedback(type, status);
