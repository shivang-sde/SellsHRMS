-- Phase 1C: Statutory rule versioning and jurisdiction support
-- Adds version and jurisdiction fields to tbl_statutory_rule

ALTER TABLE tbl_statutory_rule
    ADD COLUMN IF NOT EXISTS version INT DEFAULT 1,
    ADD COLUMN IF NOT EXISTS country_code VARCHAR(5),
    ADD COLUMN IF NOT EXISTS state_code VARCHAR(5);

-- Backfill any pre-existing rows that have NULL version
UPDATE tbl_statutory_rule SET version = 1 WHERE version IS NULL;

-- Index for deterministic effective-rule resolution
CREATE INDEX idx_statutory_rule_component_effective
    ON tbl_statutory_rule(statutory_component_id, country_code, state_code, effective_from, effective_to, version);

-- Index for active rule lookup
CREATE INDEX idx_statutory_rule_active
    ON tbl_statutory_rule(active, statutory_component_id);