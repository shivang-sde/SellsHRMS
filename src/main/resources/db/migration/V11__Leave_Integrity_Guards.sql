-- Leave/attendance integrity guards.
--
-- Order matters: legacy rows are backfilled and repaired BEFORE the balance
-- check constraint is added, otherwise pre-existing drift would make this
-- migration fail on a production database.
--
-- Invariants enforced/repaired here:
--   I1 availed = SUM(APPROVE leave_days) for the matching employee/type/year
--   I2 closing_balance = opening + accrued + carried_forward - encashed - availed
--   I3 every leave has a leave_year derived from start_date + org policy
--
-- I4 (overlapping APPROVE leaves) cannot be enforced with a MySQL partial
-- unique index, so it is enforced in LeaveServiceImpl and detected nightly by
-- LeaveReconciliationService.

-- ---------------------------------------------------------------------------
-- 1. Backfill leave_year for rows that are NULL, blank, or inconsistent.
--    Policy month precedence: leave_year_start_month -> financial_year_start_month -> 4.
-- ---------------------------------------------------------------------------
UPDATE tbl_leave l
LEFT JOIN tbl_organisation_policy p ON p.organisation_id = l.organisation_id
SET l.leave_year = CONCAT(
        'LY',
        CASE
            WHEN MONTH(l.start_date) >= COALESCE(p.leave_year_start_month, p.financial_year_start_month, 4)
                THEN YEAR(l.start_date)
            ELSE YEAR(l.start_date) - 1
        END,
        '-',
        RIGHT(
            CASE
                WHEN MONTH(l.start_date) >= COALESCE(p.leave_year_start_month, p.financial_year_start_month, 4)
                    THEN YEAR(l.start_date) + 1
                ELSE YEAR(l.start_date)
            END,
            2
        )
    )
WHERE l.leave_year IS NULL
   OR TRIM(l.leave_year) = ''
   OR l.leave_year <> CONCAT(
        'LY',
        CASE
            WHEN MONTH(l.start_date) >= COALESCE(p.leave_year_start_month, p.financial_year_start_month, 4)
                THEN YEAR(l.start_date)
            ELSE YEAR(l.start_date) - 1
        END,
        '-',
        RIGHT(
            CASE
                WHEN MONTH(l.start_date) >= COALESCE(p.leave_year_start_month, p.financial_year_start_month, 4)
                    THEN YEAR(l.start_date) + 1
                ELSE YEAR(l.start_date)
            END,
            2
        )
    );

-- ---------------------------------------------------------------------------
-- 2. Recompute availed for every ACTIVE row from ALL APPROVE leaves
--    (including the rows whose NULL leave_year was just backfilled).
-- ---------------------------------------------------------------------------
UPDATE tbl_employee_leave_balance b
SET b.availed = (
        SELECT COALESCE(SUM(l.leave_days), 0)
        FROM tbl_leave l
        WHERE l.employee_id = b.employee_id
          AND l.leave_type_id = b.leave_type_id
          AND l.leave_year = b.leave_year
          AND l.leave_status = 'APPROVE'
    )
WHERE b.balance_status = 'ACTIVE';

-- ---------------------------------------------------------------------------
-- 3. Repair closing_balance everywhere so the check constraint can be added.
--    (LOCKED/ARCHIVED rows keep their availed value; only the arithmetic is fixed.)
-- ---------------------------------------------------------------------------
UPDATE tbl_employee_leave_balance b
SET b.closing_balance = COALESCE(b.opening_balance, 0)
                      + COALESCE(b.accrued, 0)
                      + COALESCE(b.carried_forward, 0)
                      - COALESCE(b.encashed, 0)
                      - COALESCE(b.availed, 0)
WHERE ABS(
          (COALESCE(b.opening_balance, 0) + COALESCE(b.accrued, 0) + COALESCE(b.carried_forward, 0)
           - COALESCE(b.encashed, 0) - COALESCE(b.availed, 0))
          - COALESCE(b.closing_balance, 0)
      ) >= 0.01;

-- ---------------------------------------------------------------------------
-- 4. I2 database guard. A legitimately negative closing balance is allowed as
--    long as the components add up; the constraint only rejects arithmetic drift.
-- ---------------------------------------------------------------------------
ALTER TABLE tbl_employee_leave_balance
    ADD CONSTRAINT chk_leave_balance_math
    CHECK (
        ABS(
            (COALESCE(opening_balance, 0) + COALESCE(accrued, 0) + COALESCE(carried_forward, 0)
             - COALESCE(encashed, 0) - COALESCE(availed, 0))
            - COALESCE(closing_balance, 0)
        ) < 0.01
    );

-- ---------------------------------------------------------------------------
-- 5. Reconciliation query index.
-- ---------------------------------------------------------------------------
CREATE INDEX idx_leave_recon_emp_type_year_status
    ON tbl_leave (employee_id, leave_type_id, leave_year, leave_status);

-- ---------------------------------------------------------------------------
-- 6. Audit trail for explicit admin healing.
-- ---------------------------------------------------------------------------
CREATE TABLE tbl_leave_reconciliation_audit
(
    id                     BIGINT AUTO_INCREMENT PRIMARY KEY,
    organisation_id        BIGINT       NOT NULL,
    leave_year             VARCHAR(20)  NOT NULL,
    actor_user_id          BIGINT       NULL,
    employee_id            BIGINT       NULL,
    leave_type_id          BIGINT       NULL,
    before_availed         DOUBLE       NULL,
    after_availed          DOUBLE       NULL,
    before_closing_balance DOUBLE       NULL,
    after_closing_balance  DOUBLE       NULL,
    repaired_at            DATETIME(6)  NOT NULL,
    notes                  VARCHAR(500) NULL
);
