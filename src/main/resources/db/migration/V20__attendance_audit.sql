-- Phase 2: Attendance audit trail for manual attendance corrections.
--
-- Records editor ID, timestamp, reason, old values and new values for every
-- manual attendance edit performed by a manager or administrator.
-- Additive only: no existing tables or columns are modified.

CREATE TABLE IF NOT EXISTS `tbl_attendance_audit`
(
    `id`                  BIGINT AUTO_INCREMENT PRIMARY KEY,
    `organisation_id`     BIGINT        NOT NULL,
    `summary_id`          BIGINT        NOT NULL,
    `employee_id`         BIGINT        NOT NULL,
    `editor_id`           BIGINT        NULL,
    `editor_role`         VARCHAR(50)   NULL,
    `attendance_date`     DATE          NOT NULL,
    `old_punch_in`        DATETIME(6)   NULL,
    `old_punch_out`       DATETIME(6)   NULL,
    `old_status`          VARCHAR(30)   NULL,
    `new_punch_in`        DATETIME(6)   NULL,
    `new_punch_out`       DATETIME(6)   NULL,
    `new_status`          VARCHAR(30)   NULL,
    `reason`              VARCHAR(500)  NULL,
    `edited_at`           DATETIME(6)   NOT NULL,
    INDEX `idx_attendance_audit_summary` (`summary_id`, `edited_at`),
    INDEX `idx_attendance_audit_scope` (`organisation_id`, `employee_id`, `attendance_date`),
    CONSTRAINT `fk_attendance_audit_organisation`
        FOREIGN KEY (`organisation_id`) REFERENCES `tbl_organisation` (`id`),
    CONSTRAINT `fk_attendance_audit_summary`
        FOREIGN KEY (`summary_id`) REFERENCES `tbl_attendance_summary` (`id`),
    CONSTRAINT `fk_attendance_audit_employee`
        FOREIGN KEY (`employee_id`) REFERENCES `tbl_employee` (`id`),
    CONSTRAINT `fk_attendance_audit_editor`
        FOREIGN KEY (`editor_id`) REFERENCES `tbl_employee` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
