ALTER TABLE device ADD COLUMN activated_at TIMESTAMPTZ;
ALTER TABLE device ADD COLUMN activation_token_hash CHAR(64);
CREATE INDEX ix_device_owner_status ON device (owner_id, status, created_at DESC);
