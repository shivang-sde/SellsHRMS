-- =====================================================
-- V18: Monitor TLS policy + unresolved incident uniqueness
-- =====================================================

ALTER TABLE monitor_urls
    ADD COLUMN tls_policy VARCHAR(10) NOT NULL DEFAULT 'ENFORCE';

ALTER TABLE monitor_incidents
    ADD COLUMN unresolved_url_id VARCHAR(36) AS (CASE WHEN is_resolved = 0 THEN url_id ELSE NULL END) STORED;

CREATE UNIQUE INDEX uq_monitor_incidents_unresolved_url
    ON monitor_incidents (unresolved_url_id);

CREATE INDEX idx_monitor_incidents_url_resolved_started
    ON monitor_incidents (url_id, is_resolved, started_at);