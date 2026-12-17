-- Dedicated, narrowly scoped HRMS directory-read service credentials.
-- Only a SHA-256 hash of the opaque credential is persisted.

CREATE TABLE tbl_hrms_directory_read_credential (
    id BIGINT NOT NULL AUTO_INCREMENT,
    organisation_id BIGINT NOT NULL,
    key_hash VARCHAR(64) NOT NULL,
    key_prefix VARCHAR(16) NOT NULL,
    scope VARCHAR(64) NOT NULL,
    label VARCHAR(120) NULL,
    created_by_user_id BIGINT NULL,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    revoked_at DATETIME(6) NULL,
    revoked_reason VARCHAR(255) NULL,
    last_used_at DATETIME(6) NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_hrms_dir_read_cred_hash UNIQUE (key_hash),
    INDEX idx_hrms_dir_read_cred_org (organisation_id),
    INDEX idx_hrms_dir_read_cred_prefix (key_prefix),
    INDEX idx_hrms_dir_read_cred_org_scope_active (organisation_id, scope, is_active),
    CONSTRAINT fk_hrms_dir_read_cred_org
        FOREIGN KEY (organisation_id) REFERENCES tbl_organisation(id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;