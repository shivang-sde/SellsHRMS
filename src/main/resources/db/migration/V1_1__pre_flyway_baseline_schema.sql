-- Phase 5.7-A: pre-Flyway baseline schema (base tables that existed before Flyway).
-- Why this file exists: V1 is only a baseline marker. The base tables were created
-- by Hibernate in the past, never by a migration. On an empty database V2 fails
-- because tbl_organisation does not exist. This migration creates the base tables
-- with CREATE TABLE IF NOT EXISTS, in their state before V2..V17.
-- Safety: versions below the applied baseline are ignored by Flyway, so databases
-- that already applied V1 or later ignore this file. Tables created by V2..V17 are
-- not listed here; their own migrations create them. Structure only, no data rows.
-- Source: structure dump of the local development database at Flyway V15 (2026-12-15),
-- with the effects of V4, V5, V6, V11 and V14 removed from the four tables those
-- migrations alter. No existing migration file is changed by this repair.

SET FOREIGN_KEY_CHECKS=0;
CREATE TABLE IF NOT EXISTS `SPRING_SESSION` (
  `PRIMARY_ID` char(36) NOT NULL,
  `SESSION_ID` char(36) NOT NULL,
  `CREATION_TIME` bigint NOT NULL,
  `LAST_ACCESS_TIME` bigint NOT NULL,
  `MAX_INACTIVE_INTERVAL` int NOT NULL,
  `EXPIRY_TIME` bigint NOT NULL,
  `PRINCIPAL_NAME` varchar(100) DEFAULT NULL,
  PRIMARY KEY (`PRIMARY_ID`),
  UNIQUE KEY `SPRING_SESSION_IX1` (`SESSION_ID`),
  KEY `SPRING_SESSION_IX2` (`EXPIRY_TIME`),
  KEY `SPRING_SESSION_IX3` (`PRINCIPAL_NAME`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci ROW_FORMAT=DYNAMIC;

CREATE TABLE IF NOT EXISTS `SPRING_SESSION_ATTRIBUTES` (
  `SESSION_PRIMARY_ID` char(36) NOT NULL,
  `ATTRIBUTE_NAME` varchar(100) NOT NULL,
  `ATTRIBUTE_BYTES` blob NOT NULL,
  PRIMARY KEY (`SESSION_PRIMARY_ID`,`ATTRIBUTE_NAME`),
  CONSTRAINT `SPRING_SESSION_ATTRIBUTES_ibfk_1` FOREIGN KEY (`SESSION_PRIMARY_ID`) REFERENCES `SPRING_SESSION` (`PRIMARY_ID`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci ROW_FORMAT=DYNAMIC;

CREATE TABLE IF NOT EXISTS `employee_bank` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `account_number` varchar(50) NOT NULL,
  `bank_name` varchar(150) NOT NULL,
  `branch` varchar(100) DEFAULT NULL,
  `ifsc_code` varchar(50) NOT NULL,
  `is_primary_account` bit(1) NOT NULL,
  `employee_id` bigint NOT NULL,
  `account_type` varchar(50) DEFAULT NULL,
  `upi_id` varchar(100) DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `FKcqw9ljwcy376emypvotdxuvn3` (`employee_id`),
  CONSTRAINT `FKcqw9ljwcy376emypvotdxuvn3` FOREIGN KEY (`employee_id`) REFERENCES `tbl_employee` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `employee_pay_details` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `amount` double DEFAULT NULL,
  `lop_days` int DEFAULT NULL,
  `taxable` bit(1) DEFAULT NULL,
  `employee_id` bigint DEFAULT NULL,
  `pay_run_id` bigint DEFAULT NULL,
  `component_id` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `FKjxoq58xn5e7lulourphoh040d` (`employee_id`),
  KEY `FKq069ansoew0dbbxb9tbwqc6gh` (`pay_run_id`),
  KEY `FKc93c9m8vef0bo4oq2ypm9dh1y` (`component_id`),
  CONSTRAINT `FKc93c9m8vef0bo4oq2ypm9dh1y` FOREIGN KEY (`component_id`) REFERENCES `tbl_salary_component` (`id`),
  CONSTRAINT `FKjxoq58xn5e7lulourphoh040d` FOREIGN KEY (`employee_id`) REFERENCES `tbl_employee` (`id`),
  CONSTRAINT `FKoywp5srjrosl3pnifh8v6endu` FOREIGN KEY (`pay_run_id`) REFERENCES `pay_run` (`id`),
  CONSTRAINT `FKq069ansoew0dbbxb9tbwqc6gh` FOREIGN KEY (`pay_run_id`) REFERENCES `tbl_pay_run` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `employee_salary_assignment` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `active` bit(1) DEFAULT NULL,
  `base_pay` double DEFAULT NULL,
  `effective_from` date DEFAULT NULL,
  `effective_to` date DEFAULT NULL,
  `variable_pay` double DEFAULT NULL,
  `employee_id` bigint DEFAULT NULL,
  `organisation_id` bigint DEFAULT NULL,
  `salary_structure_id` bigint DEFAULT NULL,
  `tax_slab_id` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `FK6fk25d82nghxjktrtatftgmc6` (`employee_id`),
  KEY `FKk59h54wm8xq2dl92pqlwu25u8` (`organisation_id`),
  KEY `FKcnb5dri985c18k12i27ntwncn` (`salary_structure_id`),
  KEY `FKgqqr8awibohd49ec1xxs5cl4b` (`tax_slab_id`),
  CONSTRAINT `FK6fk25d82nghxjktrtatftgmc6` FOREIGN KEY (`employee_id`) REFERENCES `tbl_employee` (`id`),
  CONSTRAINT `FKcnb5dri985c18k12i27ntwncn` FOREIGN KEY (`salary_structure_id`) REFERENCES `salary_structure` (`id`),
  CONSTRAINT `FKgqqr8awibohd49ec1xxs5cl4b` FOREIGN KEY (`tax_slab_id`) REFERENCES `income_tax_slab` (`id`),
  CONSTRAINT `FKk59h54wm8xq2dl92pqlwu25u8` FOREIGN KEY (`organisation_id`) REFERENCES `tbl_organisation` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `employee_tax_declaration` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `details_json` text,
  `fiscal_year` varchar(255) DEFAULT NULL,
  `proof_submitted` bit(1) DEFAULT NULL,
  `submitted_at` date DEFAULT NULL,
  `total_declared_amount` double DEFAULT NULL,
  `verified` bit(1) DEFAULT NULL,
  `employee_id` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `FK32hy18u5as767ykf1lnqxrcfr` (`employee_id`),
  CONSTRAINT `FK32hy18u5as767ykf1lnqxrcfr` FOREIGN KEY (`employee_id`) REFERENCES `tbl_employee` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `employee_tax_proof` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `approved_amount` double DEFAULT NULL,
  `document_url` varchar(255) DEFAULT NULL,
  `fiscal_year` varchar(255) DEFAULT NULL,
  `proof_type` varchar(255) DEFAULT NULL,
  `verified` bit(1) DEFAULT NULL,
  `employee_id` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `FKdh40vur09sp6nnyv4aaub2dh1` (`employee_id`),
  CONSTRAINT `FKdh40vur09sp6nnyv4aaub2dh1` FOREIGN KEY (`employee_id`) REFERENCES `tbl_employee` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `income_tax_slab` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `allow_tax_exemption` bit(1) DEFAULT NULL,
  `country_code` varchar(255) DEFAULT NULL,
  `effective_from` date DEFAULT NULL,
  `effective_to` date DEFAULT NULL,
  `name` varchar(255) DEFAULT NULL,
  `standard_exemption_limit` double DEFAULT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `notification_templates` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `body` tinytext NOT NULL,
  `created_at` datetime(6) DEFAULT NULL,
  `event_code` varchar(255) NOT NULL,
  `is_active` bit(1) DEFAULT NULL,
  `language` varchar(255) DEFAULT NULL,
  `org_id` bigint DEFAULT NULL,
  `subject` varchar(255) NOT NULL,
  `target_role` varchar(255) NOT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKaf62e208mm9myb86k11pym0ln` (`org_id`,`event_code`,`target_role`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `org_week_off_days` (
  `policy_id` bigint NOT NULL,
  `day` enum('FRIDAY','MONDAY','SATURDAY','SUNDAY','THURSDAY','TUESDAY','WEDNESDAY') DEFAULT NULL,
  KEY `FKq54832iubwi9nwsqnpk8r3gsf` (`policy_id`),
  CONSTRAINT `FKq54832iubwi9nwsqnpk8r3gsf` FOREIGN KEY (`policy_id`) REFERENCES `tbl_organisation_policy` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `pay_run` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `end_date` date DEFAULT NULL,
  `start_date` date DEFAULT NULL,
  `status` enum('APPROVED','CANCELLED','COMPLETED','READY') DEFAULT NULL,
  `total_deduction` double DEFAULT NULL,
  `total_gross` double DEFAULT NULL,
  `total_net` double DEFAULT NULL,
  `organisation_id` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `FKhnnvtdha2jhpc479t33rc5r3p` (`organisation_id`),
  CONSTRAINT `FKhnnvtdha2jhpc479t33rc5r3p` FOREIGN KEY (`organisation_id`) REFERENCES `tbl_organisation` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `payroll_approval` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `remarks` varchar(255) DEFAULT NULL,
  `status` enum('APPROVED','PENDING','REJECTED') DEFAULT NULL,
  `type` enum('PROOF_OF_INVESTEMENT','REIMBURSEMENT','SALARY_REVISION') DEFAULT NULL,
  `employee_id` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `FKcr5rgatkcnf8qsqw2ni65bop1` (`employee_id`),
  CONSTRAINT `FKcr5rgatkcnf8qsqw2ni65bop1` FOREIGN KEY (`employee_id`) REFERENCES `tbl_employee` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `salary_slip` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `from_date` date DEFAULT NULL,
  `gross_pay` double DEFAULT NULL,
  `lop_days` int DEFAULT NULL,
  `net_pay` double DEFAULT NULL,
  `payment_days` int DEFAULT NULL,
  `to_date` date DEFAULT NULL,
  `total_deductions` double DEFAULT NULL,
  `working_days` int DEFAULT NULL,
  `assignment_id` bigint DEFAULT NULL,
  `employee_id` bigint DEFAULT NULL,
  `pay_run_id` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `FKe36oga9qbdah7wh5orlpshk1u` (`assignment_id`),
  KEY `FKg9627ufjy7r6q1jmvwrc58lte` (`employee_id`),
  KEY `FK5rh1eljvfr059ga65m175drk0` (`pay_run_id`),
  CONSTRAINT `FK5rh1eljvfr059ga65m175drk0` FOREIGN KEY (`pay_run_id`) REFERENCES `pay_run` (`id`),
  CONSTRAINT `FKe36oga9qbdah7wh5orlpshk1u` FOREIGN KEY (`assignment_id`) REFERENCES `employee_salary_assignment` (`id`),
  CONSTRAINT `FKg9627ufjy7r6q1jmvwrc58lte` FOREIGN KEY (`employee_id`) REFERENCES `tbl_employee` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `salary_slip_component` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `amount` double DEFAULT NULL,
  `calculation_log` text,
  `component_id` bigint DEFAULT NULL,
  `salary_slip_id` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `FK4xipth8pocqgqqef97qcvn7mt` (`salary_slip_id`),
  CONSTRAINT `FK4xipth8pocqgqqef97qcvn7mt` FOREIGN KEY (`salary_slip_id`) REFERENCES `salary_slip` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `salary_structure` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `active` bit(1) DEFAULT NULL,
  `country_code` varchar(5) DEFAULT NULL,
  `description` varchar(255) DEFAULT NULL,
  `leave_encashment_rate` double DEFAULT NULL,
  `max_benefits` double DEFAULT NULL,
  `name` varchar(255) DEFAULT NULL,
  `payroll_frequency` enum('BIWEEKLY','MONTHLY','WEEKLY') DEFAULT NULL,
  `type` enum('FLEXIBLE','GENERAL','TIMESHEET') DEFAULT NULL,
  `organisation_id` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `FKpdi7y5nogoe706q1ab2l5qtr9` (`organisation_id`),
  CONSTRAINT `FKpdi7y5nogoe706q1ab2l5qtr9` FOREIGN KEY (`organisation_id`) REFERENCES `tbl_organisation` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `salary_structure_component_map` (
  `structure_id` bigint NOT NULL,
  `component_id` bigint NOT NULL,
  KEY `FKfxg2hfd68ys43cy5ekf1g552h` (`structure_id`),
  CONSTRAINT `FKfxg2hfd68ys43cy5ekf1g552h` FOREIGN KEY (`structure_id`) REFERENCES `salary_structure` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `statutory_component` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `code` varchar(255) DEFAULT NULL,
  `country_code` varchar(5) DEFAULT NULL,
  `description` varchar(255) DEFAULT NULL,
  `is_active` bit(1) DEFAULT NULL,
  `name` varchar(255) DEFAULT NULL,
  `state_code` varchar(5) DEFAULT NULL,
  `organisation_id` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `FK7kjtg6awae92xjn3i2y3g6dp0` (`organisation_id`),
  CONSTRAINT `FK7kjtg6awae92xjn3i2y3g6dp0` FOREIGN KEY (`organisation_id`) REFERENCES `tbl_organisation` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `statutory_component_mapping` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `active` bit(1) DEFAULT NULL,
  `country_code` varchar(5) DEFAULT NULL,
  `custom_rule_config` text,
  `include_in_calculation` bit(1) DEFAULT NULL,
  `override_employee_percent` double DEFAULT NULL,
  `override_employer_percent` double DEFAULT NULL,
  `state_code` varchar(5) DEFAULT NULL,
  `organisation_id` bigint NOT NULL,
  `salary_component_id` bigint NOT NULL,
  `statutory_component_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UK71eigsoypvtkk0lmv03jdc2uu` (`statutory_component_id`,`salary_component_id`,`organisation_id`),
  KEY `FK5ssd54caa074ow6kqrlfqec8d` (`organisation_id`),
  CONSTRAINT `FK5ssd54caa074ow6kqrlfqec8d` FOREIGN KEY (`organisation_id`) REFERENCES `tbl_organisation` (`id`),
  CONSTRAINT `FKig7g00wb8l66ywi0yss11bu7c` FOREIGN KEY (`statutory_component_id`) REFERENCES `statutory_component` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `statutory_rule` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `active` bit(1) DEFAULT NULL,
  `additional_config` text,
  `apply_pro_rata` bit(1) DEFAULT NULL,
  `deduction_cycle` enum('CUSTOM','HALF_YEARLY','MONTHLY','QUARTERLY','YEARLY') NOT NULL,
  `effective_from` date DEFAULT NULL,
  `effective_to` date DEFAULT NULL,
  `employee_contribution_percent` double DEFAULT NULL,
  `employer_contribution_percent` double DEFAULT NULL,
  `include_employee_cnotribution_in_ctc` bit(1) DEFAULT NULL,
  `include__employer_cnotribution_in_ctc` bit(1) DEFAULT NULL,
  `max_applicable_salary` double DEFAULT NULL,
  `min_applicable_salary` double DEFAULT NULL,
  `statutory_component_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  KEY `FKcl145direan7rtu7oa4ym0n3m` (`statutory_component_id`),
  CONSTRAINT `FKcl145direan7rtu7oa4ym0n3m` FOREIGN KEY (`statutory_component_id`) REFERENCES `statutory_component` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_asset` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `organisation_id` bigint NOT NULL,
  `asset_code` varchar(255) NOT NULL,
  `name` varchar(255) NOT NULL,
  `description` varchar(255) DEFAULT NULL,
  `purchase_date` date DEFAULT NULL,
  `cost` double DEFAULT NULL,
  `condition` varchar(20) DEFAULT NULL,
  `status` varchar(20) DEFAULT NULL,
  `category_id` bigint DEFAULT NULL,
  `vendor_id` bigint DEFAULT NULL,
  `assigned_to_id` bigint DEFAULT NULL,
  `created_at` timestamp NULL DEFAULT NULL,
  `updated_at` timestamp NULL DEFAULT NULL,
  `asset_condition` enum('DAMAGED','FAIR','GOOD','NEW') DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_asset` (`organisation_id`,`asset_code`),
  UNIQUE KEY `UKq8squ7ejh82vguq8eriv01hwh` (`organisation_id`,`asset_code`),
  KEY `fk_asset_category` (`category_id`),
  KEY `fk_asset_vendor` (`vendor_id`),
  KEY `fk_asset_employee` (`assigned_to_id`),
  CONSTRAINT `fk_asset_category` FOREIGN KEY (`category_id`) REFERENCES `tbl_asset_category` (`id`),
  CONSTRAINT `fk_asset_employee` FOREIGN KEY (`assigned_to_id`) REFERENCES `tbl_employee` (`id`),
  CONSTRAINT `fk_asset_org` FOREIGN KEY (`organisation_id`) REFERENCES `tbl_organisation` (`id`),
  CONSTRAINT `fk_asset_vendor` FOREIGN KEY (`vendor_id`) REFERENCES `tbl_vendor` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_asset_assignment` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `active_flag` bit(1) DEFAULT NULL,
  `assigned_date` date NOT NULL,
  `remarks` varchar(255) DEFAULT NULL,
  `return_date` date DEFAULT NULL,
  `asset_id` bigint NOT NULL,
  `employee_id` bigint NOT NULL,
  `organisation_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  KEY `FK287xwi2tfbp77srpulpq9ob7g` (`employee_id`),
  KEY `FKd5dihlbvcnd0nuj5mk70xvx63` (`organisation_id`),
  KEY `FKkdqwrmsac5u73fo6iva74s0c8` (`asset_id`),
  CONSTRAINT `FK287xwi2tfbp77srpulpq9ob7g` FOREIGN KEY (`employee_id`) REFERENCES `tbl_employee` (`id`),
  CONSTRAINT `FKd5dihlbvcnd0nuj5mk70xvx63` FOREIGN KEY (`organisation_id`) REFERENCES `tbl_organisation` (`id`),
  CONSTRAINT `FKkdqwrmsac5u73fo6iva74s0c8` FOREIGN KEY (`asset_id`) REFERENCES `tbl_asset` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_asset_category` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `description` varchar(255) DEFAULT NULL,
  `is_active` bit(1) DEFAULT NULL,
  `name` varchar(255) NOT NULL,
  `organisation_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UK47q8sqtd4mqfftpefjl3iwm1j` (`organisation_id`,`name`),
  CONSTRAINT `FK8qhhdvfrxnvd3e2n1hetovw32` FOREIGN KEY (`organisation_id`) REFERENCES `tbl_organisation` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_asset_maintenance_log` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `cost` double DEFAULT NULL,
  `description` varchar(255) DEFAULT NULL,
  `maintenance_date` date NOT NULL,
  `performed_by` varchar(255) DEFAULT NULL,
  `asset_id` bigint NOT NULL,
  `organisation_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  KEY `FK2kxlxuj1nnydobwpk0q2eul7u` (`organisation_id`),
  KEY `FKke6j2jsdppx78tpxy41v9d6oq` (`asset_id`),
  CONSTRAINT `FK2kxlxuj1nnydobwpk0q2eul7u` FOREIGN KEY (`organisation_id`) REFERENCES `tbl_organisation` (`id`),
  CONSTRAINT `FKke6j2jsdppx78tpxy41v9d6oq` FOREIGN KEY (`asset_id`) REFERENCES `tbl_asset` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_attendance_summary` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `attendance_date` date NOT NULL,
  `created_at` datetime(6) NOT NULL,
  `effective_punch_in` datetime(6) DEFAULT NULL,
  `effective_punch_out` datetime(6) DEFAULT NULL,
  `is_early_out` bit(1) DEFAULT NULL,
  `is_late` bit(1) DEFAULT NULL,
  `remarks` varchar(500) DEFAULT NULL,
  `source` enum('AUTO_SYSTEM','BIOMETRIC','LEAVE_SYSTEM','MANUAL_HR','PUNCH_SYSTEM','REGULARIZATION') DEFAULT NULL,
  `status` enum('ABSENT','HALF_DAY','HOLIDAY','HOLIDAY_WORKED','ON_DUTY','ON_LEAVE','PENDING','PRESENT','SHORT_DAY','WEEK_OFF','WEEK_OFF_WORKED','WFH') NOT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  `work_hours` double DEFAULT NULL,
  `employee_id` bigint NOT NULL,
  `organisation_id` bigint NOT NULL,
  `punch_record_id` bigint DEFAULT NULL,
  `overtime_hours` double DEFAULT NULL,
  `leave_id` bigint DEFAULT NULL,
  `updated_by` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_emp_date` (`employee_id`,`attendance_date`),
  UNIQUE KEY `UK4q5xrjv5lv29cw2l6unauoj4s` (`employee_id`,`attendance_date`),
  UNIQUE KEY `UKdp9gjlwsje8o0cwp2pbefmc2v` (`punch_record_id`),
  KEY `idx_org_date` (`organisation_id`,`attendance_date`),
  KEY `idx_emp_date` (`employee_id`,`attendance_date`),
  KEY `idx_org_date_status` (`organisation_id`,`attendance_date`,`status`),
  KEY `FKa9i6djadx30jjpxrtvfmbu1h3` (`leave_id`),
  CONSTRAINT `fk_attendance_summary_punch_record` FOREIGN KEY (`punch_record_id`) REFERENCES `tbl_punch_in_out` (`id`) ON DELETE SET NULL,
  CONSTRAINT `FKa9i6djadx30jjpxrtvfmbu1h3` FOREIGN KEY (`leave_id`) REFERENCES `tbl_leave` (`id`),
  CONSTRAINT `FKb20erafy69862gpww2vqkam98` FOREIGN KEY (`employee_id`) REFERENCES `tbl_employee` (`id`),
  CONSTRAINT `FKc9d1xr5l1hkox91cp4ch3v2lg` FOREIGN KEY (`organisation_id`) REFERENCES `tbl_organisation` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_department` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `description` varchar(255) DEFAULT NULL,
  `name` varchar(255) DEFAULT NULL,
  `organisation_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  KEY `FK6998rq19xkbpimv7ejv0t490g` (`organisation_id`),
  CONSTRAINT `FK6998rq19xkbpimv7ejv0t490g` FOREIGN KEY (`organisation_id`) REFERENCES `tbl_organisation` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_designation` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `description` varchar(255) DEFAULT NULL,
  `title` varchar(255) DEFAULT NULL,
  `organisation_id` bigint NOT NULL,
  `department_id` bigint NOT NULL,
  `role_id` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKgervxb69nvibvbk4xjne9xby5` (`organisation_id`,`department_id`,`title`),
  UNIQUE KEY `UKfxokr2ounb7y40x30gqku00j0` (`role_id`),
  KEY `FKback3w5mkv7f62bf5blvsjyn1` (`department_id`),
  CONSTRAINT `FKback3w5mkv7f62bf5blvsjyn1` FOREIGN KEY (`department_id`) REFERENCES `tbl_department` (`id`),
  CONSTRAINT `FKqxayuyrcqjc18u17s1btgq9s5` FOREIGN KEY (`role_id`) REFERENCES `tbl_role` (`id`),
  CONSTRAINT `FKshd2n93c2gcajxx9mksqa6pc4` FOREIGN KEY (`organisation_id`) REFERENCES `tbl_organisation` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_device` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `api_key` varchar(255) NOT NULL,
  `created_at` datetime(6) DEFAULT NULL,
  `device_code` varchar(255) NOT NULL,
  `name` varchar(255) NOT NULL,
  `status` enum('ACTIVE','INACTIVE') DEFAULT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  `organisation_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKnx33wbjt0hnjduv33i0bj93ax` (`organisation_id`,`device_code`),
  UNIQUE KEY `UK9l2uyy5k0kn6hijkgl3jn2v19` (`api_key`),
  CONSTRAINT `FKabr8xqmut2mf0l1o9uu02snd2` FOREIGN KEY (`organisation_id`) REFERENCES `tbl_organisation` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_employee` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `address` varchar(255) DEFAULT NULL,
  `city` varchar(255) DEFAULT NULL,
  `country` varchar(255) DEFAULT NULL,
  `date_of_exit` date DEFAULT NULL,
  `date_of_joining` date DEFAULT NULL,
  `dob` date DEFAULT NULL,
  `email` varchar(255) DEFAULT NULL,
  `employee_code` varchar(255) DEFAULT NULL,
  `employment_type` enum('CONSULTANT','CONTRACT','FULLTIME','INTERN','PARTTIME') NOT NULL,
  `first_name` varchar(255) NOT NULL,
  `gender` enum('MALE','FEMALE','OTHER') DEFAULT NULL,
  `last_name` varchar(255) DEFAULT NULL,
  `phone` varchar(255) DEFAULT NULL,
  `pincode` varchar(255) DEFAULT NULL,
  `salary` double DEFAULT NULL,
  `state` varchar(255) DEFAULT NULL,
  `status` enum('ACTIVE','EXIT','INACTIVE','SUSPENDED','TERMINATED') NOT NULL,
  `department_id` bigint DEFAULT NULL,
  `designation_id` bigint DEFAULT NULL,
  `manager_id` bigint DEFAULT NULL,
  `organisation_id` bigint NOT NULL,
  `reporting_to_id` bigint DEFAULT NULL,
  `alternate_phone` varchar(255) DEFAULT NULL,
  `biometric_id` varchar(255) DEFAULT NULL,
  `deleted` bit(1) NOT NULL,
  `father_name` varchar(255) DEFAULT NULL,
  `local_city` varchar(255) DEFAULT NULL,
  `local_country` varchar(255) DEFAULT NULL,
  `local_line1` varchar(255) DEFAULT NULL,
  `local_line2` varchar(255) DEFAULT NULL,
  `local_pincode` varchar(255) DEFAULT NULL,
  `local_state` varchar(255) DEFAULT NULL,
  `marital_status` varchar(255) DEFAULT NULL,
  `nationality` varchar(255) DEFAULT NULL,
  `perm_city` varchar(255) DEFAULT NULL,
  `perm_country` varchar(255) DEFAULT NULL,
  `perm_line1` varchar(255) DEFAULT NULL,
  `perm_line2` varchar(255) DEFAULT NULL,
  `perm_pincode` varchar(255) DEFAULT NULL,
  `perm_state` varchar(255) DEFAULT NULL,
  `personal_email` varchar(255) DEFAULT NULL,
  `photo_url` varchar(255) DEFAULT NULL,
  `reference_name` varchar(255) DEFAULT NULL,
  `reference_phone` varchar(255) DEFAULT NULL,
  `role_id` bigint DEFAULT NULL,
  `confirmation_date` date DEFAULT NULL,
  `notice_period_days` int DEFAULT NULL,
  `probation_end_date` date DEFAULT NULL,
  `service_stage` enum('CONFIRMED','LEAVE_WITHOUT_PAY','NOTICE','PROBATION','RETIRED','SABBATICAL') DEFAULT NULL,
  `aadhar_number` varchar(255) DEFAULT NULL,
  `pan_number` varchar(255) DEFAULT NULL,
  `uan_number` varchar(255) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKg5tdivpg5bskiig58b78kfqcx` (`employee_code`),
  UNIQUE KEY `UKrjtb5g28wrr66e1ahum8doax6` (`organisation_id`,`employee_code`),
  KEY `FK3pmbcgcmamn6ygeovd89vtf08` (`manager_id`),
  KEY `FK7554wiwkwuql4xrm37fklk1tx` (`reporting_to_id`),
  KEY `fk_employee_department` (`department_id`),
  KEY `fk_employee_designation` (`designation_id`),
  KEY `fk_employee_role` (`role_id`),
  CONSTRAINT `FK3pmbcgcmamn6ygeovd89vtf08` FOREIGN KEY (`manager_id`) REFERENCES `tbl_employee` (`id`),
  CONSTRAINT `FK7554wiwkwuql4xrm37fklk1tx` FOREIGN KEY (`reporting_to_id`) REFERENCES `tbl_employee` (`id`),
  CONSTRAINT `fk_employee_department` FOREIGN KEY (`department_id`) REFERENCES `tbl_department` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_employee_designation` FOREIGN KEY (`designation_id`) REFERENCES `tbl_designation` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_employee_role` FOREIGN KEY (`role_id`) REFERENCES `tbl_role` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `FKl3gotmdj4q5ns5we62h71usr7` FOREIGN KEY (`designation_id`) REFERENCES `tbl_designation` (`id`),
  CONSTRAINT `FKmo14y0mdtshv27qv7nnm6v4dg` FOREIGN KEY (`department_id`) REFERENCES `tbl_department` (`id`),
  CONSTRAINT `FKptw3st7ux2ihrsw2vq1hucedp` FOREIGN KEY (`role_id`) REFERENCES `tbl_role` (`id`),
  CONSTRAINT `FKstro9r6bfe5qhvpnt5vrtaanc` FOREIGN KEY (`organisation_id`) REFERENCES `tbl_organisation` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_employee_document` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `document_type` varchar(50) NOT NULL,
  `external_url` varchar(1024) DEFAULT NULL,
  `file_url` varchar(1024) DEFAULT NULL,
  `uploaded_at` datetime(6) DEFAULT NULL,
  `verified` bit(1) DEFAULT NULL,
  `employee_id` bigint NOT NULL,
  `content_type` varchar(128) DEFAULT NULL,
  `original_filename` varchar(512) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UK72m4p2a8jlbr5rkddwgnfpf5s` (`employee_id`,`document_type`),
  CONSTRAINT `FK71m5kw04drhn3j55aakkheu2f` FOREIGN KEY (`employee_id`) REFERENCES `tbl_employee` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_employee_leave_balance` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `accrued` double DEFAULT NULL,
  `availed` double DEFAULT NULL,
  `carried_forward` double DEFAULT NULL,
  `closing_balance` double DEFAULT NULL,
  `encashed` double DEFAULT NULL,
  `financial_year` varchar(20) DEFAULT NULL,
  `opening_balance` double DEFAULT NULL,
  `employee_id` bigint DEFAULT NULL,
  `leave_type_id` bigint DEFAULT NULL,
  `balance_status` enum('ACTIVE','ARCHIVED','LOCKED') DEFAULT NULL,
  `last_updated_on` datetime(6) DEFAULT NULL,
  `organisation_id` bigint DEFAULT NULL,
  `leave_year` varchar(20) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKn8asrkfaa2q3ay4j914g4wk94` (`employee_id`,`leave_type_id`,`financial_year`),
  UNIQUE KEY `UK6x8fjwktr600s06ner6wbpnum` (`employee_id`,`leave_type_id`,`leave_year`),
  KEY `FK7hm7phe7wtvxv22pkke27svp1` (`leave_type_id`),
  KEY `FK34hrgonrkoc9jiktnslk4yuyr` (`organisation_id`),
  CONSTRAINT `FK34hrgonrkoc9jiktnslk4yuyr` FOREIGN KEY (`organisation_id`) REFERENCES `tbl_organisation` (`id`),
  CONSTRAINT `FK7hm7phe7wtvxv22pkke27svp1` FOREIGN KEY (`leave_type_id`) REFERENCES `tbl_leave_type` (`id`),
  CONSTRAINT `FKaqbsdhd6n1lbcoefei2xoj4kw` FOREIGN KEY (`employee_id`) REFERENCES `tbl_employee` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_employee_leave_balance_seq` (
  `next_val` bigint DEFAULT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_employee_salary_assignment` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `active` bit(1) DEFAULT NULL,
  `base_pay` double DEFAULT NULL,
  `effective_from` date DEFAULT NULL,
  `effective_to` date DEFAULT NULL,
  `variable_pay` double DEFAULT NULL,
  `employee_id` bigint DEFAULT NULL,
  `organisation_id` bigint DEFAULT NULL,
  `salary_structure_id` bigint DEFAULT NULL,
  `tax_slab_id` bigint DEFAULT NULL,
  `remarks` varchar(255) DEFAULT NULL,
  `income_tax_slab_id` bigint DEFAULT NULL,
  `annual_ctc` double DEFAULT NULL,
  `monthly_gross_target` double DEFAULT NULL,
  `monthly_net_target` double DEFAULT NULL,
  `target_breakdown_json` text,
  PRIMARY KEY (`id`),
  KEY `FKfbxsy6oxb9hc6ull8fwtnwvol` (`employee_id`),
  KEY `FKnbfkh5ro3btlpgsil57v2jasd` (`organisation_id`),
  KEY `FKb5joh4jxr4ivr1e8y83hrkmjr` (`salary_structure_id`),
  KEY `FK4lj1vurbqyeg9uye0e4rlkxf3` (`tax_slab_id`),
  KEY `FKk5i0cch9mvp7a1b3l43xa9wcg` (`income_tax_slab_id`),
  CONSTRAINT `FK4lj1vurbqyeg9uye0e4rlkxf3` FOREIGN KEY (`tax_slab_id`) REFERENCES `tbl_income_tax_slab` (`id`),
  CONSTRAINT `FKb5joh4jxr4ivr1e8y83hrkmjr` FOREIGN KEY (`salary_structure_id`) REFERENCES `tbl_salary_structure` (`id`),
  CONSTRAINT `FKfbxsy6oxb9hc6ull8fwtnwvol` FOREIGN KEY (`employee_id`) REFERENCES `tbl_employee` (`id`),
  CONSTRAINT `FKk5i0cch9mvp7a1b3l43xa9wcg` FOREIGN KEY (`income_tax_slab_id`) REFERENCES `tbl_income_tax_slab` (`id`),
  CONSTRAINT `FKnbfkh5ro3btlpgsil57v2jasd` FOREIGN KEY (`organisation_id`) REFERENCES `tbl_organisation` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_employee_salary_detail` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `amount` double DEFAULT NULL,
  `effective_from` date DEFAULT NULL,
  `effective_to` date DEFAULT NULL,
  `component_id` bigint DEFAULT NULL,
  `employee_id` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `FKmne7lacciean4fs7h9hmloxg1` (`component_id`),
  KEY `FK8iq7abekupl9pd157ik68lcgi` (`employee_id`),
  CONSTRAINT `FK8iq7abekupl9pd157ik68lcgi` FOREIGN KEY (`employee_id`) REFERENCES `tbl_employee` (`id`),
  CONSTRAINT `FKmne7lacciean4fs7h9hmloxg1` FOREIGN KEY (`component_id`) REFERENCES `tbl_salary_component` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_employee_shift` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `effective_from` date DEFAULT NULL,
  `effective_to` date DEFAULT NULL,
  `mode` enum('AUTOMATIC','MANUAL') DEFAULT NULL,
  `employee_id` bigint DEFAULT NULL,
  `shift_id` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `FKakf04tplykenwugu2wmg0sn4f` (`employee_id`),
  KEY `FKb3wq6nffhstdkbpgvisb38gnq` (`shift_id`),
  CONSTRAINT `FKakf04tplykenwugu2wmg0sn4f` FOREIGN KEY (`employee_id`) REFERENCES `tbl_employee` (`id`),
  CONSTRAINT `FKb3wq6nffhstdkbpgvisb38gnq` FOREIGN KEY (`shift_id`) REFERENCES `tbl_shift` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_employee_tax_declaration` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `details_json` text,
  `fiscal_year` varchar(255) DEFAULT NULL,
  `proof_submitted` bit(1) DEFAULT NULL,
  `submitted_at` date DEFAULT NULL,
  `total_declared_amount` double DEFAULT NULL,
  `verified` bit(1) DEFAULT NULL,
  `employee_id` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `FKbedk4fbf39qvhsbp4mild3lvs` (`employee_id`),
  CONSTRAINT `FKbedk4fbf39qvhsbp4mild3lvs` FOREIGN KEY (`employee_id`) REFERENCES `tbl_employee` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_employee_tax_proof` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `approved_amount` double DEFAULT NULL,
  `document_url` varchar(255) DEFAULT NULL,
  `fiscal_year` varchar(255) DEFAULT NULL,
  `proof_type` varchar(255) DEFAULT NULL,
  `verified` bit(1) DEFAULT NULL,
  `employee_id` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `FKewc1avrh93nxrg733h5d7v77k` (`employee_id`),
  CONSTRAINT `FKewc1avrh93nxrg733h5d7v77k` FOREIGN KEY (`employee_id`) REFERENCES `tbl_employee` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_epic` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `description` varchar(1000) DEFAULT NULL,
  `name` varchar(200) NOT NULL,
  `status` enum('CANCELLED','COMPLETED','IN_PROGRESS','PLANNING') DEFAULT NULL,
  `project_id` bigint NOT NULL,
  `organisation_id` bigint DEFAULT NULL,
  `is_active` bit(1) NOT NULL,
  PRIMARY KEY (`id`),
  KEY `FK33oo190xx5he1cvhog8ejtflu` (`project_id`),
  KEY `FKkmww7q6bjo2d1vxftj8tmufk1` (`organisation_id`),
  CONSTRAINT `FK33oo190xx5he1cvhog8ejtflu` FOREIGN KEY (`project_id`) REFERENCES `tbl_project` (`id`),
  CONSTRAINT `FKkmww7q6bjo2d1vxftj8tmufk1` FOREIGN KEY (`organisation_id`) REFERENCES `tbl_organisation` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_hiring_candidate` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) DEFAULT NULL,
  `current_stage` enum('APPLIED','HIRED','HR_ROUND','INTERVIEW','OFFER','PHONE_SCREEN','REJECTED','SCREENING','TECHNICAL_ROUND','WITHDRAWN') DEFAULT NULL,
  `email` varchar(200) NOT NULL,
  `first_name` varchar(100) NOT NULL,
  `last_name` varchar(100) NOT NULL,
  `linked_in_url` varchar(300) DEFAULT NULL,
  `notes` text,
  `phone` varchar(20) DEFAULT NULL,
  `resume_url` varchar(500) DEFAULT NULL,
  `source` enum('DIRECT','LINKEDIN','NAUKRI','REFERRAL','WEBSITE') DEFAULT NULL,
  `status` enum('ACTIVE','HIRED','REJECTED','WITHDRAWN') NOT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  `organisation_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_cand_org_email` (`organisation_id`,`email`),
  KEY `idx_cand_org_email` (`organisation_id`,`email`),
  KEY `idx_cand_org_status` (`organisation_id`,`status`),
  CONSTRAINT `FK7ddeahfqajal8rk8gqerjhbyf` FOREIGN KEY (`organisation_id`) REFERENCES `tbl_organisation` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_hiring_candidate_application` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `applied_at` datetime(6) DEFAULT NULL,
  `external_app_id` varchar(200) DEFAULT NULL,
  `external_job_id` varchar(200) DEFAULT NULL,
  `raw_payload` text,
  `source` enum('DIRECT','LINKEDIN','NAUKRI','REFERRAL','WEBSITE') DEFAULT NULL,
  `candidate_id` bigint NOT NULL,
  `job_id` bigint NOT NULL,
  `organisation_id` bigint NOT NULL,
  `current_stage` enum('APPLIED','HIRED','HR_ROUND','INTERVIEW','OFFER','PHONE_SCREEN','REJECTED','SCREENING','TECHNICAL_ROUND','WITHDRAWN') DEFAULT NULL,
  `status` enum('ACTIVE','HIRED','REJECTED','WITHDRAWN') NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_cand_app_cand_job` (`candidate_id`,`job_id`),
  KEY `idx_cand_app_job_org` (`job_id`,`organisation_id`),
  KEY `FK5dwoa5c1pfptfdcpqnlo6xmn` (`organisation_id`),
  CONSTRAINT `FK1hxbgcutym2gql71jwkpt807y` FOREIGN KEY (`candidate_id`) REFERENCES `tbl_hiring_candidate` (`id`),
  CONSTRAINT `FK5dwoa5c1pfptfdcpqnlo6xmn` FOREIGN KEY (`organisation_id`) REFERENCES `tbl_organisation` (`id`),
  CONSTRAINT `FKjqmnpc2wb50425xlgoegyfguo` FOREIGN KEY (`job_id`) REFERENCES `tbl_hiring_job` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_hiring_candidate_stage_history` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `changed_at` datetime(6) DEFAULT NULL,
  `from_stage` enum('APPLIED','HIRED','HR_ROUND','INTERVIEW','OFFER','PHONE_SCREEN','REJECTED','SCREENING','TECHNICAL_ROUND','WITHDRAWN') DEFAULT NULL,
  `remarks` text,
  `to_stage` enum('APPLIED','HIRED','HR_ROUND','INTERVIEW','OFFER','PHONE_SCREEN','REJECTED','SCREENING','TECHNICAL_ROUND','WITHDRAWN') NOT NULL,
  `actor_user_id` bigint DEFAULT NULL,
  `candidate_id` bigint NOT NULL,
  `job_id` bigint DEFAULT NULL,
  `application_id` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_stage_hist_cand` (`candidate_id`),
  KEY `idx_stage_hist_job` (`job_id`),
  KEY `FK6gkdt59ifhov9tlkixvc5xfkk` (`actor_user_id`),
  KEY `FKbf1o0to98ogpa5pjars8mq9iy` (`application_id`),
  CONSTRAINT `FK6gkdt59ifhov9tlkixvc5xfkk` FOREIGN KEY (`actor_user_id`) REFERENCES `tbl_user` (`id`),
  CONSTRAINT `FK9kbp8f9p2adraqs4gxl6hvvtv` FOREIGN KEY (`job_id`) REFERENCES `tbl_hiring_job` (`id`),
  CONSTRAINT `FKbf1o0to98ogpa5pjars8mq9iy` FOREIGN KEY (`application_id`) REFERENCES `tbl_hiring_candidate_application` (`id`),
  CONSTRAINT `FKt9mrfeje6k8b1x298r66mmngl` FOREIGN KEY (`candidate_id`) REFERENCES `tbl_hiring_candidate` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_hiring_integration_config` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `api_key` varchar(500) DEFAULT NULL,
  `api_secret` varchar(500) DEFAULT NULL,
  `created_at` datetime(6) DEFAULT NULL,
  `is_active` bit(1) DEFAULT NULL,
  `last_sync_at` datetime(6) DEFAULT NULL,
  `provider` enum('LINKEDIN','NAUKRI') NOT NULL,
  `webhook_secret` varchar(500) DEFAULT NULL,
  `organisation_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_integ_config_org_provider` (`organisation_id`,`provider`),
  CONSTRAINT `FKdtsq4kn9ayghkbsvrqyx4nggh` FOREIGN KEY (`organisation_id`) REFERENCES `tbl_organisation` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_hiring_integration_log` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `action` enum('FETCH_APPLICATIONS','POST_JOB','WEBHOOK_RECEIVED') NOT NULL,
  `created_at` datetime(6) DEFAULT NULL,
  `error_message` text,
  `external_id` varchar(200) DEFAULT NULL,
  `provider` enum('LINKEDIN','NAUKRI') NOT NULL,
  `request_payload` text,
  `response_payload` text,
  `retry_count` int DEFAULT NULL,
  `status` enum('FAILED','RETRYING','SUCCESS') NOT NULL,
  `organisation_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_integ_log_org` (`organisation_id`),
  KEY `idx_integ_log_provider` (`provider`),
  CONSTRAINT `FKrxoaaln7x68dt6il31l6qitf` FOREIGN KEY (`organisation_id`) REFERENCES `tbl_organisation` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_hiring_interview` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) DEFAULT NULL,
  `duration_minutes` int DEFAULT NULL,
  `interview_type` enum('IN_PERSON','PANEL','PHONE','VIDEO') DEFAULT NULL,
  `location_or_link` varchar(500) DEFAULT NULL,
  `notes` text,
  `scheduled_at` datetime(6) NOT NULL,
  `status` enum('CANCELLED','COMPLETED','NO_SHOW','SCHEDULED') NOT NULL,
  `candidate_id` bigint NOT NULL,
  `job_id` bigint NOT NULL,
  `organisation_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_interview_cand_job` (`candidate_id`,`job_id`),
  KEY `idx_interview_org` (`organisation_id`),
  KEY `FKgoobx65px3ehr9aqw81rkiux5` (`job_id`),
  CONSTRAINT `FK20v5q96qcudeaijkk9fl6u7my` FOREIGN KEY (`organisation_id`) REFERENCES `tbl_organisation` (`id`),
  CONSTRAINT `FK60asgrjd3n4wkh3k7fkrxbb1q` FOREIGN KEY (`candidate_id`) REFERENCES `tbl_hiring_candidate` (`id`),
  CONSTRAINT `FKgoobx65px3ehr9aqw81rkiux5` FOREIGN KEY (`job_id`) REFERENCES `tbl_hiring_job` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_hiring_interview_feedback` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `comments` text,
  `rating` int NOT NULL,
  `recommendation` enum('HIRE','NEUTRAL','NO_HIRE','STRONG_HIRE','STRONG_NO_HIRE') NOT NULL,
  `strengths` text,
  `submitted_at` datetime(6) DEFAULT NULL,
  `weaknesses` text,
  `interview_id` bigint NOT NULL,
  `interviewer_user_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_feedback_interview` (`interview_id`),
  KEY `FKl8k7ypwc8tn9glh0ioa5s7a16` (`interviewer_user_id`),
  CONSTRAINT `FKl8k7ypwc8tn9glh0ioa5s7a16` FOREIGN KEY (`interviewer_user_id`) REFERENCES `tbl_user` (`id`),
  CONSTRAINT `FKlt5i6e8xwjec9y8396c8f0q8q` FOREIGN KEY (`interview_id`) REFERENCES `tbl_hiring_interview` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_hiring_job` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `closing_date` date DEFAULT NULL,
  `created_at` datetime(6) DEFAULT NULL,
  `currency` varchar(3) DEFAULT NULL,
  `department` varchar(100) DEFAULT NULL,
  `description` text,
  `designation` varchar(100) DEFAULT NULL,
  `employment_type` enum('CONTRACT','FULL_TIME','INTERN','PART_TIME') DEFAULT NULL,
  `experience_max` int DEFAULT NULL,
  `experience_min` int DEFAULT NULL,
  `location` varchar(200) DEFAULT NULL,
  `published_at` datetime(6) DEFAULT NULL,
  `salary_max` decimal(12,2) DEFAULT NULL,
  `salary_min` decimal(12,2) DEFAULT NULL,
  `skills` text,
  `status` enum('CANCELLED','CLOSED','DRAFT','ON_HOLD','OPEN') NOT NULL,
  `title` varchar(200) NOT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  `created_by` bigint DEFAULT NULL,
  `organisation_id` bigint NOT NULL,
  `application_deadline` date DEFAULT NULL,
  `external_job_id` varchar(200) DEFAULT NULL,
  `external_url` varchar(500) DEFAULT NULL,
  `source_platform` enum('INDEED','INTERNAL','LINKEDIN','MONSTER','NAUKRI','OTHER') DEFAULT NULL,
  `vacancies` int DEFAULT NULL,
  `benefits` text,
  `industry` varchar(100) DEFAULT NULL,
  `job_category` varchar(100) DEFAULT NULL,
  `remote_type` varchar(50) DEFAULT NULL,
  `requirements` text,
  `responsibilities` text,
  PRIMARY KEY (`id`),
  KEY `idx_job_org_status` (`organisation_id`,`status`),
  KEY `idx_job_org_id` (`organisation_id`,`id`),
  KEY `FKfqwjf0uo7s88oml9y2ev8qe9d` (`created_by`),
  CONSTRAINT `FKargpws08uv26246rps4ce60j7` FOREIGN KEY (`organisation_id`) REFERENCES `tbl_organisation` (`id`),
  CONSTRAINT `FKfqwjf0uo7s88oml9y2ev8qe9d` FOREIGN KEY (`created_by`) REFERENCES `tbl_user` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_hiring_offer_letter` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) DEFAULT NULL,
  `currency` varchar(3) DEFAULT NULL,
  `expiry_date` date DEFAULT NULL,
  `joining_date` date DEFAULT NULL,
  `pdf_url` varchar(500) DEFAULT NULL,
  `responded_at` datetime(6) DEFAULT NULL,
  `salary` decimal(12,2) DEFAULT NULL,
  `sent_at` datetime(6) DEFAULT NULL,
  `status` enum('ACCEPTED','DRAFT','EXPIRED','REJECTED','REVOKED','SENT') NOT NULL,
  `template_ref` varchar(200) DEFAULT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  `candidate_id` bigint NOT NULL,
  `generated_by` bigint DEFAULT NULL,
  `job_id` bigint NOT NULL,
  `organisation_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_offer_org` (`organisation_id`),
  KEY `idx_offer_cand` (`candidate_id`),
  KEY `FKp7m9f9mkmuobnv57g30hnu64` (`generated_by`),
  KEY `FKqipifm9gr5eq7jf1yhtog7mv4` (`job_id`),
  CONSTRAINT `FK7wh72f3h31c9ruojn4b92y0p7` FOREIGN KEY (`organisation_id`) REFERENCES `tbl_organisation` (`id`),
  CONSTRAINT `FKm2ak3l1hchm3ot8w0kn919v10` FOREIGN KEY (`candidate_id`) REFERENCES `tbl_hiring_candidate` (`id`),
  CONSTRAINT `FKp7m9f9mkmuobnv57g30hnu64` FOREIGN KEY (`generated_by`) REFERENCES `tbl_user` (`id`),
  CONSTRAINT `FKqipifm9gr5eq7jf1yhtog7mv4` FOREIGN KEY (`job_id`) REFERENCES `tbl_hiring_job` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_holiday` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `description` varchar(500) DEFAULT NULL,
  `holiday_date` date NOT NULL,
  `holiday_name` varchar(100) NOT NULL,
  `holiday_type` enum('COMPANY_SPECIFIC','OPTIONAL','PUBLIC') DEFAULT NULL,
  `is_mandatory` bit(1) DEFAULT NULL,
  `organisation_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UK34huso82ujsgrpwfh3gc0npra` (`organisation_id`,`holiday_date`,`holiday_name`),
  KEY `idx_org_date` (`organisation_id`,`holiday_date`),
  CONSTRAINT `FKq3w2pk45hbtc2tvqj7j75rex4` FOREIGN KEY (`organisation_id`) REFERENCES `tbl_organisation` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_income_tax_rule` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `condition` text,
  `deduction_percent` double DEFAULT NULL,
  `max_income` double DEFAULT NULL,
  `min_income` double DEFAULT NULL,
  `tax_salb_id` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `FKp8jp0cc1hhqyx7c4dg7j4orrs` (`tax_salb_id`),
  CONSTRAINT `FKp8jp0cc1hhqyx7c4dg7j4orrs` FOREIGN KEY (`tax_salb_id`) REFERENCES `tbl_income_tax_slab` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_income_tax_slab` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `allow_tax_exemption` bit(1) DEFAULT NULL,
  `country_code` varchar(255) DEFAULT NULL,
  `effective_from` date DEFAULT NULL,
  `effective_to` date DEFAULT NULL,
  `name` varchar(255) DEFAULT NULL,
  `standard_exemption_limit` double DEFAULT NULL,
  `organisation_id` bigint DEFAULT NULL,
  `is_active` bit(1) NOT NULL,
  PRIMARY KEY (`id`),
  KEY `FKegl2n6x5ody0bnw6q7sly8923` (`organisation_id`),
  CONSTRAINT `FKegl2n6x5ody0bnw6q7sly8923` FOREIGN KEY (`organisation_id`) REFERENCES `tbl_organisation` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_kb_subject` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) DEFAULT NULL,
  `description` varchar(1000) DEFAULT NULL,
  `title` varchar(255) DEFAULT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  `organisation_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  KEY `FKbr7ea2edwb0ny0atggt7ot38t` (`organisation_id`),
  CONSTRAINT `FKbr7ea2edwb0ny0atggt7ot38t` FOREIGN KEY (`organisation_id`) REFERENCES `tbl_organisation` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_kb_topic` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `attachment_url` varchar(255) DEFAULT NULL,
  `content` varchar(5000) DEFAULT NULL,
  `created_at` datetime(6) DEFAULT NULL,
  `is_active` bit(1) DEFAULT NULL,
  `title` varchar(255) DEFAULT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  `subject_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  KEY `FKkuwt7yoq2nq2948vc7xbxy6s3` (`subject_id`),
  CONSTRAINT `FKkuwt7yoq2nq2948vc7xbxy6s3` FOREIGN KEY (`subject_id`) REFERENCES `tbl_kb_subject` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_leave` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `end_date` date DEFAULT NULL,
  `leave_status` enum('APPROVE','CANCELED','PENDING','REJECTED') DEFAULT NULL,
  `reason` varchar(255) DEFAULT NULL,
  `start_date` date DEFAULT NULL,
  `total_days` int DEFAULT NULL,
  `approved_by` bigint DEFAULT NULL,
  `employee_id` bigint NOT NULL,
  `leave_type_id` bigint NOT NULL,
  `organisation_id` bigint NOT NULL,
  `applied_on` date DEFAULT NULL,
  `approved_on` date DEFAULT NULL,
  `approver_remarks` varchar(255) DEFAULT NULL,
  `financial_year` varchar(20) DEFAULT NULL,
  `is_encashment` bit(1) DEFAULT NULL,
  `leave_days` double DEFAULT NULL,
  `end_day_breakdown` tinyint DEFAULT NULL,
  `source` enum('EMPLOYEE_APPLY','HR_MANUAL','SYSTEM_AUTO') DEFAULT NULL,
  `start_day_breakdown` tinyint DEFAULT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  `attendance_summary_id` bigint DEFAULT NULL,
  `created_at` datetime(6) NOT NULL,
  `leave_year` varchar(20) DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `FKjgg6hfvjwq665irlq1a0v74tq` (`leave_type_id`),
  KEY `FKdv5gjbhfnprgn9cg2i88i5ev5` (`organisation_id`),
  KEY `FKjnys4frm0d33o8dh2c7ijleb1` (`attendance_summary_id`),
  KEY `FK688koel4gvlsueqa70cu8g4d3` (`approved_by`),
  CONSTRAINT `FK688koel4gvlsueqa70cu8g4d3` FOREIGN KEY (`approved_by`) REFERENCES `tbl_user` (`id`),
  CONSTRAINT `FKdv5gjbhfnprgn9cg2i88i5ev5` FOREIGN KEY (`organisation_id`) REFERENCES `tbl_organisation` (`id`),
  CONSTRAINT `FKjgg6hfvjwq665irlq1a0v74tq` FOREIGN KEY (`leave_type_id`) REFERENCES `tbl_leave_type` (`id`),
  CONSTRAINT `FKjnys4frm0d33o8dh2c7ijleb1` FOREIGN KEY (`attendance_summary_id`) REFERENCES `tbl_attendance_summary` (`id`),
  CONSTRAINT `FKnw63wxegse3wstsd2ookbfrc0` FOREIGN KEY (`employee_id`) REFERENCES `tbl_employee` (`id`),
  CONSTRAINT `tbl_leave_chk_1` CHECK ((`end_day_breakdown` between 0 and 2)),
  CONSTRAINT `tbl_leave_chk_2` CHECK ((`start_day_breakdown` between 0 and 2))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_leave_type` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `annual_limit` int DEFAULT NULL,
  `description` varchar(255) DEFAULT NULL,
  `is_paid` bit(1) DEFAULT NULL,
  `name` varchar(100) NOT NULL,
  `organisation_id` bigint NOT NULL,
  `accrual_method` enum('ANNUAL','MONTHLY','NONE','PRO_RATA') DEFAULT NULL,
  `accrual_rate` double DEFAULT NULL,
  `allow_half_day` bit(1) DEFAULT NULL,
  `applicable_gender` enum('ALL','FEMALE','MALE') DEFAULT NULL,
  `carry_forward_allowed` bit(1) DEFAULT NULL,
  `carry_forward_limit` int DEFAULT NULL,
  `encashable` bit(1) DEFAULT NULL,
  `is_active` bit(1) DEFAULT NULL,
  `requires_approval` bit(1) DEFAULT NULL,
  `available_during_probation` bit(1) DEFAULT NULL,
  `include_holidays_in_leave` bit(1) DEFAULT NULL,
  `max_consecutive_days` int DEFAULT NULL,
  `reset_cycle` enum('MONTHLY','NONE','WEEKLY','YEARLY') DEFAULT NULL,
  `validity_days` int DEFAULT NULL,
  `visible_to_employees` bit(1) DEFAULT NULL,
  `allow_during_notice_period` bit(1) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UK7w3mgedjid708ychkgmgr5f58` (`organisation_id`,`name`),
  CONSTRAINT `FKafi3vmr6ensrdlgfl28aqvafr` FOREIGN KEY (`organisation_id`) REFERENCES `tbl_organisation` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_milestone` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `achieved_date` date DEFAULT NULL,
  `description` varchar(1000) DEFAULT NULL,
  `is_active` bit(1) DEFAULT NULL,
  `name` varchar(200) NOT NULL,
  `status` enum('ACHIEVED','DELAYED','PLANNED') DEFAULT NULL,
  `target_date` date DEFAULT NULL,
  `project_id` bigint NOT NULL,
  `organisation_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  KEY `FKjyfiw3tssrlirxfmlqe49idrp` (`project_id`),
  KEY `FK3xaite3jvh2yyu9nrml1hhq7v` (`organisation_id`),
  CONSTRAINT `FK3xaite3jvh2yyu9nrml1hhq7v` FOREIGN KEY (`organisation_id`) REFERENCES `tbl_organisation` (`id`),
  CONSTRAINT `FKjyfiw3tssrlirxfmlqe49idrp` FOREIGN KEY (`project_id`) REFERENCES `tbl_project` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_module` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `code` varchar(255) NOT NULL,
  `name` varchar(255) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKdsh2pbty0pvtnvgi5krkxmhn4` (`code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_org_admin` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `email` varchar(255) NOT NULL,
  `full_name` varchar(255) DEFAULT NULL,
  `is_active` bit(1) DEFAULT NULL,
  `last_login` datetime(6) DEFAULT NULL,
  `organisation_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKbwq27s6fll8l623bmp8falfwf` (`email`),
  KEY `FKdb53dsk9tvdwmhhp6b00vp031` (`organisation_id`),
  CONSTRAINT `FKdb53dsk9tvdwmhhp6b00vp031` FOREIGN KEY (`organisation_id`) REFERENCES `tbl_organisation` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_organisation` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `address` varchar(255) DEFAULT NULL,
  `contact_email` varchar(255) DEFAULT NULL,
  `contact_phone` varchar(255) DEFAULT NULL,
  `country` varchar(255) DEFAULT NULL,
  `created_at` datetime(6) DEFAULT NULL,
  `domain` varchar(255) DEFAULT NULL,
  `is_active` bit(1) DEFAULT NULL,
  `logo_url` varchar(255) DEFAULT NULL,
  `max_employees` int DEFAULT NULL,
  `name` varchar(255) DEFAULT NULL,
  `pan` varchar(255) DEFAULT NULL,
  `subscription_status` enum('ACTIVE','EXPIRED','SUSPENDED') DEFAULT NULL,
  `tan` varchar(255) DEFAULT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  `validity` date DEFAULT NULL,
  `licence_key` varchar(255) DEFAULT NULL,
  `suspended_reason` varchar(255) DEFAULT NULL,
  `country_code` varchar(255) DEFAULT NULL,
  `currency_code` varchar(255) DEFAULT NULL,
  `time_zone` varchar(255) DEFAULT NULL,
  `emp_prefix` varchar(10) DEFAULT NULL,
  `emp_seq` int DEFAULT NULL,
  `padding` int DEFAULT NULL,
  `gst` varchar(255) DEFAULT NULL,
  `gst_url` varchar(255) DEFAULT NULL,
  `pan_url` varchar(255) DEFAULT NULL,
  `tan_url` varchar(255) DEFAULT NULL,
  `is_gst_verified` bit(1) NOT NULL,
  `is_pan_verified` bit(1) NOT NULL,
  `is_tan_verified` bit(1) NOT NULL,
  `aadhar` varchar(255) DEFAULT NULL,
  `aadhar_url` varchar(255) DEFAULT NULL,
  `is_aadhar_verified` bit(1) NOT NULL,
  `aadhaar_photo_url` varchar(255) DEFAULT NULL,
  `aadhaar_txn_id` varchar(255) DEFAULT NULL,
  `gst_txn_id` varchar(255) DEFAULT NULL,
  `pan_txn_id` varchar(255) DEFAULT NULL,
  `verification_token` varchar(255) DEFAULT NULL,
  `verification_token_expiry` datetime(6) DEFAULT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_organisation_announcement` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) DEFAULT NULL,
  `is_active` bit(1) DEFAULT NULL,
  `message` varchar(2000) DEFAULT NULL,
  `title` varchar(255) DEFAULT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  `valid_until` datetime(6) DEFAULT NULL,
  `organisation_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  KEY `FK2ykv3mg8a9sxuvqjxrpd4fl6x` (`organisation_id`),
  CONSTRAINT `FK2ykv3mg8a9sxuvqjxrpd4fl6x` FOREIGN KEY (`organisation_id`) REFERENCES `tbl_organisation` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_organisation_event` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) DEFAULT NULL,
  `description` varchar(2000) DEFAULT NULL,
  `end_date` date DEFAULT NULL,
  `location` varchar(255) DEFAULT NULL,
  `start_date` date DEFAULT NULL,
  `title` varchar(255) DEFAULT NULL,
  `type` enum('CELEBRATION','CUSTOM','MEETING','TRAINING') DEFAULT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  `organisation_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  KEY `FK56tku5pdplr9axsaw3ghneqri` (`organisation_id`),
  CONSTRAINT `FK56tku5pdplr9axsaw3ghneqri` FOREIGN KEY (`organisation_id`) REFERENCES `tbl_organisation` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_organisation_module` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `module_id` bigint NOT NULL,
  `organisation_id` bigint NOT NULL,
  `assigned_at` datetime(6) DEFAULT NULL,
  `enabled` bit(1) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKr9q8q04k7pe9iva00hm10yqa2` (`organisation_id`,`module_id`),
  KEY `FKfkkuitmbx7hgoihxdfv4dcbff` (`module_id`),
  CONSTRAINT `FKfkkuitmbx7hgoihxdfv4dcbff` FOREIGN KEY (`module_id`) REFERENCES `tbl_module` (`id`),
  CONSTRAINT `FKpua3k8byatqac0g579qpmqo3o` FOREIGN KEY (`organisation_id`) REFERENCES `tbl_organisation` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_organisation_policy` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `auto_punch_time` time(6) DEFAULT NULL,
  `carry_forward_enabled` bit(1) DEFAULT NULL,
  `early_out_grace_minutes` int DEFAULT NULL,
  `encashment_enabled` bit(1) DEFAULT NULL,
  `flexible_hour_model_enabled` bit(1) DEFAULT NULL,
  `late_grace_minutes` int DEFAULT NULL,
  `min_monthly_hours` double DEFAULT NULL,
  `overtime_allowed` bit(1) DEFAULT NULL,
  `overtime_multiplier` double DEFAULT NULL,
  `standard_daily_hours` double DEFAULT NULL,
  `weekly_hours` double DEFAULT NULL,
  `organisation_id` bigint NOT NULL,
  `financial_year_start_day` int DEFAULT NULL,
  `financial_year_start_month` int DEFAULT NULL,
  `leave_year_start_day` int DEFAULT NULL,
  `leave_year_start_month` int DEFAULT NULL,
  `additional_notes` varchar(255) DEFAULT NULL,
  `created_at` datetime(6) DEFAULT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  `monthly_hours` double DEFAULT NULL,
  `cycle_duration` int DEFAULT NULL,
  `payslip_generation_offset_days` int DEFAULT NULL,
  `salary_cycle_start_day` int DEFAULT NULL,
  `auto_punch_out_time` time(6) DEFAULT NULL,
  `office_closed` time(6) DEFAULT NULL,
  `office_start` time(6) DEFAULT NULL,
  `max_work_hours_before_auto_punch_out` int DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `FKtqwkj22d2thxlx30dkwgkw5eh` (`organisation_id`),
  CONSTRAINT `FKtqwkj22d2thxlx30dkwgkw5eh` FOREIGN KEY (`organisation_id`) REFERENCES `tbl_organisation` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_otp_token` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) DEFAULT NULL,
  `expires_at` datetime(6) DEFAULT NULL,
  `identifier` varchar(255) DEFAULT NULL,
  `otp_code` varchar(255) DEFAULT NULL,
  `used` bit(1) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKj9v7o09awjh9f87wyhy2a9crk` (`identifier`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_pay_run` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `end_date` date DEFAULT NULL,
  `start_date` date DEFAULT NULL,
  `status` enum('PROCESSING','READY','APPROVED','COMPLETED','CANCELLED') NOT NULL DEFAULT 'READY',
  `total_deduction` double DEFAULT NULL,
  `total_gross` double DEFAULT NULL,
  `total_net` double DEFAULT NULL,
  `organisation_id` bigint DEFAULT NULL,
  `month` int DEFAULT NULL,
  `year` int DEFAULT NULL,
  `period_label` varchar(255) DEFAULT NULL,
  `run_date` date DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKnt58yi50g8kgbx948h6hpx3qa` (`organisation_id`,`start_date`,`end_date`),
  KEY `idx_pay_run_org_cycle_tmp` (`organisation_id`,`start_date`,`end_date`),
  CONSTRAINT `FK18cbey95tif0hp25p0oalcaeg` FOREIGN KEY (`organisation_id`) REFERENCES `tbl_organisation` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_payroll_approval` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `remarks` varchar(255) DEFAULT NULL,
  `status` enum('APPROVED','PENDING','REJECTED') DEFAULT NULL,
  `type` enum('PROOF_OF_INVESTEMENT','REIMBURSEMENT','SALARY_REVISION') DEFAULT NULL,
  `employee_id` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `FKoaohqdf42isl84eqnsc9hvhh2` (`employee_id`),
  CONSTRAINT `FKoaohqdf42isl84eqnsc9hvhh2` FOREIGN KEY (`employee_id`) REFERENCES `tbl_employee` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_payroll_process` (
  `id` bigint NOT NULL,
  `encashment_pay` double DEFAULT NULL,
  `financial_year` varchar(255) DEFAULT NULL,
  `gross_pay` double DEFAULT NULL,
  `lop_days` double DEFAULT NULL,
  `month` varchar(255) DEFAULT NULL,
  `overtime_pay` double DEFAULT NULL,
  `processed_on` date DEFAULT NULL,
  `status` varchar(255) DEFAULT NULL,
  `employee_id` bigint DEFAULT NULL,
  `organisation_id` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `FKk7mu0xkvsjif77pwn2km02p0h` (`employee_id`),
  KEY `FKrtpb21oqfwdn2b6nuw5f0lf0e` (`organisation_id`),
  CONSTRAINT `FKk7mu0xkvsjif77pwn2km02p0h` FOREIGN KEY (`employee_id`) REFERENCES `tbl_employee` (`id`),
  CONSTRAINT `FKrtpb21oqfwdn2b6nuw5f0lf0e` FOREIGN KEY (`organisation_id`) REFERENCES `tbl_organisation` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_payroll_process_seq` (
  `next_val` bigint DEFAULT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_permission` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `action` varchar(255) DEFAULT NULL,
  `active` bit(1) DEFAULT NULL,
  `code` varchar(255) DEFAULT NULL,
  `module` varchar(255) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKl8lt4ut7udka9g1takkjlrc5s` (`code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_permission_backup` (
  `id` bigint NOT NULL DEFAULT '0',
  `action` varchar(255) DEFAULT NULL,
  `code` varchar(255) DEFAULT NULL,
  `module` varchar(255) DEFAULT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_permission_backup_local` (
  `id` bigint NOT NULL DEFAULT '0',
  `action` varchar(255) DEFAULT NULL,
  `code` varchar(255) DEFAULT NULL,
  `module` varchar(255) DEFAULT NULL,
  `active` varbinary(10) NOT NULL DEFAULT ''
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_project` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `actual_end_date` date DEFAULT NULL,
  `created_at` datetime(6) DEFAULT NULL,
  `description` varchar(1000) DEFAULT NULL,
  `end_date` date DEFAULT NULL,
  `is_active` bit(1) DEFAULT NULL,
  `methodology` enum('AGILE','KANBAN','LEAN','OTHER','PRINCE2','SCRUM','WATERFALL') NOT NULL,
  `name` varchar(200) NOT NULL,
  `priority` enum('CRITICAL','HIGH','LOW','MEDIUM') NOT NULL,
  `project_type` enum('CUSTOMER_SERVICE','DESIGN','FINANCE','HR','IT_SUPPORT','MARKETING','OPERATIONS','OTHER_PERSONAL','SALES','SOFTWARE_DEVELOPMENT') NOT NULL,
  `start_date` date DEFAULT NULL,
  `status` enum('CANCELLED','COMPLETED','IN_PROGRESS','ON_HOLD','PLANNING') NOT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  `created_by_id` bigint NOT NULL,
  `department_id` bigint DEFAULT NULL,
  `organisation_id` bigint NOT NULL,
  `project_manager_id` bigint DEFAULT NULL,
  `project_team_lead_id` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_project_org` (`organisation_id`),
  KEY `idx_project_status` (`status`),
  KEY `idx_project_type` (`project_type`),
  KEY `FK7r2t52c93tar37xs7sifq0wg1` (`created_by_id`),
  KEY `FKqp4i0bttd1jcvmyth2bcl2r2q` (`department_id`),
  KEY `FK4j5r7n6mx81hdmpbjksbc1r4x` (`project_manager_id`),
  KEY `FK68exp23aosx1yocbm86puef0p` (`project_team_lead_id`),
  CONSTRAINT `FK4j5r7n6mx81hdmpbjksbc1r4x` FOREIGN KEY (`project_manager_id`) REFERENCES `tbl_employee` (`id`),
  CONSTRAINT `FK68exp23aosx1yocbm86puef0p` FOREIGN KEY (`project_team_lead_id`) REFERENCES `tbl_employee` (`id`),
  CONSTRAINT `FK7r2t52c93tar37xs7sifq0wg1` FOREIGN KEY (`created_by_id`) REFERENCES `tbl_employee` (`id`),
  CONSTRAINT `FKm5w5ax0q172hjnyqgb4upy54w` FOREIGN KEY (`organisation_id`) REFERENCES `tbl_organisation` (`id`),
  CONSTRAINT `FKqp4i0bttd1jcvmyth2bcl2r2q` FOREIGN KEY (`department_id`) REFERENCES `tbl_department` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_project_attachments` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `description` varchar(1000) DEFAULT NULL,
  `file_url` varchar(1000) DEFAULT NULL,
  `title` varchar(255) DEFAULT NULL,
  `type` enum('DOCUMENT_LINK','FILE','OTHER','VIDEO_LINK') NOT NULL,
  `uploaded_at` datetime(6) DEFAULT NULL,
  `project_id` bigint NOT NULL,
  `uploaded_by_id` bigint NOT NULL,
  `url` varchar(1000) DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `FKcqhv5ffb6ibtqkscagbvbeqpv` (`project_id`),
  KEY `FKa1hd0636qk1jpk64w520uhgac` (`uploaded_by_id`),
  CONSTRAINT `FKa1hd0636qk1jpk64w520uhgac` FOREIGN KEY (`uploaded_by_id`) REFERENCES `tbl_employee` (`id`),
  CONSTRAINT `FKcqhv5ffb6ibtqkscagbvbeqpv` FOREIGN KEY (`project_id`) REFERENCES `tbl_project` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_project_member` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `allocation_percentage` decimal(5,2) DEFAULT NULL,
  `created_at` datetime(6) DEFAULT NULL,
  `is_active` bit(1) DEFAULT NULL,
  `joined_at` datetime(6) NOT NULL,
  `left_at` datetime(6) DEFAULT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  `employee_id` bigint NOT NULL,
  `organisation_id` bigint NOT NULL,
  `project_id` bigint NOT NULL,
  `project_role_id` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UK93t2g4nvst2ov59xhf5admbos` (`project_id`,`employee_id`),
  KEY `FK4dfi6kvvay7oqmxd6t8so1vg2` (`employee_id`),
  KEY `FK646ivbl27dgkrnjqribcuw9ob` (`organisation_id`),
  KEY `FKsagom9dth8ve4hgbbww33obq6` (`project_role_id`),
  CONSTRAINT `FK4dfi6kvvay7oqmxd6t8so1vg2` FOREIGN KEY (`employee_id`) REFERENCES `tbl_employee` (`id`),
  CONSTRAINT `FK646ivbl27dgkrnjqribcuw9ob` FOREIGN KEY (`organisation_id`) REFERENCES `tbl_organisation` (`id`),
  CONSTRAINT `FKa62ur8qsvudfyl7d29e9fgu4r` FOREIGN KEY (`project_id`) REFERENCES `tbl_project` (`id`),
  CONSTRAINT `FKsagom9dth8ve4hgbbww33obq6` FOREIGN KEY (`project_role_id`) REFERENCES `tbl_project_role` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_project_role` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) DEFAULT NULL,
  `description` varchar(500) DEFAULT NULL,
  `is_active` bit(1) DEFAULT NULL,
  `name` varchar(100) NOT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  `organisation_id` bigint NOT NULL,
  `project_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  KEY `FKgacofwxset5oa09ih43k7gkdb` (`organisation_id`),
  KEY `FKrj5vejvfhex6fj11omu6krb1k` (`project_id`),
  CONSTRAINT `FKgacofwxset5oa09ih43k7gkdb` FOREIGN KEY (`organisation_id`) REFERENCES `tbl_organisation` (`id`),
  CONSTRAINT `FKrj5vejvfhex6fj11omu6krb1k` FOREIGN KEY (`project_id`) REFERENCES `tbl_project` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_project_role_permission` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `permission` enum('ASSIGN_TASK','CHANGE_STATUS','COMMENT','CREATE_TASK','MANAGE_EPICS','MANAGE_MILESTONES','MANAGE_PROJECT','MANAGE_SPRINTS','UPDATE_TASK','UPLOAD_ATTACHMENT','VIEW_ONLY') NOT NULL,
  `role_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  KEY `FKjtg2hnveh4jtycpb41n6c248g` (`role_id`),
  CONSTRAINT `FKjtg2hnveh4jtycpb41n6c248g` FOREIGN KEY (`role_id`) REFERENCES `tbl_project_role` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_punch_in_out` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `punch_in` datetime(6) DEFAULT NULL,
  `punch_out` datetime(6) DEFAULT NULL,
  `punch_source` enum('WEB','MOBILE','BIOMETRIC') DEFAULT NULL,
  `work_hours` double DEFAULT NULL,
  `employee_id` bigint NOT NULL,
  `organisation_id` bigint NOT NULL,
  `is_auto_punch_generated` bit(1) DEFAULT NULL,
  `location` varchar(255) DEFAULT NULL,
  `lat` double DEFAULT NULL,
  `lng` double DEFAULT NULL,
  `punched_from` enum('WFH','WFO') DEFAULT NULL,
  `attendance_date` date NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKq6dj60x43fvmslwjn1sn0hwya` (`employee_id`,`attendance_date`),
  KEY `FKfd5f2cqff3wnur3klm9hqkcuw` (`organisation_id`),
  CONSTRAINT `FKfd5f2cqff3wnur3klm9hqkcuw` FOREIGN KEY (`organisation_id`) REFERENCES `tbl_organisation` (`id`),
  CONSTRAINT `FKo7gjpl4p9n9vndkkf6wk842pn` FOREIGN KEY (`employee_id`) REFERENCES `tbl_employee` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_role` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `description` varchar(255) DEFAULT NULL,
  `name` varchar(255) NOT NULL,
  `organisation_id` bigint NOT NULL,
  `is_active` bit(1) NOT NULL,
  `designation_id` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UK772ka2c0otoj6tl5vi4ma818k` (`organisation_id`,`name`),
  UNIQUE KEY `UKea4naxtho8v2qqybjulm64g81` (`designation_id`),
  UNIQUE KEY `UKnolrt7wxqsh4ynsfhxrumbucw` (`organisation_id`,`name`,`designation_id`),
  CONSTRAINT `fk_role_designation` FOREIGN KEY (`designation_id`) REFERENCES `tbl_designation` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `FKdgtj28qmvjw0uvcsqd4p5xxgf` FOREIGN KEY (`organisation_id`) REFERENCES `tbl_organisation` (`id`),
  CONSTRAINT `FKlpt185plp3t6htneajut191ub` FOREIGN KEY (`designation_id`) REFERENCES `tbl_designation` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_role_module` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `module_id` bigint NOT NULL,
  `role_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UK2nix9u1dxv4rvaurto9b7w3m8` (`role_id`,`module_id`),
  KEY `FK1ohy8velmfx9325m8l19o24d7` (`module_id`),
  CONSTRAINT `FK1ohy8velmfx9325m8l19o24d7` FOREIGN KEY (`module_id`) REFERENCES `tbl_module` (`id`),
  CONSTRAINT `FKnuktsh9rcrv7oqovneme06rul` FOREIGN KEY (`role_id`) REFERENCES `tbl_role` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_role_permission` (
  `role_id` bigint NOT NULL,
  `permission_id` bigint NOT NULL,
  PRIMARY KEY (`role_id`,`permission_id`),
  KEY `FKederj3igpg2d7b1llsoibhb2x` (`permission_id`),
  CONSTRAINT `FKederj3igpg2d7b1llsoibhb2x` FOREIGN KEY (`permission_id`) REFERENCES `tbl_permission` (`id`),
  CONSTRAINT `FKey6ucxnb0cg80jar6tje0k82e` FOREIGN KEY (`role_id`) REFERENCES `tbl_role` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_role_permission_backup` (
  `role_id` bigint NOT NULL,
  `permission_id` bigint NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_salary_component` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `component_name` varchar(255) DEFAULT NULL,
  `component_type` enum('DEDUCTION','EARNING') DEFAULT NULL,
  `formula` varchar(255) DEFAULT NULL,
  `structure_header_id` bigint DEFAULT NULL,
  `abbreviation` varchar(20) NOT NULL,
  `active` bit(1) DEFAULT NULL,
  `amount` double DEFAULT NULL,
  `calculation_type` enum('FIXED','FORMULA','PERCENTAGE') DEFAULT NULL,
  `created_at` datetime(6) DEFAULT NULL,
  `depends_on_payment_days` bit(1) DEFAULT NULL,
  `include_inctc` bit(1) DEFAULT NULL,
  `is_flexible_benefit` bit(1) DEFAULT NULL,
  `is_tax_applicable` bit(1) DEFAULT NULL,
  `max_flexible_benefit_amount` double DEFAULT NULL,
  `name` varchar(255) NOT NULL,
  `round_to_nearest` bit(1) DEFAULT NULL,
  `type` enum('DEDUCTION','EARNING') NOT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  `organisation_id` bigint DEFAULT NULL,
  `compnent_condition` text,
  `component_condition` text,
  `description` varchar(255) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKmdcq7g7mg3ck5rfej8l4trnru` (`abbreviation`),
  UNIQUE KEY `UK6txcrd4njvupuuxejtb56584a` (`name`),
  UNIQUE KEY `UK90ys4tn1u1w1iecdxlutvk7t1` (`name`,`organisation_id`),
  KEY `FKc38dt037gbb5oip6qv0g1wg5m` (`structure_header_id`),
  KEY `FKgmn4l9e0lil9fdjp67kbyqhrr` (`organisation_id`),
  CONSTRAINT `FKc38dt037gbb5oip6qv0g1wg5m` FOREIGN KEY (`structure_header_id`) REFERENCES `tbl_salary_structure_header` (`id`),
  CONSTRAINT `FKgmn4l9e0lil9fdjp67kbyqhrr` FOREIGN KEY (`organisation_id`) REFERENCES `tbl_organisation` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_salary_credit_record` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `credited_at` datetime(6) DEFAULT NULL,
  `notes` text,
  `payment_reference` varchar(255) DEFAULT NULL,
  `credited_by` bigint DEFAULT NULL,
  `salary_slip_id` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `FKden7qcnswyg4ek5y2cf199tsq` (`credited_by`),
  KEY `FK3mtq24duwnmtmnytammrnam6l` (`salary_slip_id`),
  CONSTRAINT `FK3mtq24duwnmtmnytammrnam6l` FOREIGN KEY (`salary_slip_id`) REFERENCES `tbl_salary_slip` (`id`),
  CONSTRAINT `FKden7qcnswyg4ek5y2cf199tsq` FOREIGN KEY (`credited_by`) REFERENCES `tbl_user` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_salary_slip` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `from_date` date DEFAULT NULL,
  `gross_pay` double DEFAULT NULL,
  `lop_days` double DEFAULT NULL,
  `net_pay` double DEFAULT NULL,
  `payment_days` double DEFAULT NULL,
  `to_date` date DEFAULT NULL,
  `total_deductions` double DEFAULT NULL,
  `working_days` double DEFAULT NULL,
  `assignment_id` bigint DEFAULT NULL,
  `employee_id` bigint DEFAULT NULL,
  `pay_run_id` bigint DEFAULT NULL,
  `structure_snapshot` json DEFAULT NULL,
  `generated_at` date DEFAULT NULL,
  `pdf_data` tinyblob,
  `pdf_url` varchar(255) DEFAULT NULL,
  `status` enum('APPROVED','CANCELLED','DRAFT','FINALIZED','GENERATED') DEFAULT NULL,
  `organisation_id` bigint DEFAULT NULL,
  `pdf_path` varchar(255) DEFAULT NULL,
  `template_version` int DEFAULT NULL,
  `template_id` bigint DEFAULT NULL,
  `credited_at` datetime(6) DEFAULT NULL,
  `is_credited` bit(1) DEFAULT NULL,
  `version` bigint DEFAULT NULL,
  `statutory_contribution_org` double DEFAULT NULL,
  `last_modified_by` bigint DEFAULT NULL,
  `last_modified_ip` varchar(50) DEFAULT NULL,
  `revision_no` int DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `FKo6a0h2ki4pp94we1ufjqfbbot` (`assignment_id`),
  KEY `FKjj82cho201cjngys1eep9yhei` (`employee_id`),
  KEY `FKhrs5au329kuxjxg50o3f6c2if` (`pay_run_id`),
  KEY `FK3w0tluuo3bv6xeykpkklw40ii` (`organisation_id`),
  KEY `FKf2p6bfgragwttxo35e3p37lho` (`template_id`),
  CONSTRAINT `FK3w0tluuo3bv6xeykpkklw40ii` FOREIGN KEY (`organisation_id`) REFERENCES `tbl_organisation` (`id`),
  CONSTRAINT `FKf2p6bfgragwttxo35e3p37lho` FOREIGN KEY (`template_id`) REFERENCES `tbl_salary_slip_template` (`id`),
  CONSTRAINT `FKhrs5au329kuxjxg50o3f6c2if` FOREIGN KEY (`pay_run_id`) REFERENCES `tbl_pay_run` (`id`),
  CONSTRAINT `FKjj82cho201cjngys1eep9yhei` FOREIGN KEY (`employee_id`) REFERENCES `tbl_employee` (`id`),
  CONSTRAINT `FKo6a0h2ki4pp94we1ufjqfbbot` FOREIGN KEY (`assignment_id`) REFERENCES `tbl_employee_salary_assignment` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_salary_slip_component` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `amount` double DEFAULT NULL,
  `calculation_log` text,
  `component_id` bigint DEFAULT NULL,
  `salary_slip_id` bigint DEFAULT NULL,
  `component_abbreviation` varchar(20) DEFAULT NULL,
  `component_name` varchar(100) DEFAULT NULL,
  `component_type` varchar(20) DEFAULT NULL,
  `is_statutory` bit(1) DEFAULT NULL,
  `statutory_component_id` bigint DEFAULT NULL,
  `created_at` datetime(6) DEFAULT NULL,
  `source_engine` varchar(255) DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `FK4howtvr519ek65pu7gr16yr6d` (`component_id`),
  KEY `FKsh3h1arn6udql76ftvwicw8qy` (`salary_slip_id`),
  KEY `FK5hqqvslvenve6cj4meqeb5yms` (`statutory_component_id`),
  CONSTRAINT `FK4howtvr519ek65pu7gr16yr6d` FOREIGN KEY (`component_id`) REFERENCES `tbl_salary_component` (`id`),
  CONSTRAINT `FK5hqqvslvenve6cj4meqeb5yms` FOREIGN KEY (`statutory_component_id`) REFERENCES `tbl_statutory_component` (`id`),
  CONSTRAINT `FKsh3h1arn6udql76ftvwicw8qy` FOREIGN KEY (`salary_slip_id`) REFERENCES `tbl_salary_slip` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_salary_slip_template` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `config_json` text NOT NULL,
  `created_by` bigint DEFAULT NULL,
  `created_date` datetime(6) DEFAULT NULL,
  `is_active` bit(1) NOT NULL,
  `is_default` bit(1) NOT NULL,
  `logo_url` varchar(500) DEFAULT NULL,
  `template_html` text NOT NULL,
  `template_name` varchar(255) NOT NULL,
  `updated_by` bigint DEFAULT NULL,
  `updated_date` datetime(6) DEFAULT NULL,
  `organisation_id` bigint DEFAULT NULL,
  `version` int NOT NULL,
  PRIMARY KEY (`id`),
  KEY `FK2ua1yruxwa9iqvvt37wy6ykoi` (`organisation_id`),
  CONSTRAINT `FK2ua1yruxwa9iqvvt37wy6ykoi` FOREIGN KEY (`organisation_id`) REFERENCES `tbl_organisation` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_salary_structure` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `active` bit(1) DEFAULT NULL,
  `country_code` varchar(5) DEFAULT NULL,
  `description` varchar(255) DEFAULT NULL,
  `leave_encashment_rate` double DEFAULT NULL,
  `max_benefits` double DEFAULT NULL,
  `name` varchar(255) DEFAULT NULL,
  `payroll_frequency` enum('BIWEEKLY','MONTHLY','WEEKLY') DEFAULT NULL,
  `type` enum('FLEXIBLE','GENERAL','TIMESHEET') DEFAULT NULL,
  `organisation_id` bigint DEFAULT NULL,
  `base_pay` double DEFAULT NULL,
  `effective_from` date DEFAULT NULL,
  `effective_to` date DEFAULT NULL,
  `variable_pay` double DEFAULT NULL,
  `tax_slab_id` bigint DEFAULT NULL,
  `currency` varchar(255) DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `FK5xg9eal5c6x3tnigkjf15okew` (`organisation_id`),
  KEY `FK2wqvp7uh1r6qe2o4x1qp7sn2x` (`tax_slab_id`),
  CONSTRAINT `FK2wqvp7uh1r6qe2o4x1qp7sn2x` FOREIGN KEY (`tax_slab_id`) REFERENCES `tbl_income_tax_slab` (`id`),
  CONSTRAINT `FK5xg9eal5c6x3tnigkjf15okew` FOREIGN KEY (`organisation_id`) REFERENCES `tbl_organisation` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_salary_structure_component_map` (
  `structure_id` bigint NOT NULL,
  `component_id` bigint NOT NULL,
  KEY `FKf6fefypsnyjpgqk2m72engkgd` (`component_id`),
  KEY `FKlxmjfqscm6mcf5f1tsy0l6f75` (`structure_id`),
  CONSTRAINT `FKf6fefypsnyjpgqk2m72engkgd` FOREIGN KEY (`component_id`) REFERENCES `tbl_salary_component` (`id`),
  CONSTRAINT `FKlxmjfqscm6mcf5f1tsy0l6f75` FOREIGN KEY (`structure_id`) REFERENCES `tbl_salary_structure` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_salary_structure_header` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `currency` varchar(255) DEFAULT NULL,
  `payroll_frequency` enum('DAILY','MONTHLY','SEMIMONTHLY','WEEKLY') DEFAULT NULL,
  `structure_name` varchar(255) DEFAULT NULL,
  `organisation_id` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `FKasoygjkw73fessbei8a1gtxlm` (`organisation_id`),
  CONSTRAINT `FKasoygjkw73fessbei8a1gtxlm` FOREIGN KEY (`organisation_id`) REFERENCES `tbl_organisation` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_shift` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `break_minutes` int DEFAULT NULL,
  `end_time` time(6) DEFAULT NULL,
  `is_night_shift` bit(1) DEFAULT NULL,
  `name` varchar(255) DEFAULT NULL,
  `start_time` time(6) DEFAULT NULL,
  `organisation_id` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `FKruo7klr8e1f8bbbvmyfsownd7` (`organisation_id`),
  CONSTRAINT `FKruo7klr8e1f8bbbvmyfsownd7` FOREIGN KEY (`organisation_id`) REFERENCES `tbl_organisation` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_slip_component_change` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `after_json` text,
  `before_json` text,
  `changed_at` datetime(6) DEFAULT NULL,
  `field_name` varchar(255) DEFAULT NULL,
  `reason` varchar(200) DEFAULT NULL,
  `changed_by` bigint DEFAULT NULL,
  `salary_slip_id` bigint DEFAULT NULL,
  `ip_address` varchar(50) DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `FKngb71rqsd2ege4i7qj6mlgc4j` (`changed_by`),
  KEY `FKk0ufuqmws03vvvhrmwpw2pfip` (`salary_slip_id`),
  CONSTRAINT `FKk0ufuqmws03vvvhrmwpw2pfip` FOREIGN KEY (`salary_slip_id`) REFERENCES `tbl_salary_slip` (`id`),
  CONSTRAINT `FKngb71rqsd2ege4i7qj6mlgc4j` FOREIGN KEY (`changed_by`) REFERENCES `tbl_user` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_sprint` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `end_date` date DEFAULT NULL,
  `name` varchar(200) NOT NULL,
  `start_date` date DEFAULT NULL,
  `status` enum('ACTIVE','CANCELLED','COMPLETED','PLANNED') DEFAULT NULL,
  `project_id` bigint NOT NULL,
  `organisation_id` bigint DEFAULT NULL,
  `is_active` bit(1) NOT NULL,
  PRIMARY KEY (`id`),
  KEY `FK2r8t8irv7j6lqas5i4o8ma9mx` (`project_id`),
  KEY `FKr7t2l5tmg9d6xbnspi4ex4o6j` (`organisation_id`),
  CONSTRAINT `FK2r8t8irv7j6lqas5i4o8ma9mx` FOREIGN KEY (`project_id`) REFERENCES `tbl_project` (`id`),
  CONSTRAINT `FKr7t2l5tmg9d6xbnspi4ex4o6j` FOREIGN KEY (`organisation_id`) REFERENCES `tbl_organisation` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_statutory_component` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `code` varchar(255) DEFAULT NULL,
  `country_code` varchar(5) DEFAULT NULL,
  `description` varchar(255) DEFAULT NULL,
  `is_active` bit(1) DEFAULT NULL,
  `name` varchar(255) DEFAULT NULL,
  `state_code` varchar(5) DEFAULT NULL,
  `organisation_id` bigint DEFAULT NULL,
  `include_in_calculation` bit(1) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKi5ga9p5hkcudqjjo2kcfsxag3` (`organisation_id`,`code`),
  CONSTRAINT `FK1c4klarxe90325gnsmw4ckhh8` FOREIGN KEY (`organisation_id`) REFERENCES `tbl_organisation` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_statutory_component_mapping` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `active` bit(1) DEFAULT NULL,
  `country_code` varchar(5) DEFAULT NULL,
  `custom_rule_config` text,
  `include_in_calculation` bit(1) DEFAULT NULL,
  `override_employee_percent` double DEFAULT NULL,
  `override_employer_percent` double DEFAULT NULL,
  `state_code` varchar(5) DEFAULT NULL,
  `organisation_id` bigint NOT NULL,
  `salary_component_id` bigint NOT NULL,
  `statutory_component_id` bigint NOT NULL,
  `employee_percent` double DEFAULT NULL,
  `employer_percent` double DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKqefcr0xfpttwkpb7dwbv14qyw` (`statutory_component_id`,`salary_component_id`,`organisation_id`),
  KEY `FKs50rj9e0eo2dyteg642rdyreo` (`organisation_id`),
  KEY `FKihqjdoapfitspwjbnxe21yt4r` (`salary_component_id`),
  CONSTRAINT `FKdtiy1ohfgwgtdlrhff0hles36` FOREIGN KEY (`statutory_component_id`) REFERENCES `tbl_statutory_component` (`id`),
  CONSTRAINT `FKihqjdoapfitspwjbnxe21yt4r` FOREIGN KEY (`salary_component_id`) REFERENCES `tbl_salary_component` (`id`),
  CONSTRAINT `FKs50rj9e0eo2dyteg642rdyreo` FOREIGN KEY (`organisation_id`) REFERENCES `tbl_organisation` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_statutory_rule` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `active` bit(1) DEFAULT NULL,
  `additional_config` text,
  `apply_pro_rata` bit(1) DEFAULT NULL,
  `deduction_cycle` enum('CUSTOM','HALF_YEARLY','MONTHLY','QUARTERLY','YEARLY') NOT NULL,
  `effective_from` date DEFAULT NULL,
  `effective_to` date DEFAULT NULL,
  `employee_contribution_percent` double DEFAULT NULL,
  `employer_contribution_percent` double DEFAULT NULL,
  `include_employee_cnotribution_in_ctc` bit(1) DEFAULT NULL,
  `include__employer_cnotribution_in_ctc` bit(1) DEFAULT NULL,
  `max_applicable_salary` double DEFAULT NULL,
  `min_applicable_salary` double DEFAULT NULL,
  `statutory_component_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  KEY `FK19gmymp5oy56ap667r50i7sde` (`statutory_component_id`),
  CONSTRAINT `FK19gmymp5oy56ap667r50i7sde` FOREIGN KEY (`statutory_component_id`) REFERENCES `tbl_statutory_component` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_super_admin` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `email` varchar(255) NOT NULL,
  `is_active` bit(1) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UK5h4o6b06luafop2k2explbf5t` (`email`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_task_activity` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `activity_type` enum('ATTACHMENT_REMOVED','ATTACHMENT_UPLOADED','DESCRIPTION_CHANGED','PRIORITY_CHANGED','REMINDER_SET','REMINDER_TOGGLE','STATUS_CHANGED','TASK_CREATED','TASK_UPDATED') NOT NULL,
  `created_at` datetime(6) DEFAULT NULL,
  `new_value` varchar(255) DEFAULT NULL,
  `old_value` varchar(255) DEFAULT NULL,
  `attachment_id` bigint DEFAULT NULL,
  `comment_id` bigint DEFAULT NULL,
  `employee_id` bigint NOT NULL,
  `task_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_task_activity_task` (`task_id`),
  KEY `idx_task_activity_employee` (`employee_id`),
  KEY `idx_task_activity_type` (`activity_type`),
  KEY `FKphirhknh9083fy7g7ib08bll1` (`attachment_id`),
  KEY `FK83fcf3juxrkq5eujqb715eugl` (`comment_id`),
  CONSTRAINT `FK83fcf3juxrkq5eujqb715eugl` FOREIGN KEY (`comment_id`) REFERENCES `tbl_task_comment` (`id`),
  CONSTRAINT `FKphirhknh9083fy7g7ib08bll1` FOREIGN KEY (`attachment_id`) REFERENCES `tbl_task_attachment` (`id`),
  CONSTRAINT `FKq449ym3qsdr1xb44n7an3sbmf` FOREIGN KEY (`employee_id`) REFERENCES `tbl_employee` (`id`),
  CONSTRAINT `FKr3hf2rvw7gmg00tcfec642a9s` FOREIGN KEY (`task_id`) REFERENCES `tbl_tasks` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_task_attachment` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `external_link` varchar(1000) DEFAULT NULL,
  `file_name` varchar(255) NOT NULL,
  `file_size_kb` double DEFAULT NULL,
  `file_type` varchar(100) DEFAULT NULL,
  `file_url` varchar(255) NOT NULL,
  `uploaded_at` datetime(6) DEFAULT NULL,
  `comment_id` bigint DEFAULT NULL,
  `task_id` bigint DEFAULT NULL,
  `uploaded_by` bigint DEFAULT NULL,
  `description` varchar(500) DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `FKcc5eorkkqbyy4ngibbp4qrm7l` (`comment_id`),
  KEY `FK4idfjgmd43ona77aimyq25g4x` (`task_id`),
  KEY `FKi9xux34lat7xgnapqvcwgww3q` (`uploaded_by`),
  CONSTRAINT `FK4idfjgmd43ona77aimyq25g4x` FOREIGN KEY (`task_id`) REFERENCES `tbl_tasks` (`id`),
  CONSTRAINT `FKcc5eorkkqbyy4ngibbp4qrm7l` FOREIGN KEY (`comment_id`) REFERENCES `tbl_task_comment` (`id`),
  CONSTRAINT `FKi9xux34lat7xgnapqvcwgww3q` FOREIGN KEY (`uploaded_by`) REFERENCES `tbl_employee` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_task_comment` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `comment` varchar(2000) NOT NULL,
  `created_at` datetime(6) DEFAULT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  `employee_id` bigint NOT NULL,
  `task_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  KEY `FKo9cax4k9aa3ho5b58dbwlfq5o` (`employee_id`),
  KEY `FKauc2ob0ualj7anpeoeai1p6w7` (`task_id`),
  CONSTRAINT `FKauc2ob0ualj7anpeoeai1p6w7` FOREIGN KEY (`task_id`) REFERENCES `tbl_tasks` (`id`),
  CONSTRAINT `FKo9cax4k9aa3ho5b58dbwlfq5o` FOREIGN KEY (`employee_id`) REFERENCES `tbl_employee` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_task_label` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `name` varchar(100) NOT NULL,
  `organisation_id` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKg44eamohjh7t34x8qas2o515n` (`name`),
  KEY `FKti3qjdkxxgr2dkm54y0gqdang` (`organisation_id`),
  CONSTRAINT `FKti3qjdkxxgr2dkm54y0gqdang` FOREIGN KEY (`organisation_id`) REFERENCES `tbl_organisation` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_task_label_map` (
  `task_id` bigint NOT NULL,
  `label_id` bigint NOT NULL,
  KEY `FKgig92k2374cy8edd1ypmh45pl` (`label_id`),
  KEY `FK74p6vf4bv6w2l23yvmapsogju` (`task_id`),
  CONSTRAINT `FK74p6vf4bv6w2l23yvmapsogju` FOREIGN KEY (`task_id`) REFERENCES `tbl_tasks` (`id`),
  CONSTRAINT `FKgig92k2374cy8edd1ypmh45pl` FOREIGN KEY (`label_id`) REFERENCES `tbl_task_label` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_tasks` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `actual_hours` double DEFAULT NULL,
  `created_at` datetime(6) DEFAULT NULL,
  `description` varchar(255) DEFAULT NULL,
  `due_date` datetime(6) DEFAULT NULL,
  `estimated_hours` double DEFAULT NULL,
  `is_active` bit(1) DEFAULT NULL,
  `priority` enum('HIGH','LOW','MEDIUM','URGENT') NOT NULL,
  `status` enum('BACKLOG','DONE','IN_PROGRESS','REMINDER','REVIEW','TO_DO') NOT NULL,
  `title` varchar(200) NOT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  `assignee_id` bigint DEFAULT NULL,
  `created_by_id` bigint DEFAULT NULL,
  `epic_id` bigint DEFAULT NULL,
  `milestone_id` bigint DEFAULT NULL,
  `organisation_id` bigint NOT NULL,
  `parent_task_id` bigint DEFAULT NULL,
  `project_id` bigint DEFAULT NULL,
  `reporter_id` bigint NOT NULL,
  `sprint_id` bigint DEFAULT NULL,
  `ticket_id` bigint DEFAULT NULL,
  `is_self_task` bit(1) DEFAULT NULL,
  `reminder_at` datetime(6) DEFAULT NULL,
  `reminder_enabled` bit(1) DEFAULT NULL,
  `created_by` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_task_project` (`project_id`),
  KEY `idx_task_assignee` (`assignee_id`),
  KEY `idx_task_status` (`status`),
  KEY `FKiqnyd5eg4a61h869vq8p99kad` (`epic_id`),
  KEY `FK5cmauh4j1ngihe7pxs24jbloo` (`milestone_id`),
  KEY `FK2ilds8iif2s4yopeyilvjgxcy` (`organisation_id`),
  KEY `FKotjciwgacpf66udlsttai9u94` (`parent_task_id`),
  KEY `FKgfvnl4xbbqpk2jkcgvnuia22b` (`reporter_id`),
  KEY `FK1nof1sx9px3id7xv8bu2njyxt` (`sprint_id`),
  KEY `FK82ayt0n1tmus0g0fv8pjd9474` (`ticket_id`),
  KEY `FKeoflq08m03jdbxk374tuclkat` (`created_by`),
  KEY `fk_created_by` (`created_by_id`),
  CONSTRAINT `FK1nof1sx9px3id7xv8bu2njyxt` FOREIGN KEY (`sprint_id`) REFERENCES `tbl_sprint` (`id`),
  CONSTRAINT `FK2ilds8iif2s4yopeyilvjgxcy` FOREIGN KEY (`organisation_id`) REFERENCES `tbl_organisation` (`id`),
  CONSTRAINT `FK5cmauh4j1ngihe7pxs24jbloo` FOREIGN KEY (`milestone_id`) REFERENCES `tbl_milestone` (`id`),
  CONSTRAINT `FK82ayt0n1tmus0g0fv8pjd9474` FOREIGN KEY (`ticket_id`) REFERENCES `tbl_ticket` (`id`),
  CONSTRAINT `fk_created_by` FOREIGN KEY (`created_by_id`) REFERENCES `tbl_employee` (`id`),
  CONSTRAINT `FKeoflq08m03jdbxk374tuclkat` FOREIGN KEY (`created_by`) REFERENCES `tbl_employee` (`id`),
  CONSTRAINT `FKgfvnl4xbbqpk2jkcgvnuia22b` FOREIGN KEY (`reporter_id`) REFERENCES `tbl_employee` (`id`),
  CONSTRAINT `FKiqnyd5eg4a61h869vq8p99kad` FOREIGN KEY (`epic_id`) REFERENCES `tbl_epic` (`id`),
  CONSTRAINT `FKk8o0y2faarrusx9xw9o821cjd` FOREIGN KEY (`project_id`) REFERENCES `tbl_project` (`id`),
  CONSTRAINT `FKotjciwgacpf66udlsttai9u94` FOREIGN KEY (`parent_task_id`) REFERENCES `tbl_tasks` (`id`),
  CONSTRAINT `FKraxvdu7as5thahdr6chjxsh39` FOREIGN KEY (`assignee_id`) REFERENCES `tbl_employee` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_ticket` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `actual_completion_date` date DEFAULT NULL,
  `created_at` datetime(6) DEFAULT NULL,
  `description` varchar(2000) DEFAULT NULL,
  `end_date` date DEFAULT NULL,
  `is_active` bit(1) DEFAULT NULL,
  `start_date` date DEFAULT NULL,
  `status` enum('ASSIGNED','CANCELLED','COMPLETED','IN_PROGRESS','ON_HOLD','OPEN') NOT NULL,
  `title` varchar(200) NOT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  `created_by_id` bigint NOT NULL,
  `organisation_id` bigint NOT NULL,
  `project_id` bigint DEFAULT NULL,
  `actual_start_date` date DEFAULT NULL,
  `assigned_at` date DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_ticket_project` (`project_id`),
  KEY `idx_ticket_status` (`status`),
  KEY `FK7vox4u0coweh4i0u9dl6pyer1` (`created_by_id`),
  KEY `FKsvn49x2s12d6vqxh7ryaq92f0` (`organisation_id`),
  CONSTRAINT `FK7vox4u0coweh4i0u9dl6pyer1` FOREIGN KEY (`created_by_id`) REFERENCES `tbl_employee` (`id`),
  CONSTRAINT `FKcqxd2u9h909j041gpewwi6lbg` FOREIGN KEY (`project_id`) REFERENCES `tbl_project` (`id`),
  CONSTRAINT `FKsvn49x2s12d6vqxh7ryaq92f0` FOREIGN KEY (`organisation_id`) REFERENCES `tbl_organisation` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_ticket_activity` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) DEFAULT NULL,
  `description` varchar(1000) DEFAULT NULL,
  `type` enum('ASSIGNEES_UPDATED','ASSIGNEE_ADDED','ASSIGNEE_REMOVED','ATTACHMENT_UPLOADED','NOTE_ADDED','PICKED','STATUS_CHANGED','TASK_ADDED','TASK_COMPLETED','TICKET_CREATED','TICKET_DELETED','TICKET_PAUSED','TICKET_UPDATED') NOT NULL,
  `employee_id` bigint NOT NULL,
  `ticket_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  KEY `FKmvf4f17nr5kwhxd7acw195coi` (`employee_id`),
  KEY `FK6u1wri1nhc9dboeo6fhhmjjcp` (`ticket_id`),
  CONSTRAINT `FK6u1wri1nhc9dboeo6fhhmjjcp` FOREIGN KEY (`ticket_id`) REFERENCES `tbl_ticket` (`id`),
  CONSTRAINT `FKmvf4f17nr5kwhxd7acw195coi` FOREIGN KEY (`employee_id`) REFERENCES `tbl_employee` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_ticket_assignees` (
  `ticket_id` bigint NOT NULL,
  `employee_id` bigint NOT NULL,
  KEY `FK7yeky4dluj1twm5bb4131md32` (`employee_id`),
  KEY `FK2rpg0l5lc5r4r0x4vn9csdth` (`ticket_id`),
  CONSTRAINT `FK2rpg0l5lc5r4r0x4vn9csdth` FOREIGN KEY (`ticket_id`) REFERENCES `tbl_ticket` (`id`),
  CONSTRAINT `FK7yeky4dluj1twm5bb4131md32` FOREIGN KEY (`employee_id`) REFERENCES `tbl_employee` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_ticket_attachment` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `file_name` varchar(255) DEFAULT NULL,
  `file_sizekb` double DEFAULT NULL,
  `file_type` varchar(255) DEFAULT NULL,
  `file_url` varchar(255) DEFAULT NULL,
  `uploaded_at` datetime(6) DEFAULT NULL,
  `ticket_id` bigint NOT NULL,
  `uploaded_by` bigint DEFAULT NULL,
  `description` varchar(1000) DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `FK8g2idtke9gwcfs0yijhmytdad` (`ticket_id`),
  KEY `FKclbbd55y6ovcpavs8ocvvredi` (`uploaded_by`),
  CONSTRAINT `FK8g2idtke9gwcfs0yijhmytdad` FOREIGN KEY (`ticket_id`) REFERENCES `tbl_ticket` (`id`),
  CONSTRAINT `FKclbbd55y6ovcpavs8ocvvredi` FOREIGN KEY (`uploaded_by`) REFERENCES `tbl_employee` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_user` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `change_password_date` datetime(6) DEFAULT NULL,
  `change_password_hash` varchar(255) DEFAULT NULL,
  `email` varchar(255) NOT NULL,
  `is_active` bit(1) DEFAULT NULL,
  `last_login` datetime(6) DEFAULT NULL,
  `password_hash` varchar(255) NOT NULL,
  `employee_id` bigint DEFAULT NULL,
  `organisation_id` bigint NOT NULL,
  `org_role_id` bigint DEFAULT NULL,
  `system_role` enum('ACCOUNTANT','EMPLOYEE','ORG_ADMIN','SUPER_ADMIN','SYSTEM_ACCOUNT') DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKnpn1wf1yu1g5rjohbek375pp1` (`email`),
  UNIQUE KEY `UKmubxpgwm7scl1o18c5f43h4oe` (`employee_id`),
  KEY `FK3tqbgsiy864ie3wr9jv8bsu2b` (`organisation_id`),
  KEY `fk_user_org_role` (`org_role_id`),
  CONSTRAINT `FK3tqbgsiy864ie3wr9jv8bsu2b` FOREIGN KEY (`organisation_id`) REFERENCES `tbl_organisation` (`id`),
  CONSTRAINT `fk_user_org_role` FOREIGN KEY (`org_role_id`) REFERENCES `tbl_role` (`id`),
  CONSTRAINT `FKa2s4dt4bnkg9a89j0j0hf851v` FOREIGN KEY (`employee_id`) REFERENCES `tbl_employee` (`id`),
  CONSTRAINT `FKqyhp9ytkc0o8uapy1vtqmw350` FOREIGN KEY (`org_role_id`) REFERENCES `tbl_role` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_user_module` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `granted` bit(1) NOT NULL,
  `module_id` bigint NOT NULL,
  `user_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UK9uyh2al9m0267sc9en7nky9ys` (`user_id`,`module_id`),
  KEY `FKd4skcwloxqw3aj6q0yf2b2m3g` (`module_id`),
  CONSTRAINT `FKd4skcwloxqw3aj6q0yf2b2m3g` FOREIGN KEY (`module_id`) REFERENCES `tbl_module` (`id`),
  CONSTRAINT `FKpb5q2lvvbmg4rqpx5w8ikeb25` FOREIGN KEY (`user_id`) REFERENCES `tbl_user` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_vendor` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `address` varchar(255) DEFAULT NULL,
  `contact_person` varchar(255) DEFAULT NULL,
  `email` varchar(255) DEFAULT NULL,
  `gst_number` varchar(255) DEFAULT NULL,
  `name` varchar(255) NOT NULL,
  `phone` varchar(255) DEFAULT NULL,
  `organisation_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UK8o1lxs10lab9p5e296rjmkk1q` (`organisation_id`,`name`),
  CONSTRAINT `FKb681n3vovhmfh4jvxnytubwyc` FOREIGN KEY (`organisation_id`) REFERENCES `tbl_organisation` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `tbl_verification_token` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) DEFAULT NULL,
  `email` varchar(255) NOT NULL,
  `expires_at` datetime(6) NOT NULL,
  `token` varchar(255) NOT NULL,
  `used` bit(1) DEFAULT NULL,
  `organisation_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UK673au98gll5yqbk6e2mg5i95x` (`token`),
  KEY `FK6ed30n3dvmdr3gr5ordxkedxb` (`organisation_id`),
  CONSTRAINT `FK6ed30n3dvmdr3gr5ordxkedxb` FOREIGN KEY (`organisation_id`) REFERENCES `tbl_organisation` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `work_tasks` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `actual_hours` double DEFAULT NULL,
  `description` varchar(255) DEFAULT NULL,
  `due_date` datetime(6) DEFAULT NULL,
  `estimated_hours` double DEFAULT NULL,
  `priority` enum('HIGH','LOW','MEDIUM','URGENT') DEFAULT NULL,
  `status` enum('BACKLOG','DONE','IN_PROGRESS','REVIEW','TO_DO') DEFAULT NULL,
  `task_key` varchar(255) DEFAULT NULL,
  `title` varchar(255) DEFAULT NULL,
  `assignee_id` bigint DEFAULT NULL,
  `project_id` bigint DEFAULT NULL,
  `reporter_id` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `FK2ap43xgjnv23nfb24vyb13xmj` (`assignee_id`),
  KEY `FKnl9b83dy31dlrnbuw5sdj3s01` (`reporter_id`),
  CONSTRAINT `FK2ap43xgjnv23nfb24vyb13xmj` FOREIGN KEY (`assignee_id`) REFERENCES `tbl_employee` (`id`),
  CONSTRAINT `FKnl9b83dy31dlrnbuw5sdj3s01` FOREIGN KEY (`reporter_id`) REFERENCES `tbl_employee` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE OR REPLACE VIEW `vw_role_permission_summary` AS
select `r`.`id` AS `role_id`, `r`.`name` AS `role_name`, `r`.`organisation_id` AS `org_id`,
`o`.`name` AS `organisation_name`,
group_concat(`p`.`code` order by `p`.`code` ASC separator ', ') AS `permissions`
from (((`tbl_role_permission` `rp` join `tbl_role` `r` on((`rp`.`role_id` = `r`.`id`)))
join `tbl_permission` `p` on((`rp`.`permission_id` = `p`.`id`)))
left join `tbl_organisation` `o` on((`r`.`organisation_id` = `o`.`id`)))
group by `r`.`id`, `r`.`name`, `r`.`organisation_id`, `o`.`name`;

SET FOREIGN_KEY_CHECKS=1;
