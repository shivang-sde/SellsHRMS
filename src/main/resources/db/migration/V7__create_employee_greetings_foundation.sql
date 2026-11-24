CREATE TABLE tbl_greeting_occasion_catalog (
    id BIGINT NOT NULL AUTO_INCREMENT,
    occasion_key VARCHAR(64) NOT NULL,
    occasion_name VARCHAR(120) NOT NULL,
    description VARCHAR(500),
    default_recurrence_type VARCHAR(32) NOT NULL,
    default_fixed_date DATE NULL,
    default_annual_month INT NULL,
    default_annual_day INT NULL,
    is_active TINYINT(1) NOT NULL DEFAULT 1,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uk_greeting_catalog_key UNIQUE (occasion_key),
    CONSTRAINT chk_greeting_catalog_schedule CHECK (
        (default_recurrence_type = 'FIXED_DATE'
            AND default_fixed_date IS NOT NULL
            AND default_annual_month IS NULL
            AND default_annual_day IS NULL)
        OR
        (default_recurrence_type = 'ANNUAL_DATE'
            AND default_fixed_date IS NULL
            AND default_annual_month IS NOT NULL
            AND default_annual_day IS NOT NULL
            AND default_annual_month BETWEEN 1 AND 12
            AND default_annual_day BETWEEN 1 AND 31)
        OR
        (default_recurrence_type = 'VARIABLE_ANNUAL_DATE'
            AND default_fixed_date IS NULL
            AND default_annual_month IS NULL
            AND default_annual_day IS NULL)
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE tbl_greeting_template_defaults (
    id BIGINT NOT NULL AUTO_INCREMENT,
    occasion_key VARCHAR(64) NOT NULL,
    version INT NOT NULL,
    subject VARCHAR(500) NOT NULL,
    html_body LONGTEXT NOT NULL,
    is_active TINYINT(1) NOT NULL DEFAULT 1,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uk_greeting_template_default_version UNIQUE (occasion_key, version),
    INDEX idx_greeting_template_default_active (occasion_key, is_active, version),
    CONSTRAINT fk_greeting_template_default_catalog
        FOREIGN KEY (occasion_key) REFERENCES tbl_greeting_occasion_catalog(occasion_key) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE tbl_greeting_occasions (
    id BIGINT NOT NULL AUTO_INCREMENT,
    organisation_id BIGINT NOT NULL,
    system_catalog_id BIGINT NULL,
    occasion_key VARCHAR(64) NOT NULL,
    occasion_name VARCHAR(120) NOT NULL,
    description VARCHAR(500),
    enabled TINYINT(1) NOT NULL DEFAULT 0,
    recurrence_type VARCHAR(32) NOT NULL,
    fixed_date DATE NULL,
    annual_month INT NULL,
    annual_day INT NULL,
    timezone VARCHAR(64) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    created_by BIGINT NULL,
    updated_by BIGINT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_greeting_occasion_org_key UNIQUE (organisation_id, occasion_key),
    CONSTRAINT uk_greeting_occasion_org_catalog UNIQUE (organisation_id, system_catalog_id),
    CONSTRAINT uk_greeting_occasion_id_org UNIQUE (id, organisation_id),
    CONSTRAINT chk_greeting_occasion_schedule CHECK (
        (recurrence_type = 'FIXED_DATE'
            AND fixed_date IS NOT NULL
            AND annual_month IS NULL
            AND annual_day IS NULL)
        OR
        (recurrence_type = 'ANNUAL_DATE'
            AND fixed_date IS NULL
            AND annual_month IS NOT NULL
            AND annual_day IS NOT NULL
            AND annual_month BETWEEN 1 AND 12
            AND annual_day BETWEEN 1 AND 31)
        OR
        (recurrence_type = 'VARIABLE_ANNUAL_DATE'
            AND fixed_date IS NULL
            AND annual_month IS NULL
            AND annual_day IS NULL)
    ),
    INDEX idx_greeting_occasion_org_enabled (organisation_id, enabled),
    CONSTRAINT fk_greeting_occasion_org
        FOREIGN KEY (organisation_id) REFERENCES tbl_organisation(id) ON DELETE RESTRICT,
    CONSTRAINT fk_greeting_occasion_catalog
        FOREIGN KEY (system_catalog_id) REFERENCES tbl_greeting_occasion_catalog(id) ON DELETE RESTRICT,
    CONSTRAINT fk_greeting_occasion_created_by
        FOREIGN KEY (created_by) REFERENCES tbl_user(id) ON DELETE SET NULL,
    CONSTRAINT fk_greeting_occasion_updated_by
        FOREIGN KEY (updated_by) REFERENCES tbl_user(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE tbl_greeting_template_overrides (
    id BIGINT NOT NULL AUTO_INCREMENT,
    organisation_id BIGINT NOT NULL,
    occasion_id BIGINT NOT NULL,
    default_template_id BIGINT NULL,
    template_mode VARCHAR(16) NOT NULL,
    custom_subject VARCHAR(500) NULL,
    custom_html_body LONGTEXT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    created_by BIGINT NULL,
    updated_by BIGINT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_greeting_template_override_org_occasion UNIQUE (organisation_id, occasion_id),
    CONSTRAINT chk_greeting_template_override_selection CHECK (
        (template_mode = 'DEFAULT' AND default_template_id IS NOT NULL)
        OR
        (template_mode = 'CUSTOM'
            AND custom_subject IS NOT NULL
            AND custom_html_body IS NOT NULL)
    ),
    INDEX idx_greeting_template_override_occasion (occasion_id, organisation_id),
    CONSTRAINT fk_greeting_template_override_org
        FOREIGN KEY (organisation_id) REFERENCES tbl_organisation(id) ON DELETE RESTRICT,
    CONSTRAINT fk_greeting_template_override_occasion_org
        FOREIGN KEY (occasion_id, organisation_id)
        REFERENCES tbl_greeting_occasions(id, organisation_id) ON DELETE RESTRICT,
    CONSTRAINT fk_greeting_template_override_default
        FOREIGN KEY (default_template_id) REFERENCES tbl_greeting_template_defaults(id) ON DELETE RESTRICT,
    CONSTRAINT fk_greeting_template_override_created_by
        FOREIGN KEY (created_by) REFERENCES tbl_user(id) ON DELETE SET NULL,
    CONSTRAINT fk_greeting_template_override_updated_by
        FOREIGN KEY (updated_by) REFERENCES tbl_user(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE tbl_greeting_occurrences (
    id BIGINT NOT NULL AUTO_INCREMENT,
    organisation_id BIGINT NOT NULL,
    occasion_id BIGINT NOT NULL,
    occurrence_year INT NOT NULL,
    scheduled_local_datetime DATETIME(6) NOT NULL,
    timezone VARCHAR(64) NOT NULL,
    scheduled_at_utc DATETIME(6) NOT NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'PENDING',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uk_greeting_occurrence_org_occasion_year
        UNIQUE (organisation_id, occasion_id, occurrence_year),
    CONSTRAINT uk_greeting_occurrence_id_org UNIQUE (id, organisation_id),
    CONSTRAINT chk_greeting_occurrence_year CHECK (occurrence_year BETWEEN 1900 AND 9999),
    CONSTRAINT chk_greeting_occurrence_status CHECK (
        status IN ('PENDING', 'PROCESSING', 'COMPLETED', 'FAILED', 'CANCELLED')
    ),
    INDEX idx_greeting_occurrence_due (status, scheduled_at_utc),
    INDEX idx_greeting_occurrence_org (organisation_id, occasion_id),
    CONSTRAINT fk_greeting_occurrence_org
        FOREIGN KEY (organisation_id) REFERENCES tbl_organisation(id) ON DELETE RESTRICT,
    CONSTRAINT fk_greeting_occurrence_occasion_org
        FOREIGN KEY (occasion_id, organisation_id)
        REFERENCES tbl_greeting_occasions(id, organisation_id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE UNIQUE INDEX uk_employee_id_org_greeting_delivery
    ON tbl_employee (id, organisation_id);

CREATE TABLE tbl_greeting_deliveries (
    id BIGINT NOT NULL AUTO_INCREMENT,
    organisation_id BIGINT NOT NULL,
    occurrence_id BIGINT NOT NULL,
    employee_id BIGINT NOT NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'PENDING',
    attempt_count INT NOT NULL DEFAULT 0,
    next_attempt_at DATETIME(6) NULL,
    sent_at DATETIME(6) NULL,
    failure_code VARCHAR(128) NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uk_greeting_delivery_occurrence_employee UNIQUE (occurrence_id, employee_id),
    CONSTRAINT chk_greeting_delivery_attempt_count CHECK (attempt_count >= 0),
    CONSTRAINT chk_greeting_delivery_status CHECK (
        status IN ('PENDING', 'PROCESSING', 'SENT', 'FAILED', 'RETRYING', 'SKIPPED')
    ),
    INDEX idx_greeting_delivery_due (organisation_id, status, next_attempt_at),
    CONSTRAINT fk_greeting_delivery_org
        FOREIGN KEY (organisation_id) REFERENCES tbl_organisation(id) ON DELETE RESTRICT,
    CONSTRAINT fk_greeting_delivery_occurrence_org
        FOREIGN KEY (occurrence_id, organisation_id)
        REFERENCES tbl_greeting_occurrences(id, organisation_id) ON DELETE RESTRICT,
    CONSTRAINT fk_greeting_delivery_employee_org
        FOREIGN KEY (employee_id, organisation_id)
        REFERENCES tbl_employee(id, organisation_id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

INSERT INTO tbl_greeting_occasion_catalog
    (occasion_key, occasion_name, description, default_recurrence_type,
     default_annual_month, default_annual_day, is_active)
VALUES
    ('DIWALI', 'Diwali', 'Festival of lights', 'VARIABLE_ANNUAL_DATE', NULL, NULL, 1),
    ('HOLI', 'Holi', 'Festival of colours', 'VARIABLE_ANNUAL_DATE', NULL, NULL, 1),
    ('CHRISTMAS', 'Christmas', 'Christmas Day', 'ANNUAL_DATE', 12, 25, 1);

INSERT INTO tbl_greeting_template_defaults
    (occasion_key, version, subject, html_body, is_active)
VALUES
    ('DIWALI', 1, 'Wishing you a joyful Diwali',
     '<p>Wishing you and your loved ones a joyful Diwali filled with light and happiness.</p>', 1),
    ('HOLI', 1, 'Wishing you a happy Holi',
     '<p>Wishing you and your loved ones a happy Holi filled with colour and joy.</p>', 1),
    ('CHRISTMAS', 1, 'Warm wishes this Christmas',
     '<p>Wishing you and your loved ones peace and happiness this Christmas.</p>', 1);
