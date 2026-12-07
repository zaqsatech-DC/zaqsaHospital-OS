-- =============================================================================
-- ZAQSA Hospital OS — Master MySQL Schema (migration 001)
-- Engine: InnoDB | Charset: utf8mb4 | Collation: utf8mb4_unicode_ci
-- Covers all 33 functional modules from the product blueprint
-- =============================================================================

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- =============================================================================
-- SECTION 1: PLATFORM & MULTI-TENANCY
-- =============================================================================

CREATE TABLE IF NOT EXISTS tenants (
    id            BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    uuid          CHAR(36) NOT NULL UNIQUE DEFAULT (UUID()),
    name          VARCHAR(200) NOT NULL,
    slug          VARCHAR(100) NOT NULL UNIQUE,
    plan          ENUM('STARTER','PROFESSIONAL','ENTERPRISE') NOT NULL DEFAULT 'STARTER',
    status        ENUM('PENDING','ACTIVE','SUSPENDED','TERMINATED') NOT NULL DEFAULT 'PENDING',
    contact_email VARCHAR(255) NOT NULL,
    contact_phone VARCHAR(20),
    address       TEXT,
    country_code  CHAR(2) NOT NULL DEFAULT 'IN',
    timezone      VARCHAR(50) NOT NULL DEFAULT 'Asia/Kolkata',
    created_at    DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted_at    DATETIME,
    INDEX idx_tenants_slug (slug),
    INDEX idx_tenants_status (status)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS branches (
    id              BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    uuid            CHAR(36) NOT NULL UNIQUE DEFAULT (UUID()),
    tenant_id       BIGINT UNSIGNED NOT NULL,
    name            VARCHAR(200) NOT NULL,
    code            VARCHAR(20) NOT NULL,
    address         TEXT,
    city            VARCHAR(100),
    state           VARCHAR(100),
    pincode         VARCHAR(10),
    phone           VARCHAR(20),
    email           VARCHAR(255),
    bed_capacity    SMALLINT UNSIGNED NOT NULL DEFAULT 0,
    is_active       TINYINT(1) NOT NULL DEFAULT 1,
    created_at      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    FOREIGN KEY (tenant_id) REFERENCES tenants(id),
    UNIQUE KEY uq_branch_tenant_code (tenant_id, code),
    INDEX idx_branches_tenant (tenant_id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS departments (
    id          BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    uuid        CHAR(36) NOT NULL UNIQUE DEFAULT (UUID()),
    branch_id   BIGINT UNSIGNED NOT NULL,
    name        VARCHAR(200) NOT NULL,
    code        VARCHAR(20) NOT NULL,
    type        ENUM('OPD','IPD','EMERGENCY','LAB','RADIOLOGY','PHARMACY','OT','ICU','ADMIN','SUPPORT') NOT NULL,
    head_staff_id BIGINT UNSIGNED,
    is_active   TINYINT(1) NOT NULL DEFAULT 1,
    created_at  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (branch_id) REFERENCES branches(id),
    UNIQUE KEY uq_dept_branch_code (branch_id, code),
    INDEX idx_dept_branch (branch_id)
) ENGINE=InnoDB;

-- =============================================================================
-- SECTION 2: IDENTITY & ACCESS (Auth Service)
-- =============================================================================

CREATE TABLE IF NOT EXISTS roles (
    id          BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    tenant_id   BIGINT UNSIGNED NOT NULL,
    name        VARCHAR(100) NOT NULL,
    slug        VARCHAR(100) NOT NULL,
    description TEXT,
    is_system   TINYINT(1) NOT NULL DEFAULT 0,
    created_at  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (tenant_id) REFERENCES tenants(id),
    UNIQUE KEY uq_role_tenant_slug (tenant_id, slug)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS permissions (
    id          BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    module      VARCHAR(100) NOT NULL,
    action      VARCHAR(100) NOT NULL,
    description VARCHAR(255),
    UNIQUE KEY uq_permission (module, action)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS role_permissions (
    role_id       BIGINT UNSIGNED NOT NULL,
    permission_id BIGINT UNSIGNED NOT NULL,
    PRIMARY KEY (role_id, permission_id),
    FOREIGN KEY (role_id) REFERENCES roles(id) ON DELETE CASCADE,
    FOREIGN KEY (permission_id) REFERENCES permissions(id) ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS users (
    id              BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    uuid            CHAR(36) NOT NULL UNIQUE DEFAULT (UUID()),
    tenant_id       BIGINT UNSIGNED NOT NULL,
    branch_id       BIGINT UNSIGNED,
    department_id   BIGINT UNSIGNED,
    employee_id     VARCHAR(50),
    full_name       VARCHAR(255) NOT NULL,
    email           VARCHAR(255),
    phone           VARCHAR(20),
    username        VARCHAR(100) NOT NULL,
    password_hash   VARCHAR(255) NOT NULL,
    mfa_secret      VARCHAR(255),
    mfa_enabled     TINYINT(1) NOT NULL DEFAULT 0,
    status          ENUM('ACTIVE','INACTIVE','LOCKED','INVITED') NOT NULL DEFAULT 'INVITED',
    last_login_at   DATETIME,
    password_changed_at DATETIME,
    created_at      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted_at      DATETIME,
    FOREIGN KEY (tenant_id) REFERENCES tenants(id),
    FOREIGN KEY (branch_id) REFERENCES branches(id),
    FOREIGN KEY (department_id) REFERENCES departments(id),
    UNIQUE KEY uq_user_tenant_username (tenant_id, username),
    INDEX idx_users_email (email),
    INDEX idx_users_phone (phone),
    INDEX idx_users_tenant (tenant_id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS user_roles (
    user_id   BIGINT UNSIGNED NOT NULL,
    role_id   BIGINT UNSIGNED NOT NULL,
    granted_by BIGINT UNSIGNED,
    granted_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (user_id, role_id),
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    FOREIGN KEY (role_id) REFERENCES roles(id) ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS refresh_tokens (
    id          BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    user_id     BIGINT UNSIGNED NOT NULL,
    token_hash  VARCHAR(255) NOT NULL UNIQUE,
    device_info VARCHAR(500),
    ip_address  VARCHAR(45),
    expires_at  DATETIME NOT NULL,
    revoked_at  DATETIME,
    created_at  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    INDEX idx_refresh_token (token_hash),
    INDEX idx_refresh_user (user_id)
) ENGINE=InnoDB;

-- SECTION 3..8 (Patient, Encounter, Appointment, EMR, IPD) managed with UUID/JPA-aligned schema


CREATE TABLE IF NOT EXISTS `admissions` (
  `id` binary(16) NOT NULL,
  `admission_number` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `admission_type` enum('DAYCARE','ELECTIVE','EMERGENCY','NEWBORN','TRANSFER_IN') COLLATE utf8mb4_unicode_ci NOT NULL,
  `admitted_at` datetime(6) NOT NULL,
  `admitted_by` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `attending_doctor_id` binary(16) NOT NULL,
  `branch_id` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `chief_complaint` text COLLATE utf8mb4_unicode_ci,
  `created_at` datetime(6) NOT NULL,
  `discharge_disposition` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `discharge_summary` text COLLATE utf8mb4_unicode_ci,
  `discharged_at` datetime(6) DEFAULT NULL,
  `discharged_by` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `encounter_id` binary(16) DEFAULT NULL,
  `expected_discharge_at` datetime(6) DEFAULT NULL,
  `notes` text COLLATE utf8mb4_unicode_ci,
  `patient_id` binary(16) NOT NULL,
  `patient_uhid` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `provisional_diagnosis` text COLLATE utf8mb4_unicode_ci,
  `status` enum('ADMITTED','DISCHARGED','EXPIRED','TRANSFERRED') COLLATE utf8mb4_unicode_ci NOT NULL,
  `tenant_id` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  `bed_id` binary(16) NOT NULL,
  `ward_id` binary(16) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `idx_admissions_number` (`tenant_id`,`admission_number`),
  KEY `idx_admissions_tenant_status` (`tenant_id`,`status`),
  KEY `idx_admissions_patient` (`tenant_id`,`patient_id`),
  KEY `FKbge98m8vnmk3fvlh1p9ljnmnm` (`bed_id`),
  KEY `FKa16aijircdtaw8hea9g0iei6d` (`ward_id`),
  CONSTRAINT `FKa16aijircdtaw8hea9g0iei6d` FOREIGN KEY (`ward_id`) REFERENCES `wards` (`id`),
  CONSTRAINT `FKbge98m8vnmk3fvlh1p9ljnmnm` FOREIGN KEY (`bed_id`) REFERENCES `beds` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE TABLE IF NOT EXISTS `appointment_slots` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `block_reason` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `booked_count` int NOT NULL,
  `branch_id` varchar(255) COLLATE utf8mb4_unicode_ci NOT NULL,
  `created_at` datetime(6) DEFAULT NULL,
  `created_by` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `department_id` bigint NOT NULL,
  `doctor_id` bigint NOT NULL,
  `end_time` time(6) NOT NULL,
  `is_blocked` bit(1) NOT NULL,
  `max_capacity` int NOT NULL,
  `slot_date` date NOT NULL,
  `slot_type` enum('EMERGENCY','FOLLOW_UP','REFERRAL','SCHEDULED','TELECONSULTATION','WALK_IN') COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `start_time` time(6) NOT NULL,
  `tenant_id` varchar(255) COLLATE utf8mb4_unicode_ci NOT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  `version` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_slot_doctor_date` (`doctor_id`,`slot_date`),
  KEY `idx_slot_tenant` (`tenant_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE TABLE IF NOT EXISTS `appointments` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `appointment_date` date NOT NULL,
  `appointment_number` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `appointment_type` enum('EMERGENCY','FOLLOW_UP','REFERRAL','SCHEDULED','TELECONSULTATION','WALK_IN') COLLATE utf8mb4_unicode_ci NOT NULL,
  `branch_id` varchar(255) COLLATE utf8mb4_unicode_ci NOT NULL,
  `cancellation_reason` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `checked_in_at` datetime(6) DEFAULT NULL,
  `chief_complaint` text COLLATE utf8mb4_unicode_ci,
  `completed_at` datetime(6) DEFAULT NULL,
  `created_at` datetime(6) DEFAULT NULL,
  `created_by` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `department_id` bigint NOT NULL,
  `department_name` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `doctor_id` bigint NOT NULL,
  `doctor_name` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `follow_up_of` bigint DEFAULT NULL,
  `is_urgent` bit(1) NOT NULL,
  `notes` text COLLATE utf8mb4_unicode_ci,
  `patient_id` bigint NOT NULL,
  `patient_uhid` varchar(255) COLLATE utf8mb4_unicode_ci NOT NULL,
  `referring_doctor_id` bigint DEFAULT NULL,
  `rescheduled_from` bigint DEFAULT NULL,
  `source` enum('CALL_CENTER','INTERNAL','MOBILE_APP','ONLINE_PORTAL','REFERRAL','WALK_IN') COLLATE utf8mb4_unicode_ci NOT NULL,
  `status` enum('CANCELLED','CHECKED_IN','COMPLETED','CONFIRMED','IN_PROGRESS','NO_SHOW','PENDING','RESCHEDULED') COLLATE utf8mb4_unicode_ci NOT NULL,
  `tenant_id` varchar(255) COLLATE utf8mb4_unicode_ci NOT NULL,
  `token_number` int DEFAULT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  `updated_by` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `version` bigint DEFAULT NULL,
  `slot_id` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKqwnib98dh4h1lxbfk1rgeb1e7` (`appointment_number`),
  KEY `idx_appt_patient` (`patient_id`),
  KEY `idx_appt_doctor_date` (`doctor_id`,`appointment_date`),
  KEY `idx_appt_tenant_dept` (`tenant_id`,`department_id`),
  KEY `idx_appt_status` (`status`),
  KEY `idx_appt_token` (`token_number`,`appointment_date`,`department_id`),
  KEY `FKmyaw0q6vm88nedh13msfjtvry` (`slot_id`),
  CONSTRAINT `FKmyaw0q6vm88nedh13msfjtvry` FOREIGN KEY (`slot_id`) REFERENCES `appointment_slots` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE TABLE IF NOT EXISTS `bed_transfers` (
  `id` binary(16) NOT NULL,
  `branch_id` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `created_at` datetime(6) NOT NULL,
  `reason` varchar(512) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `tenant_id` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `transferred_at` datetime(6) NOT NULL,
  `transferred_by` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `admission_id` binary(16) NOT NULL,
  `from_bed_id` binary(16) NOT NULL,
  `from_ward_id` binary(16) NOT NULL,
  `to_bed_id` binary(16) NOT NULL,
  `to_ward_id` binary(16) NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_bed_transfers_admission` (`tenant_id`,`admission_id`),
  KEY `idx_bed_transfers_time` (`transferred_at`),
  KEY `FK2fkw86021ypnqxh8tm3rq7qi0` (`admission_id`),
  KEY `FK30bfg4ngy4f6jur0obdbxnnfx` (`from_bed_id`),
  KEY `FKqlj5s73mbvysx5jkwkr8q67sd` (`from_ward_id`),
  KEY `FKf1b7dryb4dj0gq8fake9jb06c` (`to_bed_id`),
  KEY `FK9eyjb26yaeow5w847ih3w1nrt` (`to_ward_id`),
  CONSTRAINT `FK2fkw86021ypnqxh8tm3rq7qi0` FOREIGN KEY (`admission_id`) REFERENCES `admissions` (`id`),
  CONSTRAINT `FK30bfg4ngy4f6jur0obdbxnnfx` FOREIGN KEY (`from_bed_id`) REFERENCES `beds` (`id`),
  CONSTRAINT `FK9eyjb26yaeow5w847ih3w1nrt` FOREIGN KEY (`to_ward_id`) REFERENCES `wards` (`id`),
  CONSTRAINT `FKf1b7dryb4dj0gq8fake9jb06c` FOREIGN KEY (`to_bed_id`) REFERENCES `beds` (`id`),
  CONSTRAINT `FKqlj5s73mbvysx5jkwkr8q67sd` FOREIGN KEY (`from_ward_id`) REFERENCES `wards` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE TABLE IF NOT EXISTS `beds` (
  `id` binary(16) NOT NULL,
  `bed_number` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL,
  `bed_type` enum('CCU','DELUXE','GENERAL','ICU','ISOLATION','NICU','PICU','PRIVATE','SEMI_PRIVATE','STEP_DOWN') COLLATE utf8mb4_unicode_ci NOT NULL,
  `branch_id` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `cleaning_verified_by` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `created_at` datetime(6) NOT NULL,
  `current_admission_id` binary(16) DEFAULT NULL,
  `current_patient_id` binary(16) DEFAULT NULL,
  `daily_rate` decimal(12,2) DEFAULT NULL,
  `has_monitor` bit(1) NOT NULL,
  `has_oxygen` bit(1) NOT NULL,
  `has_ventilator` bit(1) NOT NULL,
  `is_active` bit(1) NOT NULL,
  `is_isolation` bit(1) NOT NULL,
  `last_cleaned_at` datetime(6) DEFAULT NULL,
  `reserved_by` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `reserved_until` datetime(6) DEFAULT NULL,
  `room_number` varchar(32) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `status` enum('AVAILABLE','BEING_CLEANED','MAINTENANCE','OCCUPIED','RESERVED') COLLATE utf8mb4_unicode_ci NOT NULL,
  `tenant_id` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  `version` bigint DEFAULT NULL,
  `ward_id` binary(16) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `idx_beds_number_ward` (`ward_id`,`bed_number`),
  KEY `idx_beds_tenant_status` (`tenant_id`,`status`),
  KEY `idx_beds_ward_status` (`ward_id`,`status`),
  CONSTRAINT `FKccoswfceny9biqfp1jkcpcrqy` FOREIGN KEY (`ward_id`) REFERENCES `wards` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE TABLE IF NOT EXISTS `clinical_notes` (
  `id` binary(16) NOT NULL,
  `amended_from_note_id` binary(16) DEFAULT NULL,
  `amendment_reason` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `assessment` text COLLATE utf8mb4_unicode_ci,
  `author_id` binary(16) NOT NULL,
  `content` text COLLATE utf8mb4_unicode_ci,
  `created_at` datetime(6) NOT NULL,
  `document_object_key` varchar(512) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `encounter_id` binary(16) NOT NULL,
  `is_current` bit(1) NOT NULL,
  `is_signed` bit(1) NOT NULL,
  `note_group_id` binary(16) NOT NULL,
  `note_type` enum('CONSULTATION','DISCHARGE_SUMMARY','EMERGENCY','NURSING','PROCEDURE','PROGRESS','SOAP') COLLATE utf8mb4_unicode_ci NOT NULL,
  `objective` text COLLATE utf8mb4_unicode_ci,
  `plan` text COLLATE utf8mb4_unicode_ci,
  `signature_hash` varchar(256) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `signed_at` datetime(6) DEFAULT NULL,
  `signed_by` binary(16) DEFAULT NULL,
  `subjective` text COLLATE utf8mb4_unicode_ci,
  `tenant_id` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `version` int NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_notes_tenant_encounter` (`tenant_id`,`encounter_id`),
  KEY `idx_notes_group_current` (`tenant_id`,`note_group_id`,`is_current`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE TABLE IF NOT EXISTS `diagnoses` (
  `id` binary(16) NOT NULL,
  `created_at` datetime(6) NOT NULL,
  `description` varchar(500) COLLATE utf8mb4_unicode_ci NOT NULL,
  `diagnosed_at` datetime(6) NOT NULL,
  `diagnosed_by` binary(16) NOT NULL,
  `diagnosis_type` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL,
  `encounter_id` binary(16) NOT NULL,
  `icd10_code` varchar(20) COLLATE utf8mb4_unicode_ci NOT NULL,
  `is_primary` bit(1) NOT NULL,
  `notes` varchar(1000) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `patient_id` binary(16) DEFAULT NULL,
  `tenant_id` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_diagnoses_tenant_encounter` (`tenant_id`,`encounter_id`),
  KEY `idx_diagnoses_icd10` (`icd10_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE TABLE IF NOT EXISTS `encounter_charges` (
  `id` binary(16) NOT NULL,
  `billed` bit(1) NOT NULL,
  `branch_id` binary(16) NOT NULL,
  `category` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `created_at` datetime(6) NOT NULL,
  `discount_amount` decimal(12,2) NOT NULL,
  `discount_approved_by` binary(16) DEFAULT NULL,
  `discount_percent` decimal(5,2) NOT NULL,
  `discount_reason` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `encounter_id` binary(16) NOT NULL,
  `invoice_id` binary(16) DEFAULT NULL,
  `net_amount` decimal(12,2) NOT NULL,
  `patient_id` binary(16) NOT NULL,
  `posted_by` binary(16) NOT NULL,
  `quantity` int NOT NULL,
  `service_code` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `service_name` varchar(255) COLLATE utf8mb4_unicode_ci NOT NULL,
  `tax_amount` decimal(12,2) NOT NULL,
  `tenant_id` binary(16) NOT NULL,
  `unit_price` decimal(12,2) NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_charge_tenant_encounter` (`tenant_id`,`encounter_id`),
  KEY `idx_charge_invoice` (`invoice_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE TABLE IF NOT EXISTS `encounters` (
  `id` binary(16) NOT NULL,
  `appointment_id` binary(16) DEFAULT NULL,
  `attending_doctor_id` binary(16) NOT NULL,
  `branch_id` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `cancellation_reason` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `chief_complaint` varchar(1000) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `closed_at` datetime(6) DEFAULT NULL,
  `closed_by` binary(16) DEFAULT NULL,
  `created_at` datetime(6) NOT NULL,
  `department_id` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `encounter_type` enum('DAYCARE','EMERGENCY','IPD','OPD','TELEMEDICINE') COLLATE utf8mb4_unicode_ci NOT NULL,
  `opened_at` datetime(6) NOT NULL,
  `patient_id` binary(16) DEFAULT NULL,
  `status` enum('CANCELLED','CLOSED','IN_PROGRESS','OPEN') COLLATE utf8mb4_unicode_ci NOT NULL,
  `temporary_patient_ref` varchar(100) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `tenant_id` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `triage_level` varchar(32) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `updated_at` datetime(6) NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_encounters_tenant_patient` (`tenant_id`,`patient_id`),
  KEY `idx_encounters_tenant_status` (`tenant_id`,`status`),
  KEY `idx_encounters_doctor` (`tenant_id`,`attending_doctor_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE TABLE IF NOT EXISTS `insurance_claims` (
  `id` binary(16) NOT NULL,
  `approved_amount` decimal(12,2) DEFAULT NULL,
  `branch_id` binary(16) NOT NULL,
  `claim_number` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `claimed_amount` decimal(12,2) NOT NULL,
  `created_at` datetime(6) NOT NULL,
  `created_by` binary(16) NOT NULL,
  `invoice_id` binary(16) NOT NULL,
  `patient_id` binary(16) NOT NULL,
  `payer_id` binary(16) NOT NULL,
  `policy_number` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `policy_verified` bit(1) NOT NULL,
  `reconciled_at` datetime(6) DEFAULT NULL,
  `rejection_reason` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `settled_amount` decimal(12,2) DEFAULT NULL,
  `status` enum('APPROVED','DRAFT','PARTIALLY_APPROVED','PRE_AUTH_APPROVED','PRE_AUTH_REJECTED','PRE_AUTH_REQUESTED','REJECTED','SETTLED','SUBMITTED','UNDER_REVIEW') COLLATE utf8mb4_unicode_ci NOT NULL,
  `submitted_at` datetime(6) DEFAULT NULL,
  `tenant_id` binary(16) NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_claim_tenant_number` (`tenant_id`,`claim_number`),
  KEY `idx_claim_tenant_invoice` (`tenant_id`,`invoice_id`),
  KEY `idx_claim_tenant_status` (`tenant_id`,`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE TABLE IF NOT EXISTS `insurance_payers` (
  `id` binary(16) NOT NULL,
  `active` bit(1) NOT NULL,
  `contact_email` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `contact_phone` varchar(32) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `created_at` datetime(6) NOT NULL,
  `payer_code` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `payer_name` varchar(255) COLLATE utf8mb4_unicode_ci NOT NULL,
  `payer_type` enum('CHARITY','CORPORATE','GOVERNMENT','INSURANCE','SELF_PAY') COLLATE utf8mb4_unicode_ci NOT NULL,
  `tenant_id` binary(16) NOT NULL,
  `tpa_name` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `updated_at` datetime(6) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_payer_tenant_code` (`tenant_id`,`payer_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE TABLE IF NOT EXISTS `invoices` (
  `id` binary(16) NOT NULL,
  `balance_due` decimal(12,2) NOT NULL,
  `branch_id` binary(16) NOT NULL,
  `cancellation_reason` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `cancelled_at` datetime(6) DEFAULT NULL,
  `clinical_closed` bit(1) NOT NULL,
  `created_at` datetime(6) NOT NULL,
  `created_by` binary(16) NOT NULL,
  `currency` varchar(3) COLLATE utf8mb4_unicode_ci NOT NULL,
  `discount_amount` decimal(12,2) NOT NULL,
  `due_at` datetime(6) DEFAULT NULL,
  `encounter_id` binary(16) NOT NULL,
  `financial_closed` bit(1) NOT NULL,
  `gross_amount` decimal(12,2) NOT NULL,
  `invoice_number` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `invoice_type` enum('DIAGNOSTIC','EMERGENCY','IPD','OPD','PACKAGE','PHARMACY') COLLATE utf8mb4_unicode_ci NOT NULL,
  `issued_at` datetime(6) NOT NULL,
  `net_amount` decimal(12,2) NOT NULL,
  `paid_amount` decimal(12,2) NOT NULL,
  `patient_id` binary(16) NOT NULL,
  `payer_type` enum('CHARITY','CORPORATE','GOVERNMENT','INSURANCE','SELF_PAY') COLLATE utf8mb4_unicode_ci NOT NULL,
  `status` enum('CANCELLED','DRAFT','FINANCIALLY_CLOSED','ISSUED','PAID','PARTIALLY_PAID','REFUNDED') COLLATE utf8mb4_unicode_ci NOT NULL,
  `tax_amount` decimal(12,2) NOT NULL,
  `tenant_id` binary(16) NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_invoice_tenant_number` (`tenant_id`,`invoice_number`),
  KEY `idx_invoice_tenant_encounter` (`tenant_id`,`encounter_id`),
  KEY `idx_invoice_tenant_patient` (`tenant_id`,`patient_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE TABLE IF NOT EXISTS `medication_administrations` (
  `id` binary(16) NOT NULL,
  `administered_at` datetime(6) DEFAULT NULL,
  `administered_by` binary(16) DEFAULT NULL,
  `created_at` datetime(6) NOT NULL,
  `dose_given` decimal(10,3) DEFAULT NULL,
  `dose_unit` varchar(32) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `encounter_id` binary(16) NOT NULL,
  `escalated` bit(1) NOT NULL,
  `escalated_at` datetime(6) DEFAULT NULL,
  `medication_order_id` binary(16) NOT NULL,
  `notes` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `scheduled_at` datetime(6) NOT NULL,
  `status` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL,
  `tenant_id` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_med_admin_order` (`tenant_id`,`medication_order_id`),
  KEY `idx_med_admin_scheduled` (`tenant_id`,`status`,`scheduled_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE TABLE IF NOT EXISTS `medication_orders` (
  `id` binary(16) NOT NULL,
  `created_at` datetime(6) NOT NULL,
  `discontinue_reason` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `discontinued_at` datetime(6) DEFAULT NULL,
  `discontinued_by` binary(16) DEFAULT NULL,
  `dose` decimal(10,3) NOT NULL,
  `dose_unit` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL,
  `drug_name` varchar(255) COLLATE utf8mb4_unicode_ci NOT NULL,
  `duration_days` int DEFAULT NULL,
  `encounter_id` binary(16) NOT NULL,
  `end_date` datetime(6) DEFAULT NULL,
  `frequency` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `generic_name` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `held_at` datetime(6) DEFAULT NULL,
  `held_by` binary(16) DEFAULT NULL,
  `hold_reason` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `instructions` varchar(1000) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `ordered_at` datetime(6) NOT NULL,
  `ordered_by` binary(16) NOT NULL,
  `patient_id` binary(16) DEFAULT NULL,
  `quantity` int DEFAULT NULL,
  `route` enum('IM','INHALATION','IV','NASAL','OPHTHALMIC','ORAL','OTIC','RECTAL','SC','SUBLINGUAL','TOPICAL') COLLATE utf8mb4_unicode_ci NOT NULL,
  `rxnorm_code` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `start_date` datetime(6) DEFAULT NULL,
  `status` enum('ACTIVE','CANCELLED','COMPLETED','DISCONTINUED','ON_HOLD') COLLATE utf8mb4_unicode_ci NOT NULL,
  `tenant_id` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_med_orders_tenant_encounter` (`tenant_id`,`encounter_id`),
  KEY `idx_med_orders_status` (`tenant_id`,`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE TABLE IF NOT EXISTS `operation_theatres` (
  `id` binary(16) NOT NULL,
  `branch_id` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `created_at` datetime(6) NOT NULL,
  `floor` varchar(32) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `has_laminar_flow` bit(1) NOT NULL,
  `is_active` bit(1) NOT NULL,
  `name` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `specialty` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `tenant_id` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `theatre_code` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `idx_ot_code` (`tenant_id`,`theatre_code`),
  KEY `idx_ot_tenant_branch` (`tenant_id`,`branch_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE TABLE IF NOT EXISTS `patient_allergies` (
  `id` varchar(36) COLLATE utf8mb4_unicode_ci NOT NULL,
  `is_active` bit(1) NOT NULL,
  `allergen_code` varchar(50) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `allergen_name` varchar(150) COLLATE utf8mb4_unicode_ci NOT NULL,
  `allergen_type` enum('DRUG','ENVIRONMENT','FOOD','LATEX','OTHER') COLLATE utf8mb4_unicode_ci NOT NULL,
  `created_at` datetime(6) NOT NULL,
  `notes` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `onset_date` date DEFAULT NULL,
  `reaction` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `recorded_by` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `severity` enum('LIFE_THREATENING','MILD','MODERATE','SEVERE') COLLATE utf8mb4_unicode_ci NOT NULL,
  `tenant_id` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  `verification_status` enum('CONFIRMED','REFUTED','RESOLVED','SUSPECTED') COLLATE utf8mb4_unicode_ci NOT NULL,
  `patient_id` varchar(36) COLLATE utf8mb4_unicode_ci NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_allergies_tenant_patient` (`tenant_id`,`patient_id`),
  KEY `FKklnsfdi730wjhwd6g2uynyg32` (`patient_id`),
  CONSTRAINT `FKklnsfdi730wjhwd6g2uynyg32` FOREIGN KEY (`patient_id`) REFERENCES `patients` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE TABLE IF NOT EXISTS `patient_consents` (
  `id` varchar(36) COLLATE utf8mb4_unicode_ci NOT NULL,
  `consent_type` enum('ANESTHESIA','DATA_SHARING_ABDM','DOCUMENT_STORAGE','GENERAL_TREATMENT','MARKETING','ORGAN_DONATION','PATIENT_PHOTO','RESEARCH','SURGICAL_PROCEDURE','TELEMEDICINE') COLLATE utf8mb4_unicode_ci NOT NULL,
  `created_at` datetime(6) NOT NULL,
  `document_url` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `expires_at` datetime(6) DEFAULT NULL,
  `granted_at` datetime(6) NOT NULL,
  `ip_address` varchar(45) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `policy_version` varchar(30) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `purpose` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `revocation_reason` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `revoked_at` datetime(6) DEFAULT NULL,
  `signed_by` varchar(150) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `status` enum('EXPIRED','GRANTED','PENDING','REVOKED') COLLATE utf8mb4_unicode_ci NOT NULL,
  `tenant_id` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  `witness_name` varchar(150) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `patient_id` varchar(36) COLLATE utf8mb4_unicode_ci NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_consents_tenant_patient` (`tenant_id`,`patient_id`),
  KEY `idx_consents_type_status` (`tenant_id`,`consent_type`,`status`),
  KEY `FKgpjllovsy5tb9j7u45w9odc3d` (`patient_id`),
  CONSTRAINT `FKgpjllovsy5tb9j7u45w9odc3d` FOREIGN KEY (`patient_id`) REFERENCES `patients` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE TABLE IF NOT EXISTS `patient_documents` (
  `id` varchar(36) COLLATE utf8mb4_unicode_ci NOT NULL,
  `is_active` bit(1) NOT NULL,
  `content_type` varchar(120) COLLATE utf8mb4_unicode_ci NOT NULL,
  `created_at` datetime(6) NOT NULL,
  `document_type` enum('ABHA_CARD','CLINICAL_RECORD','CONSENT_FORM','ID_PROOF','INSURANCE_CARD','OTHER','PATIENT_PHOTO','REFERRAL_LETTER') COLLATE utf8mb4_unicode_ci NOT NULL,
  `file_name` varchar(255) COLLATE utf8mb4_unicode_ci NOT NULL,
  `file_size` bigint NOT NULL,
  `notes` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `object_key` varchar(500) COLLATE utf8mb4_unicode_ci NOT NULL,
  `tenant_id` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `title` varchar(200) COLLATE utf8mb4_unicode_ci NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  `uploaded_by` varchar(100) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `patient_id` varchar(36) COLLATE utf8mb4_unicode_ci NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_docs_tenant_patient` (`tenant_id`,`patient_id`),
  KEY `idx_docs_tenant_type` (`tenant_id`,`document_type`),
  KEY `FKp79ws4v6evvpkfv9il1rxcemc` (`patient_id`),
  CONSTRAINT `FKp79ws4v6evvpkfv9il1rxcemc` FOREIGN KEY (`patient_id`) REFERENCES `patients` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE TABLE IF NOT EXISTS `patient_merge_audits` (
  `id` varchar(36) COLLATE utf8mb4_unicode_ci NOT NULL,
  `created_at` datetime(6) NOT NULL,
  `merged_by` varchar(100) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `reason` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `source_patient_id` varchar(36) COLLATE utf8mb4_unicode_ci NOT NULL,
  `source_uhid` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL,
  `target_patient_id` varchar(36) COLLATE utf8mb4_unicode_ci NOT NULL,
  `target_uhid` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL,
  `tenant_id` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `transferred_allergies` int NOT NULL,
  `transferred_consents` int NOT NULL,
  `transferred_documents` int NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_merge_tenant_target` (`tenant_id`,`target_patient_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE TABLE IF NOT EXISTS `patient_proxies` (
  `id` varchar(36) COLLATE utf8mb4_unicode_ci NOT NULL,
  `access_level` enum('BILLING_ONLY','EMERGENCY_ONLY','FULL','MEDICAL_RECORDS_ONLY') COLLATE utf8mb4_unicode_ci NOT NULL,
  `is_active` bit(1) NOT NULL,
  `created_at` datetime(6) NOT NULL,
  `email` varchar(150) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `id_proof_number` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `id_proof_type` varchar(50) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `phone` varchar(20) COLLATE utf8mb4_unicode_ci NOT NULL,
  `is_primary_decision_maker` bit(1) NOT NULL,
  `proxy_name` varchar(150) COLLATE utf8mb4_unicode_ci NOT NULL,
  `relationship` varchar(50) COLLATE utf8mb4_unicode_ci NOT NULL,
  `tenant_id` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  `valid_from` datetime(6) DEFAULT NULL,
  `valid_until` datetime(6) DEFAULT NULL,
  `patient_id` varchar(36) COLLATE utf8mb4_unicode_ci NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_proxies_tenant_patient` (`tenant_id`,`patient_id`),
  KEY `FKpmd923h7vsxv8eqn151v8vu5d` (`patient_id`),
  CONSTRAINT `FKpmd923h7vsxv8eqn151v8vu5d` FOREIGN KEY (`patient_id`) REFERENCES `patients` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE TABLE IF NOT EXISTS `patient_registration_configs` (
  `id` varchar(36) COLLATE utf8mb4_unicode_ci NOT NULL,
  `address_mode` enum('CITY_ONLY','OPTIONAL','REQUIRED') COLLATE utf8mb4_unicode_ci NOT NULL,
  `allow_estimated_age` bit(1) NOT NULL,
  `default_age_unit` enum('DAYS','MONTHS','WEEKS','YEARS') COLLATE utf8mb4_unicode_ci NOT NULL,
  `default_country` varchar(100) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `default_language` varchar(50) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `require_photo_consent` bit(1) NOT NULL,
  `supported_languages` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `tenant_id` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `idx_reg_cfg_tenant` (`tenant_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE TABLE IF NOT EXISTS `patients` (
  `id` varchar(36) COLLATE utf8mb4_unicode_ci NOT NULL,
  `abha_address` varchar(100) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `abha_number` varchar(32) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `is_abha_verified` bit(1) NOT NULL,
  `address_line1` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `address_line2` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `is_age_estimated` bit(1) NOT NULL,
  `allergy_status` enum('KNOWN','NONE_KNOWN','UNKNOWN') COLLATE utf8mb4_unicode_ci NOT NULL,
  `alternate_phone` varchar(20) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `blood_group` varchar(10) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `is_blood_group_verified` bit(1) NOT NULL,
  `blood_group_verified_at` datetime(6) DEFAULT NULL,
  `blood_group_verified_by` varchar(100) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `branch_id` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `city` varchar(100) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `country` varchar(100) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `created_at` datetime(6) NOT NULL,
  `created_by` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `date_of_birth` date DEFAULT NULL,
  `is_deceased` bit(1) NOT NULL,
  `deceased_at` datetime(6) DEFAULT NULL,
  `email` varchar(150) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `emergency_contact_name` varchar(150) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `emergency_contact_phone` varchar(20) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `emergency_contact_relation` varchar(50) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `estimated_age` int DEFAULT NULL,
  `estimated_age_unit` enum('DAYS','MONTHS','WEEKS','YEARS') COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `first_name` varchar(100) COLLATE utf8mb4_unicode_ci NOT NULL,
  `gender` enum('FEMALE','MALE','OTHER','UNKNOWN') COLLATE utf8mb4_unicode_ci NOT NULL,
  `guardian_name` varchar(150) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `guardian_phone` varchar(20) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `guardian_relation` varchar(50) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `insurance_group_number` varchar(80) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `insurance_policy_number` varchar(80) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `insurance_provider` varchar(150) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `insurance_valid_until` date DEFAULT NULL,
  `last_name` varchar(100) COLLATE utf8mb4_unicode_ci NOT NULL,
  `marital_status` varchar(30) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `merged_at` datetime(6) DEFAULT NULL,
  `merged_by` varchar(100) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `merged_into_patient_id` varchar(36) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `middle_name` varchar(100) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `national_id_number` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `national_id_type` varchar(50) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `nationality` varchar(80) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `occupation` varchar(100) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `phone` varchar(20) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `is_phone_unavailable` bit(1) NOT NULL,
  `phone_unavailable_reason` varchar(120) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `photo_url` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `postal_code` varchar(20) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `preferred_language` varchar(50) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `state` varchar(100) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `status` enum('ACTIVE','DECEASED','INACTIVE','MERGED') COLLATE utf8mb4_unicode_ci NOT NULL,
  `is_temporary_emergency` bit(1) NOT NULL,
  `temporary_identifier` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `tenant_id` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `uhid` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  `updated_by` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `version` bigint DEFAULT NULL,
  `is_vip` bit(1) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `idx_patients_tenant_uhid` (`tenant_id`,`uhid`),
  KEY `idx_patients_tenant_phone` (`tenant_id`,`phone`),
  KEY `idx_patients_tenant_name` (`tenant_id`,`last_name`,`first_name`),
  KEY `idx_patients_tenant_abha` (`tenant_id`,`abha_number`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE TABLE IF NOT EXISTS `payments` (
  `id` binary(16) NOT NULL,
  `amount` decimal(12,2) NOT NULL,
  `branch_id` binary(16) NOT NULL,
  `created_at` datetime(6) NOT NULL,
  `idempotency_key` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `invoice_id` binary(16) NOT NULL,
  `notes` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `parent_payment_id` binary(16) DEFAULT NULL,
  `patient_id` binary(16) NOT NULL,
  `payment_method` enum('BANK_TRANSFER','CARD','CASH','CHEQUE','INSURANCE_SETTLEMENT','UPI','WALLET') COLLATE utf8mb4_unicode_ci NOT NULL,
  `received_by` binary(16) NOT NULL,
  `reference_number` varchar(128) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `is_refund` bit(1) NOT NULL,
  `status` enum('COMPLETED','FAILED','REFUNDED','REVERSED') COLLATE utf8mb4_unicode_ci NOT NULL,
  `tenant_id` binary(16) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_payment_idempotency_key` (`tenant_id`,`idempotency_key`),
  KEY `idx_payment_tenant_invoice` (`tenant_id`,`invoice_id`),
  KEY `idx_payment_tenant_created` (`tenant_id`,`created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE TABLE IF NOT EXISTS `surgery_schedules` (
  `id` binary(16) NOT NULL,
  `actual_end` datetime(6) DEFAULT NULL,
  `actual_start` datetime(6) DEFAULT NULL,
  `anesthesia_type` enum('EPIDURAL','GENERAL','LOCAL','REGIONAL','SEDATION','SPINAL') COLLATE utf8mb4_unicode_ci NOT NULL,
  `anesthesiologist_id` binary(16) DEFAULT NULL,
  `branch_id` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `checklist_completed` bit(1) NOT NULL,
  `checklist_verified_at` datetime(6) DEFAULT NULL,
  `checklist_verified_by` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `created_at` datetime(6) NOT NULL,
  `lead_surgeon_id` binary(16) NOT NULL,
  `patient_id` binary(16) NOT NULL,
  `post_op_notes` text COLLATE utf8mb4_unicode_ci,
  `pre_op_notes` text COLLATE utf8mb4_unicode_ci,
  `procedure_code` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `procedure_name` varchar(256) COLLATE utf8mb4_unicode_ci NOT NULL,
  `scheduled_end` datetime(6) NOT NULL,
  `scheduled_start` datetime(6) NOT NULL,
  `sign_in_completed` bit(1) NOT NULL,
  `sign_out_completed` bit(1) NOT NULL,
  `status` enum('CANCELLED','COMPLETED','IN_PROGRESS','POSTPONED','POST_OP','PRE_OP','SCHEDULED') COLLATE utf8mb4_unicode_ci NOT NULL,
  `tenant_id` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `time_out_completed` bit(1) NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  `admission_id` binary(16) DEFAULT NULL,
  `theatre_id` binary(16) NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_surgery_tenant_status` (`tenant_id`,`status`),
  KEY `idx_surgery_theatre_time` (`theatre_id`,`scheduled_start`,`scheduled_end`),
  KEY `idx_surgery_admission` (`admission_id`),
  CONSTRAINT `FK8ra6edm6iuda5hj8lamocmdem` FOREIGN KEY (`admission_id`) REFERENCES `admissions` (`id`),
  CONSTRAINT `FKeas8fvte0q9kcbbkh0pyxyus2` FOREIGN KEY (`theatre_id`) REFERENCES `operation_theatres` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE TABLE IF NOT EXISTS `tariffs` (
  `id` binary(16) NOT NULL,
  `active` bit(1) NOT NULL,
  `base_price` decimal(12,2) NOT NULL,
  `branch_id` binary(16) DEFAULT NULL,
  `category` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `created_at` datetime(6) NOT NULL,
  `currency` varchar(3) COLLATE utf8mb4_unicode_ci NOT NULL,
  `effective_from` date NOT NULL,
  `effective_to` date DEFAULT NULL,
  `payer_type` enum('CHARITY','CORPORATE','GOVERNMENT','INSURANCE','SELF_PAY') COLLATE utf8mb4_unicode_ci NOT NULL,
  `service_code` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `service_name` varchar(255) COLLATE utf8mb4_unicode_ci NOT NULL,
  `tax_percent` decimal(5,2) NOT NULL,
  `tenant_id` binary(16) NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_tariff_tenant_code_cat_payer` (`tenant_id`,`service_code`,`category`,`payer_type`),
  KEY `idx_tariff_tenant_code` (`tenant_id`,`service_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE TABLE IF NOT EXISTS `vitals` (
  `id` binary(16) NOT NULL,
  `blood_glucose_mg_dl` decimal(6,2) DEFAULT NULL,
  `created_at` datetime(6) NOT NULL,
  `critical_flags` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `diastolic_bp` int DEFAULT NULL,
  `encounter_id` binary(16) NOT NULL,
  `heart_rate_bpm` int DEFAULT NULL,
  `height_cm` decimal(5,2) DEFAULT NULL,
  `is_critical` bit(1) NOT NULL,
  `notes` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `pain_score` int DEFAULT NULL,
  `patient_id` binary(16) DEFAULT NULL,
  `recorded_at` datetime(6) NOT NULL,
  `recorded_by` binary(16) NOT NULL,
  `respiratory_rate` int DEFAULT NULL,
  `spo2_percent` int DEFAULT NULL,
  `systolic_bp` int DEFAULT NULL,
  `temperature_c` decimal(4,1) DEFAULT NULL,
  `tenant_id` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `weight_kg` decimal(5,2) DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_vitals_tenant_encounter` (`tenant_id`,`encounter_id`),
  KEY `idx_vitals_recorded_at` (`recorded_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE TABLE IF NOT EXISTS `wards` (
  `id` binary(16) NOT NULL,
  `branch_id` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `building` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `created_at` datetime(6) NOT NULL,
  `department_id` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `floor` varchar(32) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `is_active` bit(1) NOT NULL,
  `name` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `nursing_station_phone` varchar(32) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `tenant_id` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `total_capacity` int NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  `ward_code` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL,
  `ward_type` enum('CARDIAC','GENERAL','ICU','ISOLATION','MATERNITY','MEDICAL','NICU','ONCOLOGY','ORTHOPEDIC','PEDIATRIC','SURGICAL') COLLATE utf8mb4_unicode_ci NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `idx_wards_code` (`tenant_id`,`ward_code`),
  KEY `idx_wards_tenant_branch` (`tenant_id`,`branch_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;



-- =============================================================================
-- SECTION 9: DIAGNOSTIC ORDERS — LAB (Module 11)
-- =============================================================================

CREATE TABLE IF NOT EXISTS lab_tests_master (
    id              BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    tenant_id       BIGINT UNSIGNED NOT NULL,
    name            VARCHAR(255) NOT NULL,
    code            VARCHAR(50) NOT NULL,
    category        VARCHAR(100),
    specimen_type   VARCHAR(100),
    normal_range    VARCHAR(255),
    unit            VARCHAR(50),
    tat_hours       TINYINT UNSIGNED,
    price           DECIMAL(10,2),
    is_active       TINYINT(1) NOT NULL DEFAULT 1,
    UNIQUE KEY uq_lab_test_tenant_code (tenant_id, code),
    FOREIGN KEY (tenant_id) REFERENCES tenants(id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS lab_orders (
    id              BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    uuid            CHAR(36) NOT NULL UNIQUE DEFAULT (UUID()),
    encounter_id    BIGINT UNSIGNED NOT NULL,
    patient_id      BIGINT UNSIGNED NOT NULL,
    test_id         BIGINT UNSIGNED NOT NULL,
    priority        ENUM('ROUTINE','URGENT','STAT') NOT NULL DEFAULT 'ROUTINE',
    status          ENUM('ORDERED','SAMPLE_COLLECTED','IN_PROCESS','RESULTED','APPROVED','RELEASED','CANCELLED') NOT NULL DEFAULT 'ORDERED',
    ordered_by      BIGINT UNSIGNED NOT NULL,
    ordered_at      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    collection_time DATETIME,
    barcode         VARCHAR(50),
    specimen        VARCHAR(100),
    clinical_info   TEXT,
    FOREIGN KEY (test_id) REFERENCES lab_tests_master(id),
    INDEX idx_lab_order_encounter (encounter_id),
    INDEX idx_lab_order_patient (patient_id),
    INDEX idx_lab_order_status (status),
    INDEX idx_lab_barcode (barcode)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS lab_results (
    id              BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    order_id        BIGINT UNSIGNED NOT NULL,
    parameter_name  VARCHAR(255) NOT NULL,
    result_value    VARCHAR(255),
    unit            VARCHAR(50),
    normal_range    VARCHAR(255),
    is_abnormal     TINYINT(1) NOT NULL DEFAULT 0,
    is_critical     TINYINT(1) NOT NULL DEFAULT 0,
    critical_acknowledged_by BIGINT UNSIGNED,
    critical_acknowledged_at DATETIME,
    entered_by      BIGINT UNSIGNED,
    entered_at      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    verified_by     BIGINT UNSIGNED,
    verified_at     DATETIME,
    approved_by     BIGINT UNSIGNED,
    approved_at     DATETIME,
    report_url      VARCHAR(500),
    FOREIGN KEY (order_id) REFERENCES lab_orders(id) ON DELETE CASCADE,
    INDEX idx_result_order (order_id)
) ENGINE=InnoDB;

-- =============================================================================
-- SECTION 10: RADIOLOGY RIS/PACS (Module 12)
-- =============================================================================

CREATE TABLE IF NOT EXISTS radiology_orders (
    id              BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    uuid            CHAR(36) NOT NULL UNIQUE DEFAULT (UUID()),
    encounter_id    BIGINT UNSIGNED NOT NULL,
    patient_id      BIGINT UNSIGNED NOT NULL,
    modality        ENUM('X_RAY','CT','MRI','USG','MAMMOGRAPHY','PET','FLUOROSCOPY','DEXA','ECHO','ECG','EEG') NOT NULL,
    study_description VARCHAR(500) NOT NULL,
    indication      TEXT,
    priority        ENUM('ROUTINE','URGENT','STAT') NOT NULL DEFAULT 'ROUTINE',
    status          ENUM('ORDERED','SCHEDULED','SAFETY_CHECKED','ACQUIRED','REPORTED','SIGNED','RELEASED','CANCELLED') NOT NULL DEFAULT 'ORDERED',
    accession_number VARCHAR(50),
    scheduled_at    DATETIME,
    acquired_at     DATETIME,
    ordered_by      BIGINT UNSIGNED NOT NULL,
    ordered_at      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    radiologist_id  BIGINT UNSIGNED,
    contraindications TEXT,
    INDEX idx_rad_order_encounter (encounter_id),
    INDEX idx_rad_order_status (status),
    INDEX idx_rad_accession (accession_number)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS radiology_reports (
    id              BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    order_id        BIGINT UNSIGNED NOT NULL,
    findings        LONGTEXT,
    impression      TEXT,
    recommendations TEXT,
    image_urls      JSON,                              -- PACS/MinIO references
    dicom_study_uid VARCHAR(255),
    version         TINYINT UNSIGNED NOT NULL DEFAULT 1,
    is_current      TINYINT(1) NOT NULL DEFAULT 1,
    reported_by     BIGINT UNSIGNED,
    reported_at     DATETIME,
    signed_by       BIGINT UNSIGNED,
    signed_at       DATETIME,
    report_url      VARCHAR(500),
    FOREIGN KEY (order_id) REFERENCES radiology_orders(id),
    INDEX idx_rad_report_order (order_id)
) ENGINE=InnoDB;

-- =============================================================================
-- SECTION 11: PHARMACY & STOCK (Modules 13, 19)
-- =============================================================================

CREATE TABLE IF NOT EXISTS drug_master (
    id              BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    tenant_id       BIGINT UNSIGNED NOT NULL,
    name            VARCHAR(255) NOT NULL,
    generic_name    VARCHAR(255),
    brand_name      VARCHAR(255),
    drug_code       VARCHAR(50),
    category        VARCHAR(100),
    form            VARCHAR(100),
    strength        VARCHAR(100),
    unit            VARCHAR(50),
    schedule        ENUM('H','H1','G','X','OTC','PRESCRIPTION') NOT NULL DEFAULT 'PRESCRIPTION',
    is_narcotic     TINYINT(1) NOT NULL DEFAULT 0,
    reorder_level   INT UNSIGNED DEFAULT 0,
    is_active       TINYINT(1) NOT NULL DEFAULT 1,
    UNIQUE KEY uq_drug_tenant_code (tenant_id, drug_code),
    FOREIGN KEY (tenant_id) REFERENCES tenants(id),
    INDEX idx_drug_name (name)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS stock_locations (
    id              BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    branch_id       BIGINT UNSIGNED NOT NULL,
    name            VARCHAR(200) NOT NULL,
    type            ENUM('MAIN_PHARMACY','WARD_PHARMACY','STORE','BLOOD_BANK','CSSD','GENERAL') NOT NULL,
    is_active       TINYINT(1) NOT NULL DEFAULT 1,
    FOREIGN KEY (branch_id) REFERENCES branches(id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS stock_items (
    id              BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    location_id     BIGINT UNSIGNED NOT NULL,
    drug_id         BIGINT UNSIGNED,
    item_name       VARCHAR(255) NOT NULL,
    item_code       VARCHAR(50),
    batch_number    VARCHAR(100),
    expiry_date     DATE,
    quantity        INT NOT NULL DEFAULT 0,
    mrp             DECIMAL(10,2),
    cost_price      DECIMAL(10,2),
    manufacturer    VARCHAR(255),
    supplier_id     BIGINT UNSIGNED,
    received_at     DATETIME,
    created_at      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    FOREIGN KEY (location_id) REFERENCES stock_locations(id),
    FOREIGN KEY (drug_id) REFERENCES drug_master(id),
    INDEX idx_stock_location (location_id),
    INDEX idx_stock_drug (drug_id),
    INDEX idx_stock_batch (batch_number),
    INDEX idx_stock_expiry (expiry_date)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS stock_movements (
    id              BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    uuid            CHAR(36) NOT NULL UNIQUE DEFAULT (UUID()),
    location_id     BIGINT UNSIGNED NOT NULL,
    stock_item_id   BIGINT UNSIGNED NOT NULL,
    movement_type   ENUM('PURCHASE_RECEIPT','ISSUE_OPD','ISSUE_IPD','ISSUE_OT','RETURN_FROM_WARD','ADJUSTMENT','WASTAGE','EXPIRY_WRITE_OFF','TRANSFER') NOT NULL,
    quantity        INT NOT NULL,                      -- positive=in, negative=out
    reference_type  VARCHAR(100),                      -- encounter, medication_order, po, etc.
    reference_id    BIGINT UNSIGNED,
    unit_cost       DECIMAL(10,2),
    notes           TEXT,
    performed_by    BIGINT UNSIGNED NOT NULL,
    performed_at    DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (location_id) REFERENCES stock_locations(id),
    FOREIGN KEY (stock_item_id) REFERENCES stock_items(id),
    INDEX idx_movement_stock (stock_item_id),
    INDEX idx_movement_location (location_id),
    INDEX idx_movement_type (movement_type),
    INDEX idx_movement_ref (reference_type, reference_id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS pharmacy_dispenses (
    id              BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    uuid            CHAR(36) NOT NULL UNIQUE DEFAULT (UUID()),
    order_id        BIGINT UNSIGNED NOT NULL,
    stock_item_id   BIGINT UNSIGNED NOT NULL,
    patient_id      BIGINT UNSIGNED NOT NULL,
    encounter_id    BIGINT UNSIGNED NOT NULL,
    quantity        INT UNSIGNED NOT NULL,
    dispensed_by    BIGINT UNSIGNED NOT NULL,
    dispensed_at    DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    charge_posted   TINYINT(1) NOT NULL DEFAULT 0,
    INDEX idx_dispense_order (order_id),
    INDEX idx_dispense_patient (patient_id)
) ENGINE=InnoDB;

-- SECTION 12..14 (Billing, Insurance, OT) included in JPA-aligned DDL above

-- =============================================================================
-- SECTION 15: BLOOD BANK (Module 24)
-- =============================================================================

CREATE TABLE IF NOT EXISTS blood_donations (
    id              BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    branch_id       BIGINT UNSIGNED NOT NULL,
    donor_name      VARCHAR(200) NOT NULL,
    donor_id_number VARCHAR(50),
    blood_group     ENUM('A+','A-','B+','B-','AB+','AB-','O+','O-') NOT NULL,
    donation_date   DATE NOT NULL,
    volume_ml       SMALLINT UNSIGNED,
    hemoglobin      DECIMAL(4,1),
    is_voluntary    TINYINT(1) NOT NULL DEFAULT 1,
    status          ENUM('COLLECTED','TESTING','CLEARED','QUARANTINED','DISCARDED') NOT NULL DEFAULT 'COLLECTED',
    screened_by     BIGINT UNSIGNED,
    FOREIGN KEY (branch_id) REFERENCES branches(id),
    INDEX idx_blood_group (blood_group)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS blood_units (
    id              BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    uuid            CHAR(36) NOT NULL UNIQUE DEFAULT (UUID()),
    donation_id     BIGINT UNSIGNED NOT NULL,
    branch_id       BIGINT UNSIGNED NOT NULL,
    unit_number     VARCHAR(50) NOT NULL UNIQUE,
    component       ENUM('WHOLE_BLOOD','PACKED_RBC','PLATELETS','FFP','CRYOPRECIPITATE') NOT NULL,
    blood_group     ENUM('A+','A-','B+','B-','AB+','AB-','O+','O-') NOT NULL,
    volume_ml       SMALLINT UNSIGNED,
    collection_date DATE NOT NULL,
    expiry_date     DATE NOT NULL,
    status          ENUM('AVAILABLE','RESERVED','ISSUED','DISCARDED','EXPIRED') NOT NULL DEFAULT 'AVAILABLE',
    issued_to       BIGINT UNSIGNED,                   -- patient_id
    issued_at       DATETIME,
    FOREIGN KEY (donation_id) REFERENCES blood_donations(id),
    FOREIGN KEY (branch_id) REFERENCES branches(id),
    INDEX idx_blood_unit_group_status (blood_group, status)
) ENGINE=InnoDB;

-- =============================================================================
-- SECTION 16: HR & PAYROLL (Module 20)
-- =============================================================================

CREATE TABLE IF NOT EXISTS staff_profiles (
    id              BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    uuid            CHAR(36) NOT NULL UNIQUE DEFAULT (UUID()),
    user_id         BIGINT UNSIGNED NOT NULL UNIQUE,
    tenant_id       BIGINT UNSIGNED NOT NULL,
    employee_code   VARCHAR(50) NOT NULL,
    designation     VARCHAR(200),
    department_id   BIGINT UNSIGNED,
    employment_type ENUM('FULL_TIME','PART_TIME','CONSULTANT','CONTRACT','INTERN') NOT NULL DEFAULT 'FULL_TIME',
    join_date       DATE NOT NULL,
    exit_date       DATE,
    registration_number VARCHAR(100),                  -- medical council number
    specialization  VARCHAR(200),
    qualification   VARCHAR(200),
    documents       JSON,
    is_active       TINYINT(1) NOT NULL DEFAULT 1,
    FOREIGN KEY (user_id) REFERENCES users(id),
    FOREIGN KEY (tenant_id) REFERENCES tenants(id),
    UNIQUE KEY uq_staff_tenant_code (tenant_id, employee_code),
    INDEX idx_staff_department (department_id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS shifts (
    id              BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    tenant_id       BIGINT UNSIGNED NOT NULL,
    name            VARCHAR(100) NOT NULL,
    start_time      TIME NOT NULL,
    end_time        TIME NOT NULL,
    is_night_shift  TINYINT(1) NOT NULL DEFAULT 0,
    FOREIGN KEY (tenant_id) REFERENCES tenants(id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS staff_rosters (
    id              BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    staff_id        BIGINT UNSIGNED NOT NULL,
    shift_id        BIGINT UNSIGNED NOT NULL,
    roster_date     DATE NOT NULL,
    status          ENUM('SCHEDULED','PRESENT','ABSENT','LEAVE','HOLIDAY') NOT NULL DEFAULT 'SCHEDULED',
    check_in        DATETIME,
    check_out       DATETIME,
    override_by     BIGINT UNSIGNED,
    FOREIGN KEY (staff_id) REFERENCES staff_profiles(id),
    FOREIGN KEY (shift_id) REFERENCES shifts(id),
    UNIQUE KEY uq_roster_staff_date (staff_id, roster_date),
    INDEX idx_roster_date (roster_date)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS leave_requests (
    id              BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    staff_id        BIGINT UNSIGNED NOT NULL,
    leave_type      ENUM('CASUAL','SICK','EARNED','MATERNITY','PATERNITY','UNPAID','COMPENSATORY') NOT NULL,
    from_date       DATE NOT NULL,
    to_date         DATE NOT NULL,
    days            TINYINT UNSIGNED,
    reason          TEXT,
    status          ENUM('PENDING','APPROVED','REJECTED','CANCELLED') NOT NULL DEFAULT 'PENDING',
    approved_by     BIGINT UNSIGNED,
    approved_at     DATETIME,
    FOREIGN KEY (staff_id) REFERENCES staff_profiles(id),
    INDEX idx_leave_staff (staff_id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS payroll_runs (
    id              BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    tenant_id       BIGINT UNSIGNED NOT NULL,
    period_month    TINYINT UNSIGNED NOT NULL,
    period_year     YEAR NOT NULL,
    status          ENUM('DRAFT','APPROVED','DISBURSED') NOT NULL DEFAULT 'DRAFT',
    run_by          BIGINT UNSIGNED NOT NULL,
    run_at          DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (tenant_id) REFERENCES tenants(id),
    UNIQUE KEY uq_payroll_period (tenant_id, period_year, period_month)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS payroll_items (
    id              BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    payroll_run_id  BIGINT UNSIGNED NOT NULL,
    staff_id        BIGINT UNSIGNED NOT NULL,
    basic_salary    DECIMAL(12,2) NOT NULL,
    allowances      DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    overtime_pay    DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    deductions      DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    gross_pay       DECIMAL(12,2) NOT NULL,
    net_pay         DECIMAL(12,2) NOT NULL,
    tds             DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    pf              DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    esi             DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    FOREIGN KEY (payroll_run_id) REFERENCES payroll_runs(id),
    FOREIGN KEY (staff_id) REFERENCES staff_profiles(id),
    UNIQUE KEY uq_payroll_staff_run (payroll_run_id, staff_id)
) ENGINE=InnoDB;

-- =============================================================================
-- SECTION 17: PROCUREMENT (Module 19)
-- =============================================================================

CREATE TABLE IF NOT EXISTS vendors (
    id              BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    tenant_id       BIGINT UNSIGNED NOT NULL,
    name            VARCHAR(255) NOT NULL,
    code            VARCHAR(50),
    gst_number      VARCHAR(20),
    contact_name    VARCHAR(200),
    contact_email   VARCHAR(255),
    contact_phone   VARCHAR(20),
    address         TEXT,
    is_approved     TINYINT(1) NOT NULL DEFAULT 0,
    is_active       TINYINT(1) NOT NULL DEFAULT 1,
    FOREIGN KEY (tenant_id) REFERENCES tenants(id),
    INDEX idx_vendor_tenant (tenant_id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS purchase_requests (
    id              BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    uuid            CHAR(36) NOT NULL UNIQUE DEFAULT (UUID()),
    tenant_id       BIGINT UNSIGNED NOT NULL,
    branch_id       BIGINT UNSIGNED NOT NULL,
    department_id   BIGINT UNSIGNED,
    requested_by    BIGINT UNSIGNED NOT NULL,
    status          ENUM('PENDING','APPROVED','REJECTED','ORDERED') NOT NULL DEFAULT 'PENDING',
    priority        ENUM('NORMAL','URGENT') NOT NULL DEFAULT 'NORMAL',
    approved_by     BIGINT UNSIGNED,
    approved_at     DATETIME,
    created_at      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (tenant_id) REFERENCES tenants(id),
    INDEX idx_pr_branch (branch_id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS purchase_request_items (
    id              BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    pr_id           BIGINT UNSIGNED NOT NULL,
    item_name       VARCHAR(255) NOT NULL,
    item_code       VARCHAR(50),
    quantity        INT UNSIGNED NOT NULL,
    unit            VARCHAR(50),
    specifications  TEXT,
    FOREIGN KEY (pr_id) REFERENCES purchase_requests(id) ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS purchase_orders (
    id              BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    uuid            CHAR(36) NOT NULL UNIQUE DEFAULT (UUID()),
    tenant_id       BIGINT UNSIGNED NOT NULL,
    pr_id           BIGINT UNSIGNED,
    vendor_id       BIGINT UNSIGNED NOT NULL,
    po_number       VARCHAR(50) NOT NULL,
    po_date         DATE NOT NULL,
    expected_delivery DATE,
    total_amount    DECIMAL(12,2) NOT NULL,
    tax_amount      DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    status          ENUM('DRAFT','SENT','PARTIAL_RECEIVED','FULLY_RECEIVED','CANCELLED') NOT NULL DEFAULT 'DRAFT',
    created_by      BIGINT UNSIGNED NOT NULL,
    FOREIGN KEY (tenant_id) REFERENCES tenants(id),
    FOREIGN KEY (vendor_id) REFERENCES vendors(id),
    UNIQUE KEY uq_po_number (tenant_id, po_number),
    INDEX idx_po_vendor (vendor_id)
) ENGINE=InnoDB;

-- =============================================================================
-- SECTION 18: HOUSEKEEPING & CSSD (Modules 21, 23)
-- =============================================================================

CREATE TABLE IF NOT EXISTS housekeeping_tasks (
    id              BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    branch_id       BIGINT UNSIGNED NOT NULL,
    location        VARCHAR(255) NOT NULL,
    task_type       ENUM('BED_CLEANING','ROOM_CLEANING','LINEN_CHANGE','TERMINAL_CLEANING','SPILL_CLEANUP') NOT NULL,
    trigger_type    ENUM('DISCHARGE','SCHEDULE','MANUAL','INFECTION_CONTROL') NOT NULL,
    status          ENUM('PENDING','ASSIGNED','IN_PROGRESS','COMPLETED','INSPECTED','RELEASED') NOT NULL DEFAULT 'PENDING',
    assigned_to     BIGINT UNSIGNED,
    assigned_at     DATETIME,
    completed_at    DATETIME,
    inspected_by    BIGINT UNSIGNED,
    inspected_at    DATETIME,
    bed_id          BIGINT UNSIGNED,
    created_at      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (branch_id) REFERENCES branches(id),
    INDEX idx_hk_status (status),
    INDEX idx_hk_bed (bed_id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS cssd_cycles (
    id              BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    uuid            CHAR(36) NOT NULL UNIQUE DEFAULT (UUID()),
    branch_id       BIGINT UNSIGNED NOT NULL,
    set_name        VARCHAR(255) NOT NULL,
    set_id_barcode  VARCHAR(100) NOT NULL,
    sterilization_method ENUM('AUTOCLAVE','ETO','DRY_HEAT','PLASMA','CHEMICAL') NOT NULL,
    cycle_number    VARCHAR(100),
    batch_indicator VARCHAR(100),
    status          ENUM('COLLECTED','DECONTAMINATED','PACKED','STERILIZED','CYCLE_VERIFIED','RELEASED','ISSUED','RECALLED') NOT NULL DEFAULT 'COLLECTED',
    collected_at    DATETIME,
    sterilized_at   DATETIME,
    released_at     DATETIME,
    expiry_date     DATE,
    issued_to       VARCHAR(255),
    reference_procedure BIGINT UNSIGNED,               -- surgery_schedule_id
    performed_by    BIGINT UNSIGNED,
    FOREIGN KEY (branch_id) REFERENCES branches(id),
    INDEX idx_cssd_status (status),
    INDEX idx_cssd_barcode (set_id_barcode)
) ENGINE=InnoDB;

-- =============================================================================
-- SECTION 19: DIETARY & KITCHEN (Module 22)
-- =============================================================================

CREATE TABLE IF NOT EXISTS diet_orders (
    id              BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    patient_id      BIGINT UNSIGNED NOT NULL,
    encounter_id    BIGINT UNSIGNED NOT NULL,
    admission_id    BIGINT UNSIGNED,
    diet_type       VARCHAR(100) NOT NULL,
    restrictions    TEXT,
    allergies       TEXT,
    ordered_by      BIGINT UNSIGNED NOT NULL,
    effective_from  DATE NOT NULL,
    effective_to    DATE,
    status          ENUM('ACTIVE','MODIFIED','DISCONTINUED') NOT NULL DEFAULT 'ACTIVE',
    INDEX idx_diet_patient (patient_id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS meal_deliveries (
    id              BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    diet_order_id   BIGINT UNSIGNED NOT NULL,
    patient_id      BIGINT UNSIGNED NOT NULL,
    meal_type       ENUM('BREAKFAST','MORNING_SNACK','LUNCH','EVENING_SNACK','DINNER') NOT NULL,
    delivery_date   DATE NOT NULL,
    status          ENUM('PLANNED','PREPARED','VERIFIED','DELIVERED','MISSED') NOT NULL DEFAULT 'PLANNED',
    prepared_by     BIGINT UNSIGNED,
    delivered_by    BIGINT UNSIGNED,
    delivered_at    DATETIME,
    FOREIGN KEY (diet_order_id) REFERENCES diet_orders(id),
    INDEX idx_meal_patient_date (patient_id, delivery_date)
) ENGINE=InnoDB;

-- =============================================================================
-- SECTION 20: CRM & AMBULANCE (Modules 25, 30)
-- =============================================================================

CREATE TABLE IF NOT EXISTS crm_enquiries (
    id              BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    uuid            CHAR(36) NOT NULL UNIQUE DEFAULT (UUID()),
    tenant_id       BIGINT UNSIGNED NOT NULL,
    source          ENUM('WEBSITE','PHONE','WALK_IN','REFERRAL','SOCIAL_MEDIA','EMAIL') NOT NULL,
    category        ENUM('APPOINTMENT','FEEDBACK','COMPLAINT','BILLING','GENERAL','REFERRAL') NOT NULL,
    contact_name    VARCHAR(200),
    contact_phone   VARCHAR(20),
    contact_email   VARCHAR(255),
    description     TEXT,
    status          ENUM('OPEN','ASSIGNED','IN_PROGRESS','RESOLVED','CLOSED','ESCALATED') NOT NULL DEFAULT 'OPEN',
    assigned_to     BIGINT UNSIGNED,
    patient_id      BIGINT UNSIGNED,
    closed_at       DATETIME,
    created_at      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (tenant_id) REFERENCES tenants(id),
    INDEX idx_crm_status (status),
    INDEX idx_crm_patient (patient_id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS ambulances (
    id              BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    branch_id       BIGINT UNSIGNED NOT NULL,
    registration_number VARCHAR(20) NOT NULL UNIQUE,
    vehicle_type    ENUM('BLS','ALS','MORTUARY','NEONATAL') NOT NULL DEFAULT 'BLS',
    status          ENUM('AVAILABLE','ON_TRIP','MAINTENANCE','INACTIVE') NOT NULL DEFAULT 'AVAILABLE',
    gps_device_id   VARCHAR(100),
    is_active       TINYINT(1) NOT NULL DEFAULT 1,
    FOREIGN KEY (branch_id) REFERENCES branches(id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS ambulance_trips (
    id              BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    ambulance_id    BIGINT UNSIGNED NOT NULL,
    patient_id      BIGINT UNSIGNED,
    pickup_address  TEXT NOT NULL,
    destination     TEXT NOT NULL,
    trip_type       ENUM('EMERGENCY_PICKUP','INTER_HOSPITAL','DISCHARGE_DROP','MORTUARY') NOT NULL,
    status          ENUM('REQUESTED','DISPATCHED','AT_PICKUP','EN_ROUTE','COMPLETED','CANCELLED') NOT NULL DEFAULT 'REQUESTED',
    driver_id       BIGINT UNSIGNED,
    paramedic_id    BIGINT UNSIGNED,
    requested_at    DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    dispatched_at   DATETIME,
    completed_at    DATETIME,
    FOREIGN KEY (ambulance_id) REFERENCES ambulances(id),
    INDEX idx_trip_ambulance (ambulance_id)
) ENGINE=InnoDB;

-- =============================================================================
-- SECTION 21: BIOMEDICAL ASSETS (Module 26)
-- =============================================================================

CREATE TABLE IF NOT EXISTS biomedical_assets (
    id              BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    uuid            CHAR(36) NOT NULL UNIQUE DEFAULT (UUID()),
    branch_id       BIGINT UNSIGNED NOT NULL,
    asset_name      VARCHAR(255) NOT NULL,
    asset_code      VARCHAR(50) NOT NULL,
    make            VARCHAR(100),
    model           VARCHAR(100),
    serial_number   VARCHAR(100),
    location        VARCHAR(255),
    purchase_date   DATE,
    amc_expiry      DATE,
    status          ENUM('OPERATIONAL','UNDER_MAINTENANCE','CONDEMNED','CALIBRATION_DUE') NOT NULL DEFAULT 'OPERATIONAL',
    last_calibrated DATE,
    next_calibration DATE,
    FOREIGN KEY (branch_id) REFERENCES branches(id),
    UNIQUE KEY uq_asset_branch_code (branch_id, asset_code),
    INDEX idx_asset_status (status)
) ENGINE=InnoDB;

-- =============================================================================
-- SECTION 22: QUALITY & INFECTION CONTROL (Module 27)
-- =============================================================================

CREATE TABLE IF NOT EXISTS quality_incidents (
    id              BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    uuid            CHAR(36) NOT NULL UNIQUE DEFAULT (UUID()),
    branch_id       BIGINT UNSIGNED NOT NULL,
    incident_type   ENUM('FALL','MEDICATION_ERROR','NEEDLE_STICK','HOSPITAL_ACQUIRED_INFECTION','NEAR_MISS','COMPLAINT','EQUIPMENT_FAILURE','OTHER') NOT NULL,
    description     TEXT NOT NULL,
    severity        ENUM('MINOR','MODERATE','MAJOR','SENTINEL') NOT NULL,
    patient_id      BIGINT UNSIGNED,
    reported_by     BIGINT UNSIGNED NOT NULL,
    reported_at     DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    investigated_by BIGINT UNSIGNED,
    rca             TEXT,
    corrective_action TEXT,
    status          ENUM('OPEN','UNDER_REVIEW','CLOSED') NOT NULL DEFAULT 'OPEN',
    closed_at       DATETIME,
    FOREIGN KEY (branch_id) REFERENCES branches(id),
    INDEX idx_qi_type (incident_type),
    INDEX idx_qi_status (status)
) ENGINE=InnoDB;

-- =============================================================================
-- SECTION 23: AUTOMATION RULES (Module 31)
-- =============================================================================

CREATE TABLE IF NOT EXISTS automation_rules (
    id              BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    tenant_id       BIGINT UNSIGNED NOT NULL,
    name            VARCHAR(255) NOT NULL,
    trigger_event   VARCHAR(100) NOT NULL,
    conditions      JSON,
    action_type     ENUM('SEND_NOTIFICATION','CREATE_TASK','AI_DRAFT','ESCALATE','WEBHOOK') NOT NULL,
    action_config   JSON,
    is_active       TINYINT(1) NOT NULL DEFAULT 1,
    requires_review TINYINT(1) NOT NULL DEFAULT 0,
    created_by      BIGINT UNSIGNED,
    created_at      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (tenant_id) REFERENCES tenants(id),
    INDEX idx_rule_trigger (trigger_event)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS automation_executions (
    id              BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    rule_id         BIGINT UNSIGNED NOT NULL,
    trigger_payload JSON,
    status          ENUM('PENDING_REVIEW','EXECUTED','FAILED','SKIPPED') NOT NULL DEFAULT 'PENDING_REVIEW',
    reviewed_by     BIGINT UNSIGNED,
    reviewed_at     DATETIME,
    executed_at     DATETIME,
    error_message   TEXT,
    idempotency_key VARCHAR(255) UNIQUE,
    FOREIGN KEY (rule_id) REFERENCES automation_rules(id),
    INDEX idx_exec_rule (rule_id),
    INDEX idx_exec_status (status)
) ENGINE=InnoDB;

-- =============================================================================
-- SECTION 24: NOTIFICATIONS (Module — cross-cutting)
-- =============================================================================

CREATE TABLE IF NOT EXISTS notifications (
    id              BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    uuid            CHAR(36) NOT NULL UNIQUE DEFAULT (UUID()),
    tenant_id       BIGINT UNSIGNED NOT NULL,
    recipient_user_id BIGINT UNSIGNED,
    recipient_patient_id BIGINT UNSIGNED,
    recipient_phone VARCHAR(20),
    recipient_email VARCHAR(255),
    channel         ENUM('EMAIL','SMS','PUSH','IN_APP','WHATSAPP') NOT NULL,
    subject         VARCHAR(500),
    body            TEXT NOT NULL,
    template_id     VARCHAR(100),
    status          ENUM('PENDING','SENT','FAILED','READ') NOT NULL DEFAULT 'PENDING',
    sent_at         DATETIME,
    read_at         DATETIME,
    reference_type  VARCHAR(100),
    reference_id    BIGINT UNSIGNED,
    created_at      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (tenant_id) REFERENCES tenants(id),
    INDEX idx_notif_user (recipient_user_id),
    INDEX idx_notif_status (status)
) ENGINE=InnoDB;

-- =============================================================================
-- SECTION 25: AUDIT LOG (immutable — append only)
-- =============================================================================

CREATE TABLE IF NOT EXISTS audit_events (
    id              BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    uuid            CHAR(36) NOT NULL UNIQUE DEFAULT (UUID()),
    tenant_id       BIGINT UNSIGNED,
    actor_user_id   BIGINT UNSIGNED,
    actor_type      ENUM('USER','SYSTEM','API','SCHEDULER') NOT NULL DEFAULT 'USER',
    actor_name      VARCHAR(200),
    event_type      VARCHAR(100) NOT NULL,
    entity_type     VARCHAR(100),
    entity_id       BIGINT UNSIGNED,
    old_values      JSON,
    new_values      JSON,
    ip_address      VARCHAR(45),
    user_agent      VARCHAR(500),
    request_id      CHAR(36),
    created_at      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_audit_tenant (tenant_id),
    INDEX idx_audit_entity (entity_type, entity_id),
    INDEX idx_audit_actor (actor_user_id),
    INDEX idx_audit_event (event_type),
    INDEX idx_audit_time (created_at)
) ENGINE=InnoDB;

SET FOREIGN_KEY_CHECKS = 1;

-- =============================================================================
-- END OF SCHEMA
-- =============================================================================
