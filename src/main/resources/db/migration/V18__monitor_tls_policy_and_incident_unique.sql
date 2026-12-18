-- =====================================================
-- V18: Monitor TLS policy + unresolved incident uniqueness
-- MySQL 8.0.45 compatible, repeatable DDL.
-- Existing objects are validated and preserved.
-- =====================================================

-- 1. Add tls_policy only when missing; validate an existing definition.
SET @ddl = (
    SELECT CASE
        WHEN COUNT(*) = 0 THEN
            'ALTER TABLE monitor_urls ADD COLUMN tls_policy VARCHAR(10) NOT NULL DEFAULT ''ENFORCE'''
        WHEN SUM(CASE
            WHEN DATA_TYPE = 'varchar'
             AND CHARACTER_MAXIMUM_LENGTH = 10
             AND IS_NULLABLE = 'NO'
             AND COLUMN_DEFAULT = 'ENFORCE'
             AND EXTRA = ''
            THEN 0 ELSE 1 END) = 0 THEN
            'SELECT 1'
        ELSE
            'SELECT * FROM `V18_FAILED_tls_policy_definition`'
    END
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'monitor_urls'
      AND COLUMN_NAME = 'tls_policy'
);

PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- 2. Add unresolved_url_id only when missing; validate an existing definition.
-- VIRTUAL is used because MySQL 8.0 rejects adding a STORED generated column
-- to a table that has an ON DELETE CASCADE foreign key (error 1215).
SET @ddl = (
    SELECT CASE
        WHEN COUNT(*) = 0 THEN
            'ALTER TABLE monitor_incidents ADD COLUMN unresolved_url_id VARCHAR(36) GENERATED ALWAYS AS (CASE WHEN is_resolved = 0 THEN url_id ELSE NULL END) VIRTUAL'
        WHEN SUM(CASE
            WHEN DATA_TYPE = 'varchar'
             AND CHARACTER_MAXIMUM_LENGTH = 36
             AND IS_NULLABLE = 'YES'
             AND COLUMN_DEFAULT IS NULL
             AND EXTRA IN ('VIRTUAL GENERATED', 'STORED GENERATED')
             AND LOWER(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(GENERATION_EXPRESSION, '`', ''), ' ', ''), '(', ''), ')', ''), CHAR(10), ''), CHAR(13), '')) = 'casewhenis_resolved=0thenurl_idelsenullend'
            THEN 0 ELSE 1 END) = 0 THEN
            'SELECT 1'
        ELSE
            'SELECT * FROM `V18_FAILED_unresolved_url_id_definition`'
    END
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'monitor_incidents'
      AND COLUMN_NAME = 'unresolved_url_id'
);

PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- 3. Create unique index only when missing; validate an existing definition.
-- Fail before creating the index if duplicate unresolved incidents exist.
SET @ddl = (
    SELECT CASE
        WHEN COUNT(*) = 0 THEN
            IF(
                (SELECT COUNT(*) FROM (
                    SELECT url_id
                    FROM monitor_incidents
                    WHERE is_resolved = 0
                    GROUP BY url_id
                    HAVING COUNT(*) > 1
                ) duplicate_unresolved) > 0,
                'SELECT * FROM `V18_FAILED_duplicate_unresolved_incidents`',
                'CREATE UNIQUE INDEX uq_monitor_incidents_unresolved_url ON monitor_incidents (unresolved_url_id)'
            )
        WHEN COUNT(*) = 1
         AND SUM(CASE
            WHEN NON_UNIQUE = 0
             AND COLUMN_NAME = 'unresolved_url_id'
             AND SEQ_IN_INDEX = 1
             AND SUB_PART IS NULL
            THEN 0 ELSE 1 END) = 0 THEN
            'SELECT 1'
        ELSE
            'SELECT * FROM `V18_FAILED_unique_index_definition`'
    END
    FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'monitor_incidents'
      AND INDEX_NAME = 'uq_monitor_incidents_unresolved_url'
);

PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- 4. Create composite index only when missing; validate an existing definition.
SET @ddl = (
    SELECT CASE
        WHEN COUNT(*) = 0 THEN
            'CREATE INDEX idx_monitor_incidents_url_resolved_started ON monitor_incidents (url_id, is_resolved, started_at)'
        WHEN COUNT(*) = 3
         AND SUM(CASE
            WHEN NON_UNIQUE = 1
             AND SUB_PART IS NULL
             AND (
                 (SEQ_IN_INDEX = 1 AND COLUMN_NAME = 'url_id') OR
                 (SEQ_IN_INDEX = 2 AND COLUMN_NAME = 'is_resolved') OR
                 (SEQ_IN_INDEX = 3 AND COLUMN_NAME = 'started_at')
             )
            THEN 0 ELSE 1 END) = 0 THEN
            'SELECT 1'
        ELSE
            'SELECT * FROM `V18_FAILED_composite_index_definition`'
    END
    FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'monitor_incidents'
      AND INDEX_NAME = 'idx_monitor_incidents_url_resolved_started'
);

PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
