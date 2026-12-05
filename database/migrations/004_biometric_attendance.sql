-- =============================================================================
-- Migration 004: Biometric Fingerprint Enrollment & Timestamped Attendance Logs
-- =============================================================================

CREATE TABLE IF NOT EXISTS staff_biometrics (
    id                  BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    tenant_id           BIGINT UNSIGNED NOT NULL,
    staff_id            BIGINT UNSIGNED NOT NULL,
    finger_index        ENUM('RIGHT_THUMB','RIGHT_INDEX','RIGHT_MIDDLE','LEFT_THUMB','LEFT_INDEX','LEFT_MIDDLE','OTHER') NOT NULL DEFAULT 'RIGHT_INDEX',
    biometric_token     VARCHAR(128) NOT NULL,
    template_hash       VARCHAR(255) NOT NULL,
    device_id           VARCHAR(64) DEFAULT 'KIOSK-MAIN-01',
    enrolled_by         BIGINT UNSIGNED,
    enrolled_at         DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    is_active           TINYINT(1) NOT NULL DEFAULT 1,
    FOREIGN KEY (tenant_id) REFERENCES tenants(id),
    FOREIGN KEY (staff_id) REFERENCES staff_profiles(id),
    UNIQUE KEY uq_bio_tenant_token (tenant_id, biometric_token),
    UNIQUE KEY uq_bio_staff_finger (staff_id, finger_index),
    INDEX idx_bio_tenant_staff (tenant_id, staff_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS attendance_logs (
    id                  BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    uuid                CHAR(36) NOT NULL UNIQUE,
    tenant_id           BIGINT UNSIGNED NOT NULL,
    staff_id            BIGINT UNSIGNED NOT NULL,
    biometric_id        BIGINT UNSIGNED,
    employee_code       VARCHAR(50) NOT NULL,
    attendance_date     DATE NOT NULL,
    punch_type          ENUM('CHECK_IN','CHECK_OUT','BREAK_OUT','BREAK_IN') NOT NULL,
    punched_at          DATETIME(3) NOT NULL,
    verification_method ENUM('FINGERPRINT_SCANNER','WEBAUTHN_BIOMETRIC','KIOSK_SIMULATED') NOT NULL DEFAULT 'FINGERPRINT_SCANNER',
    finger_index        VARCHAR(30),
    device_id           VARCHAR(64),
    match_score         DECIMAL(5,2),
    remarks             VARCHAR(255),
    created_at          DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    FOREIGN KEY (tenant_id) REFERENCES tenants(id),
    FOREIGN KEY (staff_id) REFERENCES staff_profiles(id),
    FOREIGN KEY (biometric_id) REFERENCES staff_biometrics(id),
    INDEX idx_att_tenant_date (tenant_id, attendance_date, punched_at),
    INDEX idx_att_staff_date (tenant_id, staff_id, attendance_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
