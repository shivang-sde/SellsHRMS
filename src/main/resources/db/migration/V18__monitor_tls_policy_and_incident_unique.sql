
-- =====================================================
-- V18: Monitor TLS policy + unresolved incident uniqueness
-- MySQL 8.0.45 compatible, repeatable DDL
-- Existing objects are preserved.
-- =====================================================

-- 1. Add tls_policy only when missing.
SET @ddl = (
    SELECT IF(
        COUNT(*) = 0,
        'ALTER TABLE monitor_urls ADD COLUMN tls_policy VARCHAR(10) NOT NULL DEFAULT ''ENFORCE''',
        'SELECT ''tls_policy already exists; skipping'''
    )
    FROM information_schema.columns
    WHERE table_schema = DATABASE()
      AND table_name = 'monitor_urls'
      AND column_name = 'tls_policy'
);

PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;


-- 2. Add generated column only when missing.
SET @ddl = (
    SELECT IF(
        COUNT(*) = 0,
        'ALTER TABLE monitor_incidents ADD COLUMN unresolved_url_id VARCHAR(36) GENERATED ALWAYS AS (CASE WHEN is_resolved = 0 THEN url_id ELSE NULL END) VIRTUAL',
        'SELECT ''unresolved_url_id already exists; skipping'''
    )
    FROM information_schema.columns
    WHERE table_schema = DATABASE()
      AND table_name = 'monitor_incidents'
      AND column_name = 'unresolved_url_id'
);

PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;


-- 3. Create unique index only when missing.
-- Duplicate unresolved incidents will cause this statement to fail.
SET @ddl = (
    SELECT IF(
        COUNT(*) = 0,
        'CREATE UNIQUE INDEX uq_monitor_incidents_unresolved_url ON monitor_incidents (unresolved_url_id)',
        'SELECT ''uq_monitor_incidents_unresolved_url already exists; skipping'''
    )
    FROM information_schema.statistics
    WHERE table_schema = DATABASE()
      AND table_name = 'monitor_incidents'
      AND index_name = 'uq_monitor_incidents_unresolved_url'
);

PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;


-- 4. Create composite index only when missing.
SET @ddl = (
    SELECT IF(
        COUNT(*) = 0,
        'CREATE INDEX idx_monitor_incidents_url_resolved_started ON monitor_incidents (url_id, is_resolved, started_at)',
        'SELECT ''idx_monitor_incidents_url_resolved_started already exists; skipping'''
    )
    FROM information_schema.statistics
    WHERE table_schema = DATABASE()
      AND table_name = 'monitor_incidents'
      AND index_name = 'idx_monitor_incidents_url_resolved_started'
);

PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
