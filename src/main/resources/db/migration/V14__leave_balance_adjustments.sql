-- Administrative leave balance adjustments.
--
-- The authoritative balance model becomes:
--   closing_balance = opening_balance + accrued + carried_forward
--                     + adjusted - encashed - availed
--
-- adjusted is the signed sum of every CREDIT/DEBIT/SET_BALANCE operation and
-- defaults to 0, so existing rows keep the original arithmetic untouched.
-- availed and accrued are deliberately NOT reused: availed stays exactly the
-- approved leave consumption (I1) and accrued stays accrual reporting.

-- 1. Adjustment component on the balance row.
ALTER TABLE tbl_employee_leave_balance
    ADD COLUMN adjusted DOUBLE NOT NULL DEFAULT 0 AFTER carried_forward;

-- 2. Widen the I2 check constraint to include the adjustment component.
ALTER TABLE tbl_employee_leave_balance
    DROP CHECK chk_leave_balance_math;

ALTER TABLE tbl_employee_leave_balance
    ADD CONSTRAINT chk_leave_balance_math
        CHECK (
            ABS(
                (COALESCE(opening_balance, 0) + COALESCE(accrued, 0)
                 + COALESCE(carried_forward, 0) + COALESCE(adjusted, 0)
                 - COALESCE(encashed, 0) - COALESCE(availed, 0))
                - COALESCE(closing_balance, 0)
            ) < 0.01
        );

-- 3. Append-only adjustment history.
CREATE TABLE tbl_leave_balance_adjustment
(
    id                        BIGINT AUTO_INCREMENT PRIMARY KEY,
    organisation_id           BIGINT        NOT NULL,
    employee_id               BIGINT        NOT NULL,
    employee_leave_balance_id BIGINT        NOT NULL,
    leave_type_id             BIGINT        NOT NULL,
    leave_year                VARCHAR(20)   NOT NULL,
    operation                 VARCHAR(20)   NOT NULL,
    requested_amount          DOUBLE        NOT NULL,
    effective_delta           DOUBLE        NOT NULL,
    previous_closing_balance  DOUBLE        NOT NULL,
    new_closing_balance       DOUBLE        NOT NULL,
    reason                    VARCHAR(500)  NOT NULL,
    performed_by_user_id      BIGINT        NULL,
    performed_by_name         VARCHAR(150)  NULL,
    performed_at              DATETIME(6)   NOT NULL,
    CONSTRAINT chk_leave_balance_adjustment_operation
        CHECK (operation IN ('CREDIT', 'DEBIT', 'SET_BALANCE')),
    INDEX idx_leave_balance_adjustment_balance (employee_leave_balance_id, performed_at),
    INDEX idx_leave_balance_adjustment_scope (organisation_id, employee_id, leave_type_id, leave_year)
);
