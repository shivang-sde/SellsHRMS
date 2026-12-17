-- Phase 5.5: HRMS <-> Connect Meet synchronization record.
-- Connect owns meetings; this table is the minimal HRMS-side reference used
-- for durable create (insert-then-call with a stable external ref) and
-- explicit retry/reconciliation. It never stores Connect credentials, tokens,
-- or meeting media. Additive only; no existing table is altered.
CREATE TABLE IF NOT EXISTS hrms_connect_meetings (
    id BIGINT NOT NULL AUTO_INCREMENT,
    organisation_id BIGINT NOT NULL,
    created_by_user_id BIGINT NOT NULL,
    external_ref VARCHAR(191) NOT NULL,
    connect_meeting_id VARCHAR(64) NULL,
    meeting_code VARCHAR(32) NULL,
    title VARCHAR(200) NOT NULL,
    description VARCHAR(2000) NULL,
    starts_at DATETIME(6) NULL,
    duration_min INT NOT NULL DEFAULT 30,
    timezone VARCHAR(64) NOT NULL DEFAULT 'Asia/Kolkata',
    sync_status VARCHAR(16) NOT NULL DEFAULT 'PENDING',
    connect_status VARCHAR(16) NULL,
    version INT NOT NULL DEFAULT 0,
    last_error VARCHAR(500) NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uq_hrms_connect_meeting_ref (external_ref),
    KEY idx_hrms_connect_meeting_org (organisation_id, sync_status),
    KEY idx_hrms_connect_meeting_creator (created_by_user_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
