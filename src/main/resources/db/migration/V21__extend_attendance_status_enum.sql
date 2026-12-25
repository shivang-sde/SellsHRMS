-- Phase 5.7-C: Extend MySQL ENUM for attendance status to include WEEK_OFF_WORKED and HOLIDAY_WORKED.
-- This migration is additive: it adds missing ENUM values without removing existing ones.
-- It safely handles both installations that already have the values (no-op) and those that don't.
--
-- Risk: Low. MySQL ALTER TABLE MODIFY ENUM only adds new values; it never removes existing values
-- or converts existing data. Existing records remain unchanged.
--
-- Compatibility: MySQL 5.7+, MariaDB 10.2+.
-- The ENUM values match the Java AttendanceSummary.AttendanceStatus enum:
--   ABSENT, HALF_DAY, HOLIDAY, HOLIDAY_WORKED, ON_DUTY, ON_LEAVE, PENDING, PRESENT, SHORT_DAY, WEEK_OFF, WEEK_OFF_WORKED, WFH
--
-- Migration notes:
-- - This file follows Flyway naming convention V21__... for placement after V20.
-- - If run on a database where the ENUM already contains WEEK_OFF_WORKED and HOLIDAY_WORKED,
--   the ALTER TABLE is a no-op and succeeds immediately.
-- - If run on a database missing these values, they are added to the ENUM.
-- - No data loss or status conversion occurs; existing records keep their current values.
-- - After this migration, the application can persist WEEK_OFF_WORKED and HOLIDAY_WORKED statuses.

ALTER TABLE tbl_attendance_summary
    MODIFY status ENUM(
        'ABSENT',
        'HALF_DAY',
        'HOLIDAY',
        'HOLIDAY_WORKED',
        'ON_DUTY',
        'ON_LEAVE',
        'PENDING',
        'PRESENT',
        'SHORT_DAY',
        'WEEK_OFF',
        'WEEK_OFF_WORKED',
        'WFH'
    ) NOT NULL;