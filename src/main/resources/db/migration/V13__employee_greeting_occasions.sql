-- Employee-based occasions (birthday / work anniversary): per-employee configuration,
-- celebration-date overrides, and employee-scoped occurrences.
-- Additive: existing organisation-wide occurrences keep subject_employee_id NULL,
-- and their uniqueness is preserved through the generated subject_key = 0.

CREATE TABLE tbl_employee_greeting_config (
    id BIGINT NOT NULL AUTO_INCREMENT,
    organisation_id BIGINT NOT NULL,
    employee_id BIGINT NOT NULL,
    occasion_key VARCHAR(64) NOT NULL,
    enabled TINYINT(1) NOT NULL DEFAULT 1,
    date_accuracy VARCHAR(20) NOT NULL DEFAULT 'FULL_DATE',
    verification_status VARCHAR(30) NOT NULL DEFAULT 'UNVERIFIED',
    override_date DATE NULL,
    override_reason VARCHAR(500) NULL,
    override_by BIGINT NULL,
    override_at DATETIME(6) NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uk_employee_greeting_config UNIQUE (organisation_id, employee_id, occasion_key),
    CONSTRAINT chk_employee_greeting_config_accuracy CHECK (
        date_accuracy IN ('FULL_DATE', 'DAY_MONTH_ONLY')
    ),
    CONSTRAINT chk_employee_greeting_config_verification CHECK (
        verification_status IN ('UNVERIFIED', 'VERIFIED', 'NEEDS_CORRECTION', 'DAY_MONTH_CONFIRMED')
    ),
    CONSTRAINT chk_employee_greeting_config_override CHECK (
        override_date IS NULL OR override_reason IS NOT NULL
    ),
    INDEX idx_employee_greeting_config_org (organisation_id, occasion_key),
    CONSTRAINT fk_employee_greeting_config_org
        FOREIGN KEY (organisation_id) REFERENCES tbl_organisation(id) ON DELETE RESTRICT,
    CONSTRAINT fk_employee_greeting_config_employee
        FOREIGN KEY (employee_id, organisation_id)
        REFERENCES tbl_employee(id, organisation_id) ON DELETE RESTRICT,
    CONSTRAINT fk_employee_greeting_config_occasion
        FOREIGN KEY (organisation_id, occasion_key)
        REFERENCES tbl_greeting_occasions(organisation_id, occasion_key) ON DELETE CASCADE,
    CONSTRAINT fk_employee_greeting_config_override_by
        FOREIGN KEY (override_by) REFERENCES tbl_user(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

ALTER TABLE tbl_greeting_occurrences
    ADD COLUMN subject_employee_id BIGINT NULL AFTER occasion_id,
    ADD COLUMN subject_key BIGINT GENERATED ALWAYS AS (COALESCE(subject_employee_id, 0)) STORED,
    ADD CONSTRAINT fk_greeting_occurrence_subject_employee
        FOREIGN KEY (subject_employee_id, organisation_id)
        REFERENCES tbl_employee(id, organisation_id) ON DELETE RESTRICT;

ALTER TABLE tbl_greeting_occurrences
    DROP INDEX uk_greeting_occurrence_org_occasion_year;

ALTER TABLE tbl_greeting_occurrences
    ADD CONSTRAINT uk_greeting_occurrence_org_occasion_year_subject
        UNIQUE (organisation_id, occasion_id, occurrence_year, subject_key);
