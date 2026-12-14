ALTER TABLE outbox_event ADD COLUMN claimed_until TIMESTAMPTZ;
ALTER TABLE outbox_event ADD COLUMN last_error TEXT;
ALTER TABLE outbox_event ADD COLUMN failed_at TIMESTAMPTZ;
CREATE INDEX ix_outbox_retryable ON outbox_event (occurred_at, id)
    WHERE published_at IS NULL AND failed_at IS NULL;
