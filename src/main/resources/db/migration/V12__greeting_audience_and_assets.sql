-- Phase 4: Audience-specific greeting templates and asset management
-- Additive only; existing rows keep NULL audience and continue to work.

-- 1. Add audience column to greeting template overrides
ALTER TABLE tbl_greeting_template_overrides
    ADD COLUMN audience VARCHAR(32) NULL AFTER template_mode;

-- Keep an index for the organisation foreign key before dropping the old unique key
ALTER TABLE tbl_greeting_template_overrides
    ADD INDEX idx_greeting_template_override_org (organisation_id);

-- Drop old unique constraint and add audience-aware one
ALTER TABLE tbl_greeting_template_overrides
    DROP INDEX uk_greeting_template_override_org_occasion;

ALTER TABLE tbl_greeting_template_overrides
    ADD CONSTRAINT uk_greeting_template_override_org_occasion_audience
        UNIQUE (organisation_id, occasion_id, audience);

-- Widen check constraint to allow audience-specific validation
ALTER TABLE tbl_greeting_template_overrides
    DROP CHECK chk_greeting_template_override_selection;

ALTER TABLE tbl_greeting_template_overrides
    ADD CONSTRAINT chk_greeting_template_override_selection CHECK (
        (template_mode = 'DEFAULT' AND default_template_id IS NOT NULL)
        OR
        (template_mode = 'CUSTOM'
            AND custom_subject IS NOT NULL
            AND custom_html_body IS NOT NULL)
    ),
    ADD CONSTRAINT chk_greeting_template_override_audience
        CHECK (audience IN ('PERSONAL', 'TEAM', 'ORGANISATION') OR audience IS NULL),
    ADD INDEX idx_greeting_template_override_audience (occasion_id, organisation_id, audience);

-- 2. Add audience column to greeting deliveries
ALTER TABLE tbl_greeting_deliveries
    ADD COLUMN audience VARCHAR(32) NULL AFTER template_mode;

-- Drop old unique constraint and add audience-aware one
ALTER TABLE tbl_greeting_deliveries
    DROP INDEX uk_greeting_delivery_occurrence_employee;

ALTER TABLE tbl_greeting_deliveries
    ADD CONSTRAINT uk_greeting_delivery_occurrence_employee_audience
        UNIQUE (occurrence_id, employee_id, audience);

-- Add check constraint for audience values
ALTER TABLE tbl_greeting_deliveries
    ADD CONSTRAINT chk_greeting_delivery_audience
        CHECK (audience IN ('PERSONAL', 'TEAM', 'ORGANISATION') OR audience IS NULL);

-- Add index for audience-based queries
ALTER TABLE tbl_greeting_deliveries
    ADD INDEX idx_greeting_delivery_audience (organisation_id, audience, status);

-- 3. Greeting asset table for uploaded images and attachments
CREATE TABLE tbl_greeting_asset (
    id BIGINT NOT NULL AUTO_INCREMENT,
    organisation_id BIGINT NOT NULL,
    occasion_id BIGINT NULL,
    original_filename VARCHAR(255) NOT NULL,
    storage_filename VARCHAR(255) NOT NULL,
    content_type VARCHAR(100) NOT NULL,
    size_bytes BIGINT NOT NULL,
    asset_type VARCHAR(32) NOT NULL,
    url_path VARCHAR(500) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    created_by BIGINT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_greeting_asset_storage_filename UNIQUE (storage_filename),
    CONSTRAINT chk_greeting_asset_type CHECK (
        asset_type IN ('INLINE_IMAGE', 'ATTACHMENT')
    ),
    INDEX idx_greeting_asset_org (organisation_id),
    INDEX idx_greeting_asset_occasion (occasion_id),
    CONSTRAINT fk_greeting_asset_org
        FOREIGN KEY (organisation_id) REFERENCES tbl_organisation(id) ON DELETE RESTRICT,
    CONSTRAINT fk_greeting_asset_occasion
        FOREIGN KEY (occasion_id) REFERENCES tbl_greeting_occasions(id) ON DELETE SET NULL,
    CONSTRAINT fk_greeting_asset_created_by
        FOREIGN KEY (created_by) REFERENCES tbl_user(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 4. Downloadable attachments linked to an audience-specific template override
CREATE TABLE tbl_greeting_template_attachment (
    id BIGINT NOT NULL AUTO_INCREMENT,
    organisation_id BIGINT NOT NULL,
    template_override_id BIGINT NOT NULL,
    asset_id BIGINT NOT NULL,
    display_order INT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uk_greeting_template_attachment UNIQUE (template_override_id, asset_id),
    INDEX idx_greeting_template_attachment_override (template_override_id),
    CONSTRAINT fk_greeting_template_attachment_org
        FOREIGN KEY (organisation_id) REFERENCES tbl_organisation(id) ON DELETE RESTRICT,
    CONSTRAINT fk_greeting_template_attachment_override
        FOREIGN KEY (template_override_id) REFERENCES tbl_greeting_template_overrides(id) ON DELETE CASCADE,
    CONSTRAINT fk_greeting_template_attachment_asset
        FOREIGN KEY (asset_id) REFERENCES tbl_greeting_asset(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
