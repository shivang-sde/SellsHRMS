-- Phase 3.2: delivery reliability hardening. Additive columns + widened status check.

ALTER TABLE tbl_greeting_deliveries
    ADD COLUMN claim_token VARCHAR(64) NULL,
    ADD COLUMN processing_started_at DATETIME(6) NULL,
    ADD COLUMN claim_expires_at DATETIME(6) NULL,
    ADD COLUMN template_mode VARCHAR(16) NULL,
    ADD COLUMN template_default_id BIGINT NULL,
    ADD COLUMN template_default_version INT NULL,
    ADD COLUMN custom_subject_snapshot VARCHAR(500) NULL,
    ADD COLUMN custom_html_snapshot LONGTEXT NULL;

ALTER TABLE tbl_greeting_deliveries
    DROP CHECK chk_greeting_delivery_status;

ALTER TABLE tbl_greeting_deliveries
    ADD CONSTRAINT chk_greeting_delivery_status CHECK (
        status IN ('PENDING', 'PROCESSING', 'SENT', 'FAILED', 'RETRYING', 'SKIPPED', 'UNKNOWN')
    ),
    ADD CONSTRAINT chk_greeting_delivery_claim
        CHECK (claim_token IS NULL OR claim_expires_at IS NOT NULL),
    ADD CONSTRAINT fk_greeting_delivery_template_default
        FOREIGN KEY (template_default_id) REFERENCES tbl_greeting_template_defaults(id) ON DELETE RESTRICT,
    ADD INDEX idx_greeting_delivery_lease (status, claim_expires_at);
