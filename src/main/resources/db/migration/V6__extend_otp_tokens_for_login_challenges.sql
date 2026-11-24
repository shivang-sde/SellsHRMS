ALTER TABLE tbl_otp_token
    ADD COLUMN purpose VARCHAR(20) NOT NULL DEFAULT 'GENERAL',
    ADD COLUMN user_id BIGINT NULL,
    ADD COLUMN organisation_id BIGINT NULL,
    ADD COLUMN challenge_id VARCHAR(36) NULL,
    ADD COLUMN failed_attempts INT NOT NULL DEFAULT 0,
    ADD COLUMN challenge_expires_at DATETIME(6) NULL,
    ADD COLUMN generation_window_started_at DATETIME(6) NULL,
    ADD COLUMN generation_count INT NOT NULL DEFAULT 0,
    ADD COLUMN resend_available_at DATETIME(6) NULL,
    ADD UNIQUE INDEX uk_otp_challenge_id (challenge_id),
    ADD INDEX idx_otp_user_org_purpose_created (user_id, organisation_id, purpose, created_at);
