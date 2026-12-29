-- Phase B: safe, idempotent monthly leave accrual.
--
-- One run row is the DB-enforced idempotency key per organisation, leave year
-- and accrual period. Detail rows are the append-only per-balance audit of
-- every credited amount. Balance columns keep their existing arithmetic:
--   closing_balance = opening_balance + accrued + carried_forward
--                     + adjusted - encashed - availed
-- Only accrued and closing_balance are changed by monthly accrual.

CREATE TABLE tbl_leave_accrual_run
(
    id                    BIGINT AUTO_INCREMENT PRIMARY KEY,
    organisation_id       BIGINT        NOT NULL,
    leave_year            VARCHAR(20)   NOT NULL,
    period                VARCHAR(7)    NOT NULL,
    period_start          DATE          NOT NULL,
    period_end            DATE          NOT NULL,
    status                VARCHAR(20)   NOT NULL,
    trigger_source        VARCHAR(20)   NOT NULL,
    initiated_by_user_id  BIGINT        NULL,
    initiated_by_name     VARCHAR(150)  NULL,
    eligible_row_count    INT           NOT NULL DEFAULT 0,
    credited_row_count    INT           NOT NULL DEFAULT 0,
    total_credited        DOUBLE        NOT NULL DEFAULT 0,
    started_at            DATETIME(6)   NOT NULL,
    completed_at          DATETIME(6)   NULL,
    failure_info          VARCHAR(500)  NULL,
    CONSTRAINT uk_leave_accrual_run_scope UNIQUE (organisation_id, leave_year, period),
    CONSTRAINT chk_leave_accrual_run_status
        CHECK (status IN ('PROCESSING', 'COMPLETED', 'FAILED')),
    CONSTRAINT chk_leave_accrual_run_trigger
        CHECK (trigger_source IN ('SCHEDULED', 'MANUAL')),
    CONSTRAINT chk_leave_accrual_run_counts
        CHECK (eligible_row_count >= 0 AND credited_row_count >= 0 AND total_credited >= 0),
    INDEX idx_leave_accrual_run_org_period (organisation_id, period),
    INDEX idx_leave_accrual_run_status (status, started_at)
);

CREATE TABLE tbl_leave_accrual_detail
(
    id                          BIGINT AUTO_INCREMENT PRIMARY KEY,
    accrual_run_id              BIGINT        NOT NULL,
    organisation_id             BIGINT        NOT NULL,
    employee_id                 BIGINT        NOT NULL,
    leave_type_id               BIGINT        NOT NULL,
    employee_leave_balance_id   BIGINT        NOT NULL,
    leave_year                  VARCHAR(20)   NOT NULL,
    period                      VARCHAR(7)    NOT NULL,
    period_start                DATE          NOT NULL,
    period_end                  DATE          NOT NULL,
    previous_accrued            DOUBLE        NOT NULL,
    credited_amount             DOUBLE        NOT NULL,
    new_accrued                 DOUBLE        NOT NULL,
    calculation_basis           VARCHAR(1000) NOT NULL,
    joining_date                DATE          NULL,
    annual_entitlement          DOUBLE        NULL,
    annual_cap                  DOUBLE        NOT NULL,
    previous_closing_balance    DOUBLE        NOT NULL,
    new_closing_balance         DOUBLE        NOT NULL,
    calculated_at               DATETIME(6)   NOT NULL,
    CONSTRAINT uk_leave_accrual_detail_run_balance
        UNIQUE (accrual_run_id, employee_leave_balance_id),
    CONSTRAINT uk_leave_accrual_detail_scope
        UNIQUE (organisation_id, employee_id, leave_type_id, leave_year, period),
    CONSTRAINT chk_leave_accrual_detail_amount
        CHECK (credited_amount > 0 AND previous_accrued >= 0 AND new_accrued >= 0 AND annual_cap >= 0),
    INDEX idx_leave_accrual_detail_balance (employee_leave_balance_id, calculated_at),
    INDEX idx_leave_accrual_detail_org_period (organisation_id, leave_year, period)
);
