-- =============================================================================
-- Migration 004: OPD Token Queue & Doctor Weekly OPD Timings
-- Coexists safely alongside legacy appointment_slots & appointments tables.
-- Uses active DATABASE() so all tables initialize inside the single zaqsa_hospital DB.
-- =============================================================================

-- 1. Idempotent tenant settings on tenants (MySQL 8 compatible)
SET @has_qmode := (
    SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'tenants' AND COLUMN_NAME = 'queue_mode'
);
SET @sql_qmode := IF(@has_qmode = 0,
    'ALTER TABLE tenants ADD COLUMN queue_mode TINYINT(1) NOT NULL DEFAULT 0',
    'SELECT 1');
PREPARE stmt1 FROM @sql_qmode;
EXECUTE stmt1;
DEALLOCATE PREPARE stmt1;

SET @has_qopen := (
    SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'tenants' AND COLUMN_NAME = 'queue_opening_minutes_before'
);
SET @sql_qopen := IF(@has_qopen = 0,
    'ALTER TABLE tenants ADD COLUMN queue_opening_minutes_before INT NOT NULL DEFAULT 60',
    'SELECT 1');
PREPARE stmt2 FROM @sql_qopen;
EXECUTE stmt2;
DEALLOCATE PREPARE stmt2;

-- 2. Doctor weekly OPD timings
CREATE TABLE IF NOT EXISTS doctor_opd_timings (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    tenant_id       VARCHAR(64) NOT NULL,
    doctor_id       BIGINT NOT NULL,
    department_id   BIGINT,
    branch_id       VARCHAR(64),
    weekday         INT NOT NULL COMMENT 'ISO-8601 weekday: 1=Monday .. 7=Sunday',
    start_time      TIME NOT NULL,
    end_time        TIME NOT NULL,
    label           VARCHAR(60),
    max_tokens      INT,
    avg_minutes     INT NOT NULL DEFAULT 10,
    active          TINYINT(1) NOT NULL DEFAULT 1,
    created_at      DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at      DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    updated_by      VARCHAR(100),
    INDEX idx_timing_tenant_doc_day (tenant_id, doctor_id, weekday)
) ENGINE=InnoDB;

-- 3. Daily per-doctor, per-session queue state (copied from doctor_opd_timings on first open)
CREATE TABLE IF NOT EXISTS doctor_queue_sessions (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    tenant_id       VARCHAR(64) NOT NULL,
    doctor_id       BIGINT NOT NULL,
    queue_date      DATE NOT NULL,
    timing_id       BIGINT,
    label           VARCHAR(60),
    start_time      TIME NOT NULL,
    end_time        TIME NOT NULL,
    max_tokens      INT,
    avg_minutes     INT NOT NULL DEFAULT 10,
    status          VARCHAR(32) NOT NULL DEFAULT 'NOT_STARTED',
    started_at      DATETIME(6),
    closed_at       DATETIME(6),
    created_at      DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at      DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    UNIQUE KEY uq_doctor_session_day (tenant_id, doctor_id, queue_date, timing_id),
    INDEX idx_session_tenant_doc_date (tenant_id, doctor_id, queue_date)
) ENGINE=InnoDB;

-- 4. Queue tokens (strictly numbered per tenant, doctor, date, session)
CREATE TABLE IF NOT EXISTS queue_tokens (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    tenant_id       VARCHAR(64) NOT NULL,
    branch_id       VARCHAR(64) NOT NULL DEFAULT '1',
    doctor_id       BIGINT NOT NULL,
    doctor_name     VARCHAR(200),
    department_id   BIGINT,
    session_id      BIGINT NOT NULL,
    patient_id      VARCHAR(64) NOT NULL,
    patient_uhid    VARCHAR(64) NOT NULL,
    patient_name    VARCHAR(200),
    queue_date      DATE NOT NULL,
    token_number    INT NOT NULL,
    status          VARCHAR(32) NOT NULL DEFAULT 'WAITING',
    source          VARCHAR(32) NOT NULL DEFAULT 'RECEPTION',
    chief_complaint TEXT,
    issued_at       DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    called_at       DATETIME(6),
    completed_at    DATETIME(6),
    issued_by       VARCHAR(100),
    updated_by      VARCHAR(100),
    version         BIGINT,
    UNIQUE KEY uq_queue_token_num (tenant_id, doctor_id, queue_date, session_id, token_number),
    INDEX idx_token_session_status (session_id, status, token_number),
    INDEX idx_token_patient_uhid (tenant_id, patient_uhid, queue_date),
    CONSTRAINT fk_queue_token_session FOREIGN KEY (session_id) REFERENCES doctor_queue_sessions(id)
) ENGINE=InnoDB;

-- 5. Queue audit events
CREATE TABLE IF NOT EXISTS queue_events (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    tenant_id       VARCHAR(64) NOT NULL,
    token_id        BIGINT,
    session_id      BIGINT NOT NULL,
    action          VARCHAR(64) NOT NULL,
    from_status     VARCHAR(32),
    to_status       VARCHAR(32),
    by_user_id      VARCHAR(100),
    at              DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    INDEX idx_qevent_tenant_session (tenant_id, session_id, at),
    INDEX idx_qevent_token (token_id)
) ENGINE=InnoDB;
