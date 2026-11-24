-- Phase 3.3: Track manual UNKNOWN resolution (who, when, why)
-- Additive only; existing rows have NULL resolution columns.
ALTER TABLE tbl_greeting_deliveries
    ADD COLUMN resolved_by VARCHAR(100) NULL,
    ADD COLUMN resolved_at DATETIME(6) NULL,
    ADD COLUMN resolved_reason VARCHAR(500) NULL;
