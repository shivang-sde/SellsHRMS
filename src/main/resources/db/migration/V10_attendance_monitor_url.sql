-- ============================================================
-- V10__attendance_date_not_null_and_attendance_summary_punch_fk_on_delete_set_null.sql
-- Idempotent. Safe to run on dev and prod regardless of the
-- current auto-generated FK name.
-- ============================================================


-- (1) Add a unique constraint on (organisation_id, url) to prevent duplicates.
ALTER TABLE monitor_urls
DROP INDEX uk_monitor_urls_org_name;

ALTER TABLE monitor_urls
ADD CONSTRAINT uk_monitor_urls_org_url
UNIQUE (organisation_id, url);

-- (2) attendance_date NOT NULL
--     On MySQL 8.0.12+, nullability changes may be INSTANT for some
--     cases; for a table rebuild prefer ALGORITHM=INPLACE, LOCK=NONE
--     if the table supports it. Otherwise run in a maintenance window.
ALTER TABLE tbl_punch_in_out
  MODIFY attendance_date DATE NOT NULL;

-- (3) Replace the punch_record_id FK with ON DELETE SET NULL,
--     discovering the real constraint name instead of hardcoding it.
SET @fk_name := (
    SELECT CONSTRAINT_NAME
    FROM information_schema.KEY_COLUMN_USAGE
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'tbl_attendance_summary'
      AND COLUMN_NAME = 'punch_record_id'
      AND REFERENCED_TABLE_NAME = 'tbl_punch_in_out'
    LIMIT 1
);

SET @delete_rule := (
    SELECT DELETE_RULE
    FROM information_schema.REFERENTIAL_CONSTRAINTS
    WHERE CONSTRAINT_SCHEMA = DATABASE()
      AND CONSTRAINT_NAME = @fk_name
);

-- Drop only if an FK exists and it is not already SET NULL
SET @sql := IF(@fk_name IS NOT NULL AND @delete_rule <> 'SET NULL',
    CONCAT('ALTER TABLE tbl_attendance_summary DROP FOREIGN KEY `', @fk_name, '`'),
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- Add only if no SET NULL FK exists yet
SET @add_needed := (
    SELECT COUNT(*) = 0
    FROM information_schema.REFERENTIAL_CONSTRAINTS
    WHERE CONSTRAINT_SCHEMA = DATABASE()
      AND TABLE_NAME = 'tbl_attendance_summary'
      AND REFERENCED_TABLE_NAME = 'tbl_punch_in_out'
      AND DELETE_RULE = 'SET NULL'
);

SET @sql := IF(@add_needed,
    'ALTER TABLE tbl_attendance_summary ADD CONSTRAINT fk_attendance_summary_punch_record FOREIGN KEY (punch_record_id) REFERENCES tbl_punch_in_out(id) ON DELETE SET NULL',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;