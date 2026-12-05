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

-- =============================================================================
-- SECTION 3: PATIENT REGISTRY
-- =============================================================================

CREATE TABLE IF NOT EXISTS patients (
    id                  BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    uuid                CHAR(36) NOT NULL UNIQUE DEFAULT (UUID()),
    tenant_id           BIGINT UNSIGNED NOT NULL,
    uhid                VARCHAR(30) NOT NULL,         -- Universal Hospital ID
    abha_id             VARCHAR(50),                   -- Ayushman Bharat Health Account
    salutation          ENUM('Mr','Mrs','Ms','Dr','Master','Baby','Others'),
    first_name          VARCHAR(100) NOT NULL,
    middle_name         VARCHAR(100),
    last_name           VARCHAR(100),
    date_of_birth       DATE,
    age_years           TINYINT UNSIGNED,              -- if DOB unknown
    gender              ENUM('MALE','FEMALE','OTHER','UNKNOWN') NOT NULL,
    blood_group         ENUM('A+','A-','B+','B-','AB+','AB-','O+','O-','UNKNOWN'),
    marital_status      ENUM('SINGLE','MARRIED','DIVORCED','WIDOWED','OTHER'),
    nationality         VARCHAR(100) DEFAULT 'Indian',
    religion            VARCHAR(100),
    occupation          VARCHAR(100),
    education           VARCHAR(100),
    primary_phone       VARCHAR(20) NOT NULL,
    secondary_phone     VARCHAR(20),
    email               VARCHAR(255),
    address_line1       VARCHAR(255),
    address_line2       VARCHAR(255),
    city                VARCHAR(100),
    state               VARCHAR(100),
    pincode             VARCHAR(10),
    country             VARCHAR(100) DEFAULT 'India',
    emergency_contact_name  VARCHAR(200),
    emergency_contact_phone VARCHAR(20),
    emergency_relation  VARCHAR(100),
    id_type             ENUM('AADHAR','PAN','PASSPORT','VOTER_ID','DRIVING_LICENSE','OTHER'),
    id_number           VARCHAR(50),
    referred_by         VARCHAR(200),
    registration_date   DATE NOT NULL DEFAULT (CURDATE()),
    registration_branch BIGINT UNSIGNED,
    is_active           TINYINT(1) NOT NULL DEFAULT 1,
    created_at          DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    FOREIGN KEY (tenant_id) REFERENCES tenants(id),
    UNIQUE KEY uq_patient_uhid (tenant_id, uhid),
    INDEX idx_patient_phone (primary_phone),
    INDEX idx_patient_abha (abha_id),
    INDEX idx_patient_name (last_name, first_name),
    INDEX idx_patient_tenant (tenant_id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS patient_consents (
    id              BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    patient_id      BIGINT UNSIGNED NOT NULL,
    consent_type    ENUM('GENERAL','DATA_SHARING','RESEARCH','MARKETING','PROXY') NOT NULL,
    given           TINYINT(1) NOT NULL DEFAULT 0,
    given_by        VARCHAR(200),
    given_at        DATETIME,
    revoked_at      DATETIME,
    document_url    VARCHAR(500),
    created_by      BIGINT UNSIGNED,
    created_at      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (patient_id) REFERENCES patients(id) ON DELETE CASCADE,
    INDEX idx_consent_patient (patient_id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS patient_allergies (
    id              BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    patient_id      BIGINT UNSIGNED NOT NULL,
    allergen        VARCHAR(255) NOT NULL,
    allergen_type   ENUM('DRUG','FOOD','ENVIRONMENT','OTHER') NOT NULL,
    reaction        VARCHAR(500),
    severity        ENUM('MILD','MODERATE','SEVERE','LIFE_THREATENING'),
    status          ENUM('ACTIVE','INACTIVE','RESOLVED') NOT NULL DEFAULT 'ACTIVE',
    recorded_by     BIGINT UNSIGNED,
    recorded_at     DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (patient_id) REFERENCES patients(id) ON DELETE CASCADE,
    INDEX idx_allergy_patient (patient_id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS patient_proxies (
    id              BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    patient_id      BIGINT UNSIGNED NOT NULL,
    proxy_name      VARCHAR(200) NOT NULL,
    proxy_phone     VARCHAR(20) NOT NULL,
    relationship    VARCHAR(100),
    scope           SET('VIEW_RECORDS','BOOK_APPOINTMENT','PAY_BILLS','FULL') NOT NULL DEFAULT 'VIEW_RECORDS',
    is_active       TINYINT(1) NOT NULL DEFAULT 1,
    authorized_at   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (patient_id) REFERENCES patients(id) ON DELETE CASCADE,
    INDEX idx_proxy_patient (patient_id)
) ENGINE=InnoDB;

-- =============================================================================
-- SECTION 4: ENCOUNTERS (links every clinical event)
-- =============================================================================

CREATE TABLE IF NOT EXISTS encounters (
    id              BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    uuid            CHAR(36) NOT NULL UNIQUE DEFAULT (UUID()),
    tenant_id       BIGINT UNSIGNED NOT NULL,
    branch_id       BIGINT UNSIGNED NOT NULL,
    patient_id      BIGINT UNSIGNED NOT NULL,
    encounter_type  ENUM('OPD','EMERGENCY','IPD','DAY_CARE','TELE') NOT NULL,
    status          ENUM('OPEN','IN_PROGRESS','DISCHARGED','CLOSED','CANCELLED') NOT NULL DEFAULT 'OPEN',
    department_id   BIGINT UNSIGNED,
    attending_doctor_id BIGINT UNSIGNED,
    visit_number    VARCHAR(30) NOT NULL,
    chief_complaint TEXT,
    start_time      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    end_time        DATETIME,
    admission_id    BIGINT UNSIGNED,
    created_by      BIGINT UNSIGNED,
    created_at      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    FOREIGN KEY (tenant_id) REFERENCES tenants(id),
    FOREIGN KEY (branch_id) REFERENCES branches(id),
    FOREIGN KEY (patient_id) REFERENCES patients(id),
    UNIQUE KEY uq_encounter_visit (tenant_id, visit_number),
    INDEX idx_encounter_patient (patient_id),
    INDEX idx_encounter_doctor (attending_doctor_id),
    INDEX idx_encounter_status (status),
    INDEX idx_encounter_date (start_time)
) ENGINE=InnoDB;

-- =============================================================================
-- SECTION 5: APPOINTMENTS (Module 05)
-- =============================================================================

CREATE TABLE IF NOT EXISTS appointment_slots (
    id              BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    branch_id       BIGINT UNSIGNED NOT NULL,
    department_id   BIGINT UNSIGNED NOT NULL,
    doctor_id       BIGINT UNSIGNED NOT NULL,
    slot_date       DATE NOT NULL,
    start_time      TIME NOT NULL,
    end_time        TIME NOT NULL,
    max_patients    TINYINT UNSIGNED NOT NULL DEFAULT 1,
    booked_count    TINYINT UNSIGNED NOT NULL DEFAULT 0,
    is_blocked      TINYINT(1) NOT NULL DEFAULT 0,
    created_at      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (branch_id) REFERENCES branches(id),
    FOREIGN KEY (department_id) REFERENCES departments(id),
    INDEX idx_slot_doctor_date (doctor_id, slot_date),
    INDEX idx_slot_dept_date (department_id, slot_date)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS appointments (
    id              BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    uuid            CHAR(36) NOT NULL UNIQUE DEFAULT (UUID()),
    tenant_id       BIGINT UNSIGNED NOT NULL,
    branch_id       BIGINT UNSIGNED NOT NULL,
    patient_id      BIGINT UNSIGNED NOT NULL,
    slot_id         BIGINT UNSIGNED NOT NULL,
    doctor_id       BIGINT UNSIGNED NOT NULL,
    department_id   BIGINT UNSIGNED NOT NULL,
    appointment_type ENUM('OPD','FOLLOW_UP','TELE','EMERGENCY') NOT NULL DEFAULT 'OPD',
    status          ENUM('BOOKED','CONFIRMED','CHECKED_IN','IN_PROGRESS','COMPLETED','CANCELLED','NO_SHOW') NOT NULL DEFAULT 'BOOKED',
    token_number    VARCHAR(10),
    source          ENUM('WALK_IN','ONLINE','PHONE','REFERRAL') NOT NULL DEFAULT 'WALK_IN',
    visit_reason    TEXT,
    notes           TEXT,
    cancelled_by    BIGINT UNSIGNED,
    cancelled_reason VARCHAR(500),
    booked_by       BIGINT UNSIGNED,
    booked_at       DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    encounter_id    BIGINT UNSIGNED,
    FOREIGN KEY (tenant_id) REFERENCES tenants(id),
    FOREIGN KEY (branch_id) REFERENCES branches(id),
    FOREIGN KEY (patient_id) REFERENCES patients(id),
    FOREIGN KEY (slot_id) REFERENCES appointment_slots(id),
    FOREIGN KEY (encounter_id) REFERENCES encounters(id),
    INDEX idx_appt_patient (patient_id),
    INDEX idx_appt_doctor (doctor_id),
    INDEX idx_appt_slot (slot_id),
    INDEX idx_appt_status (status)
) ENGINE=InnoDB;

-- =============================================================================
-- SECTION 6: CLINICAL NOTES / EMR (Module 06)
-- =============================================================================

CREATE TABLE IF NOT EXISTS clinical_notes (
    id              BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    uuid            CHAR(36) NOT NULL UNIQUE DEFAULT (UUID()),
    encounter_id    BIGINT UNSIGNED NOT NULL,
    patient_id      BIGINT UNSIGNED NOT NULL,
    note_type       ENUM('SOAP','PROGRESS','DISCHARGE_SUMMARY','REFERRAL','PROCEDURE','NURSING','ICU') NOT NULL,
    version         SMALLINT UNSIGNED NOT NULL DEFAULT 1,
    is_current      TINYINT(1) NOT NULL DEFAULT 1,
    subjective      TEXT,                              -- S of SOAP
    objective       TEXT,                              -- O of SOAP
    assessment      TEXT,                              -- A: Diagnosis/assessment
    plan            TEXT,                              -- P: Treatment plan
    content         LONGTEXT,                          -- generic/raw note
    signed_by       BIGINT UNSIGNED,
    signed_at       DATETIME,
    amended_by      BIGINT UNSIGNED,
    amended_at      DATETIME,
    amendment_reason TEXT,
    created_by      BIGINT UNSIGNED,
    created_at      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (encounter_id) REFERENCES encounters(id),
    FOREIGN KEY (patient_id) REFERENCES patients(id),
    INDEX idx_note_encounter (encounter_id),
    INDEX idx_note_patient (patient_id),
    INDEX idx_note_type (note_type)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS vitals (
    id              BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    encounter_id    BIGINT UNSIGNED NOT NULL,
    patient_id      BIGINT UNSIGNED NOT NULL,
    recorded_by     BIGINT UNSIGNED NOT NULL,
    recorded_at     DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    temperature     DECIMAL(4,1),                      -- °C
    pulse           SMALLINT UNSIGNED,                 -- bpm
    resp_rate       TINYINT UNSIGNED,                  -- breaths/min
    spo2            TINYINT UNSIGNED,                  -- %
    bp_systolic     SMALLINT UNSIGNED,
    bp_diastolic    SMALLINT UNSIGNED,
    weight_kg       DECIMAL(5,2),
    height_cm       DECIMAL(5,1),
    bmi             DECIMAL(4,1),
    gcs             TINYINT UNSIGNED,                  -- Glasgow Coma Scale
    pain_score      TINYINT UNSIGNED,                  -- 0-10
    rbs             DECIMAL(5,1),                      -- Random Blood Sugar
    custom_params   JSON,                              -- extensible
    FOREIGN KEY (encounter_id) REFERENCES encounters(id),
    INDEX idx_vitals_encounter (encounter_id),
    INDEX idx_vitals_patient (patient_id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS diagnoses (
    id              BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    encounter_id    BIGINT UNSIGNED NOT NULL,
    patient_id      BIGINT UNSIGNED NOT NULL,
    icd10_code      VARCHAR(10),
    description     VARCHAR(500) NOT NULL,
    type            ENUM('PRIMARY','SECONDARY','COMPLICATION','DIFFERENTIAL') NOT NULL DEFAULT 'PRIMARY',
    status          ENUM('PROVISIONAL','CONFIRMED','RULED_OUT') NOT NULL DEFAULT 'PROVISIONAL',
    recorded_by     BIGINT UNSIGNED,
    recorded_at     DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (encounter_id) REFERENCES encounters(id),
    INDEX idx_diag_encounter (encounter_id),
    INDEX idx_diag_icd (icd10_code)
) ENGINE=InnoDB;

-- =============================================================================
-- SECTION 7: MEDICATION ORDERS & PRESCRIPTIONS (Modules 06, 09, 13)
-- =============================================================================

CREATE TABLE IF NOT EXISTS medication_orders (
    id              BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    uuid            CHAR(36) NOT NULL UNIQUE DEFAULT (UUID()),
    encounter_id    BIGINT UNSIGNED NOT NULL,
    patient_id      BIGINT UNSIGNED NOT NULL,
    drug_name       VARCHAR(255) NOT NULL,
    generic_name    VARCHAR(255),
    drug_code       VARCHAR(50),                       -- formulary code
    form            VARCHAR(100),                      -- tablet, syrup, etc.
    dose            VARCHAR(100) NOT NULL,
    dose_unit       VARCHAR(50),
    route           ENUM('ORAL','IV','IM','SC','TOPICAL','INHALATION','OTHER') NOT NULL DEFAULT 'ORAL',
    frequency       VARCHAR(100) NOT NULL,             -- OD, BD, TDS, SOS, etc.
    duration_days   SMALLINT UNSIGNED,
    start_date      DATE,
    end_date        DATE,
    instructions    TEXT,
    status          ENUM('ACTIVE','HELD','DISCONTINUED','COMPLETED') NOT NULL DEFAULT 'ACTIVE',
    is_stat         TINYINT(1) NOT NULL DEFAULT 0,     -- urgent/immediate
    ordered_by      BIGINT UNSIGNED NOT NULL,
    ordered_at      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    reviewed_by     BIGINT UNSIGNED,
    FOREIGN KEY (encounter_id) REFERENCES encounters(id),
    FOREIGN KEY (patient_id) REFERENCES patients(id),
    INDEX idx_med_order_encounter (encounter_id),
    INDEX idx_med_order_patient (patient_id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS medication_administrations (
    id              BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    order_id        BIGINT UNSIGNED NOT NULL,
    patient_id      BIGINT UNSIGNED NOT NULL,
    encounter_id    BIGINT UNSIGNED NOT NULL,
    scheduled_time  DATETIME NOT NULL,
    actual_time     DATETIME,
    dose_given      VARCHAR(100),
    status          ENUM('SCHEDULED','GIVEN','HELD','MISSED','REFUSED') NOT NULL DEFAULT 'SCHEDULED',
    hold_reason     VARCHAR(500),
    administered_by BIGINT UNSIGNED,
    witnessed_by    BIGINT UNSIGNED,
    notes           TEXT,
    created_at      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (order_id) REFERENCES medication_orders(id),
    INDEX idx_admin_order (order_id),
    INDEX idx_admin_patient (patient_id),
    INDEX idx_admin_time (scheduled_time)
) ENGINE=InnoDB;

-- =============================================================================
-- SECTION 8: BEDS & IPD (Modules 08, 09, 10)
-- =============================================================================

CREATE TABLE IF NOT EXISTS wards (
    id              BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    branch_id       BIGINT UNSIGNED NOT NULL,
    department_id   BIGINT UNSIGNED NOT NULL,
    name            VARCHAR(200) NOT NULL,
    code            VARCHAR(20) NOT NULL,
    ward_type       ENUM('GENERAL','SEMI_PRIVATE','PRIVATE','ICU','NICU','PICU','HDU','EMERGENCY','OT','MATERNITY') NOT NULL,
    floor           VARCHAR(20),
    is_active       TINYINT(1) NOT NULL DEFAULT 1,
    FOREIGN KEY (branch_id) REFERENCES branches(id),
    FOREIGN KEY (department_id) REFERENCES departments(id),
    UNIQUE KEY uq_ward_branch_code (branch_id, code),
    INDEX idx_ward_branch (branch_id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS beds (
    id              BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    uuid            CHAR(36) NOT NULL UNIQUE DEFAULT (UUID()),
    ward_id         BIGINT UNSIGNED NOT NULL,
    branch_id       BIGINT UNSIGNED NOT NULL,
    bed_number      VARCHAR(20) NOT NULL,
    bed_type        ENUM('STANDARD','ICU','VENTILATOR','ISOLATION','MATERNITY','PEDIATRIC') NOT NULL DEFAULT 'STANDARD',
    status          ENUM('AVAILABLE','OCCUPIED','RESERVED','UNDER_MAINTENANCE','BEING_CLEANED') NOT NULL DEFAULT 'AVAILABLE',
    is_active       TINYINT(1) NOT NULL DEFAULT 1,
    FOREIGN KEY (ward_id) REFERENCES wards(id),
    FOREIGN KEY (branch_id) REFERENCES branches(id),
    UNIQUE KEY uq_bed_ward_number (ward_id, bed_number),
    INDEX idx_bed_status (status),
    INDEX idx_bed_branch (branch_id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS admissions (
    id              BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    uuid            CHAR(36) NOT NULL UNIQUE DEFAULT (UUID()),
    tenant_id       BIGINT UNSIGNED NOT NULL,
    encounter_id    BIGINT UNSIGNED NOT NULL,
    patient_id      BIGINT UNSIGNED NOT NULL,
    bed_id          BIGINT UNSIGNED NOT NULL,
    ward_id         BIGINT UNSIGNED NOT NULL,
    admission_type  ENUM('ELECTIVE','EMERGENCY','TRANSFER') NOT NULL DEFAULT 'ELECTIVE',
    admission_date  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    discharge_date  DATETIME,
    attending_doctor_id BIGINT UNSIGNED NOT NULL,
    tariff_category VARCHAR(100),                      -- GENERAL, SEMI_PRIVATE, etc.
    admission_notes TEXT,
    status          ENUM('ADMITTED','TRANSFERRED','DISCHARGED','ABSCONDED','EXPIRED') NOT NULL DEFAULT 'ADMITTED',
    admitted_by     BIGINT UNSIGNED,
    FOREIGN KEY (tenant_id) REFERENCES tenants(id),
    FOREIGN KEY (encounter_id) REFERENCES encounters(id),
    FOREIGN KEY (patient_id) REFERENCES patients(id),
    FOREIGN KEY (bed_id) REFERENCES beds(id),
    FOREIGN KEY (ward_id) REFERENCES wards(id),
    INDEX idx_admission_patient (patient_id),
    INDEX idx_admission_bed (bed_id),
    INDEX idx_admission_status (status)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS bed_transfers (
    id              BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    admission_id    BIGINT UNSIGNED NOT NULL,
    from_bed_id     BIGINT UNSIGNED NOT NULL,
    to_bed_id       BIGINT UNSIGNED NOT NULL,
    reason          TEXT,
    transferred_by  BIGINT UNSIGNED,
    transferred_at  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (admission_id) REFERENCES admissions(id),
    INDEX idx_transfer_admission (admission_id)
) ENGINE=InnoDB;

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
    FOREIGN KEY (encounter_id) REFERENCES encounters(id),
    FOREIGN KEY (patient_id) REFERENCES patients(id),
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
    FOREIGN KEY (encounter_id) REFERENCES encounters(id),
    FOREIGN KEY (patient_id) REFERENCES patients(id),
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
    FOREIGN KEY (order_id) REFERENCES medication_orders(id),
    FOREIGN KEY (patient_id) REFERENCES patients(id),
    INDEX idx_dispense_order (order_id),
    INDEX idx_dispense_patient (patient_id)
) ENGINE=InnoDB;

-- =============================================================================
-- SECTION 12: BILLING & FINANCE (Modules 15, 16)
-- =============================================================================

CREATE TABLE IF NOT EXISTS tariffs (
    id              BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    tenant_id       BIGINT UNSIGNED NOT NULL,
    branch_id       BIGINT UNSIGNED,
    name            VARCHAR(255) NOT NULL,
    service_code    VARCHAR(50) NOT NULL,
    service_type    ENUM('CONSULTATION','PROCEDURE','LAB','RADIOLOGY','PHARMACY','BED','OT','NURSING','PACKAGE','OTHER') NOT NULL,
    category        VARCHAR(100),                      -- GENERAL, SEMI_PRIVATE, etc.
    price           DECIMAL(10,2) NOT NULL,
    tax_percent     DECIMAL(4,2) NOT NULL DEFAULT 0.00,
    is_active       TINYINT(1) NOT NULL DEFAULT 1,
    effective_from  DATE NOT NULL DEFAULT (CURDATE()),
    effective_to    DATE,
    FOREIGN KEY (tenant_id) REFERENCES tenants(id),
    INDEX idx_tariff_service (service_code),
    INDEX idx_tariff_tenant (tenant_id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS encounter_charges (
    id              BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    uuid            CHAR(36) NOT NULL UNIQUE DEFAULT (UUID()),
    encounter_id    BIGINT UNSIGNED NOT NULL,
    patient_id      BIGINT UNSIGNED NOT NULL,
    tariff_id       BIGINT UNSIGNED,
    service_description VARCHAR(500) NOT NULL,
    service_type    VARCHAR(100),
    quantity        SMALLINT UNSIGNED NOT NULL DEFAULT 1,
    unit_price      DECIMAL(10,2) NOT NULL,
    discount_percent DECIMAL(5,2) NOT NULL DEFAULT 0.00,
    discount_amount DECIMAL(10,2) NOT NULL DEFAULT 0.00,
    tax_amount      DECIMAL(10,2) NOT NULL DEFAULT 0.00,
    net_amount      DECIMAL(10,2) NOT NULL,
    reference_type  VARCHAR(100),
    reference_id    BIGINT UNSIGNED,
    is_billable     TINYINT(1) NOT NULL DEFAULT 1,
    posted_by       BIGINT UNSIGNED NOT NULL,
    posted_at       DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (encounter_id) REFERENCES encounters(id),
    FOREIGN KEY (patient_id) REFERENCES patients(id),
    INDEX idx_charge_encounter (encounter_id),
    INDEX idx_charge_patient (patient_id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS invoices (
    id              BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    uuid            CHAR(36) NOT NULL UNIQUE DEFAULT (UUID()),
    tenant_id       BIGINT UNSIGNED NOT NULL,
    branch_id       BIGINT UNSIGNED NOT NULL,
    patient_id      BIGINT UNSIGNED NOT NULL,
    encounter_id    BIGINT UNSIGNED NOT NULL,
    invoice_number  VARCHAR(50) NOT NULL,
    invoice_date    DATE NOT NULL DEFAULT (CURDATE()),
    invoice_type    ENUM('ADVANCE','INTERIM','FINAL','CREDIT_NOTE') NOT NULL DEFAULT 'FINAL',
    status          ENUM('DRAFT','ISSUED','PARTIALLY_PAID','PAID','CANCELLED','REFUNDED') NOT NULL DEFAULT 'DRAFT',
    subtotal        DECIMAL(12,2) NOT NULL,
    discount_total  DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    tax_total       DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    gross_total     DECIMAL(12,2) NOT NULL,
    paid_amount     DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    balance_due     DECIMAL(12,2) GENERATED ALWAYS AS (gross_total - paid_amount) STORED,
    payer_type      ENUM('SELF','INSURANCE','CORPORATE','GOVERNMENT') NOT NULL DEFAULT 'SELF',
    insurance_id    BIGINT UNSIGNED,
    generated_by    BIGINT UNSIGNED,
    cancelled_by    BIGINT UNSIGNED,
    cancel_reason   VARCHAR(500),
    FOREIGN KEY (tenant_id) REFERENCES tenants(id),
    FOREIGN KEY (patient_id) REFERENCES patients(id),
    FOREIGN KEY (encounter_id) REFERENCES encounters(id),
    UNIQUE KEY uq_invoice_number (tenant_id, invoice_number),
    INDEX idx_invoice_patient (patient_id),
    INDEX idx_invoice_status (status)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS payments (
    id              BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    uuid            CHAR(36) NOT NULL UNIQUE DEFAULT (UUID()),
    invoice_id      BIGINT UNSIGNED NOT NULL,
    patient_id      BIGINT UNSIGNED NOT NULL,
    amount          DECIMAL(12,2) NOT NULL,
    payment_method  ENUM('CASH','CARD','UPI','NETBANKING','CHEQUE','INSURANCE','DD','WALLET') NOT NULL,
    payment_reference VARCHAR(255),
    payment_date    DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    status          ENUM('SUCCESS','PENDING','FAILED','REFUNDED') NOT NULL DEFAULT 'SUCCESS',
    idempotency_key VARCHAR(255) NOT NULL UNIQUE,       -- prevent duplicate charges
    collected_by    BIGINT UNSIGNED NOT NULL,
    notes           TEXT,
    FOREIGN KEY (invoice_id) REFERENCES invoices(id),
    FOREIGN KEY (patient_id) REFERENCES patients(id),
    INDEX idx_payment_invoice (invoice_id),
    INDEX idx_payment_patient (patient_id),
    INDEX idx_payment_date (payment_date)
) ENGINE=InnoDB;

-- =============================================================================
-- SECTION 13: INSURANCE / TPA (Module 16)
-- =============================================================================

CREATE TABLE IF NOT EXISTS insurance_payers (
    id              BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    tenant_id       BIGINT UNSIGNED NOT NULL,
    name            VARCHAR(255) NOT NULL,
    payer_type      ENUM('TPA','INSURER','GOVERNMENT','CORPORATE') NOT NULL,
    code            VARCHAR(50),
    contact_name    VARCHAR(200),
    contact_email   VARCHAR(255),
    contact_phone   VARCHAR(20),
    is_active       TINYINT(1) NOT NULL DEFAULT 1,
    FOREIGN KEY (tenant_id) REFERENCES tenants(id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS insurance_claims (
    id              BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    uuid            CHAR(36) NOT NULL UNIQUE DEFAULT (UUID()),
    tenant_id       BIGINT UNSIGNED NOT NULL,
    encounter_id    BIGINT UNSIGNED NOT NULL,
    patient_id      BIGINT UNSIGNED NOT NULL,
    payer_id        BIGINT UNSIGNED NOT NULL,
    policy_number   VARCHAR(100),
    policy_holder   VARCHAR(200),
    preauth_number  VARCHAR(100),
    preauth_amount  DECIMAL(12,2),
    claimed_amount  DECIMAL(12,2),
    approved_amount DECIMAL(12,2),
    settled_amount  DECIMAL(12,2),
    status          ENUM('ELIGIBILITY_VERIFIED','PREAUTH_REQUESTED','PREAUTH_APPROVED','PREAUTH_DENIED','CLAIM_SUBMITTED','QUERY_RAISED','SETTLED','PARTIALLY_SETTLED','REJECTED','APPEALED') NOT NULL DEFAULT 'ELIGIBILITY_VERIFIED',
    submission_date DATE,
    settlement_date DATE,
    rejection_reason TEXT,
    documents       JSON,                              -- list of document URLs
    handled_by      BIGINT UNSIGNED,
    FOREIGN KEY (tenant_id) REFERENCES tenants(id),
    FOREIGN KEY (encounter_id) REFERENCES encounters(id),
    FOREIGN KEY (patient_id) REFERENCES patients(id),
    FOREIGN KEY (payer_id) REFERENCES insurance_payers(id),
    INDEX idx_claim_encounter (encounter_id),
    INDEX idx_claim_status (status)
) ENGINE=InnoDB;

-- =============================================================================
-- SECTION 14: OPERATION THEATRE (Module 14)
-- =============================================================================

CREATE TABLE IF NOT EXISTS operation_theatres (
    id              BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    branch_id       BIGINT UNSIGNED NOT NULL,
    name            VARCHAR(100) NOT NULL,
    code            VARCHAR(20) NOT NULL,
    speciality      VARCHAR(100),
    is_active       TINYINT(1) NOT NULL DEFAULT 1,
    FOREIGN KEY (branch_id) REFERENCES branches(id),
    UNIQUE KEY uq_ot_branch_code (branch_id, code)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS surgery_schedules (
    id              BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    uuid            CHAR(36) NOT NULL UNIQUE DEFAULT (UUID()),
    encounter_id    BIGINT UNSIGNED NOT NULL,
    patient_id      BIGINT UNSIGNED NOT NULL,
    theatre_id      BIGINT UNSIGNED NOT NULL,
    procedure_name  VARCHAR(500) NOT NULL,
    icd10_procedure VARCHAR(10),
    surgeon_id      BIGINT UNSIGNED NOT NULL,
    anesthetist_id  BIGINT UNSIGNED,
    anesthesia_type ENUM('GENERAL','REGIONAL','LOCAL','SPINAL','EPIDURAL') NOT NULL DEFAULT 'GENERAL',
    scheduled_date  DATE NOT NULL,
    start_time      TIME NOT NULL,
    end_time        TIME,
    status          ENUM('REQUESTED','SCHEDULED','CONSENT_OBTAINED','IN_PROGRESS','COMPLETED','CANCELLED','POSTPONED') NOT NULL DEFAULT 'REQUESTED',
    consent_obtained TINYINT(1) NOT NULL DEFAULT 0,
    safety_checklist_done TINYINT(1) NOT NULL DEFAULT 0,
    implants_used   JSON,
    team_members    JSON,
    post_op_notes   TEXT,
    FOREIGN KEY (encounter_id) REFERENCES encounters(id),
    FOREIGN KEY (patient_id) REFERENCES patients(id),
    FOREIGN KEY (theatre_id) REFERENCES operation_theatres(id),
    INDEX idx_surgery_theatre_date (theatre_id, scheduled_date),
    INDEX idx_surgery_patient (patient_id)
) ENGINE=InnoDB;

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
    FOREIGN KEY (bed_id) REFERENCES beds(id),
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
    FOREIGN KEY (patient_id) REFERENCES patients(id),
    FOREIGN KEY (encounter_id) REFERENCES encounters(id),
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
