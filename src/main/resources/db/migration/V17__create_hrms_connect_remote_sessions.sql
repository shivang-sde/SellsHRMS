-- Phase 5.6: HRMS <-> Connect Remote Desk synchronization record + permissions.
-- Connect owns remote sessions, consent state and the LiveKit room; this table
-- is the minimal HRMS-side reference (who in this organisation requested which
-- employee device, under which stable external ref). It never stores Connect
-- credentials, consent assertions, LiveKit passes, or key material.
-- Additive only; no existing table is altered.
CREATE TABLE IF NOT EXISTS hrms_connect_remote_sessions (
    id BIGINT NOT NULL AUTO_INCREMENT,
    organisation_id BIGINT NOT NULL,
    requested_by_user_id BIGINT NOT NULL,
    employee_user_id BIGINT NOT NULL,
    external_ref VARCHAR(191) NOT NULL,
    connect_meeting_id VARCHAR(64) NULL,
    device_id VARCHAR(64) NOT NULL,
    requested_access VARCHAR(16) NOT NULL DEFAULT 'view',
    sync_status VARCHAR(16) NOT NULL DEFAULT 'PENDING',
    connect_status VARCHAR(32) NULL,
    view_status VARCHAR(16) NULL,
    control_status VARCHAR(16) NULL,
    version INT NOT NULL DEFAULT 0,
    last_error VARCHAR(500) NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uq_hrms_connect_remote_ref (external_ref),
    KEY idx_hrms_connect_remote_org (organisation_id, sync_status),
    KEY idx_hrms_connect_remote_requester (requested_by_user_id),
    KEY idx_hrms_connect_remote_employee (employee_user_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- Separate Remote Desk permissions (Phase 5.6). remote.view never implies
-- remote.control. Role assignment stays in the existing admin UI; no role is
-- modified here and no administrator bypass is invented.
INSERT IGNORE INTO tbl_permission (module, action, code, active)
VALUES ('remote', 'view', 'remote.view', 1),
       ('remote', 'control', 'remote.control', 1);
