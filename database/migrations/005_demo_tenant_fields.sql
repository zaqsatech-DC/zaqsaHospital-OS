-- =============================================================================
-- Migration 005: DB-driven public hospital content, doctor profile attributes,
--                demo tenant flags, and radiology tenant scoping.
-- Safe & idempotent on MySQL 8.3+. Targets active DATABASE() (zaqsa_hospital).
-- =============================================================================

DELIMITER //

DROP PROCEDURE IF EXISTS zaqsa_add_col_005 //
CREATE PROCEDURE zaqsa_add_col_005(
    IN p_table  VARCHAR(64),
    IN p_col    VARCHAR(64),
    IN p_def    TEXT
)
BEGIN
    IF NOT EXISTS (
        SELECT 1
        FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = p_table
          AND COLUMN_NAME = p_col
    ) THEN
        SET @ddl = CONCAT('ALTER TABLE ', p_table, ' ADD COLUMN ', p_col, ' ', p_def);
        PREPARE stmt FROM @ddl;
        EXECUTE stmt;
        DEALLOCATE PREPARE stmt;
    END IF;
END //

DELIMITER ;

-- 1. Hospital public metadata + tenant-level demo settings
CALL zaqsa_add_col_005('tenants', 'is_demo', 'TINYINT(1) NOT NULL DEFAULT 0');
CALL zaqsa_add_col_005('tenants', 'demo_ignore_session_hours', 'TINYINT(1) NOT NULL DEFAULT 0');
CALL zaqsa_add_col_005('tenants', 'tagline', 'VARCHAR(255) NULL');
CALL zaqsa_add_col_005('tenants', 'about_text', 'TEXT NULL');
CALL zaqsa_add_col_005('tenants', 'hero_headline', 'VARCHAR(200) NULL');
CALL zaqsa_add_col_005('tenants', 'hero_subline', 'VARCHAR(300) NULL');
CALL zaqsa_add_col_005('tenants', 'hero_image_url', 'VARCHAR(500) NULL');
CALL zaqsa_add_col_005('tenants', 'campus_image_url', 'VARCHAR(500) NULL');
CALL zaqsa_add_col_005('tenants', 'logo_url', 'VARCHAR(500) NULL');
CALL zaqsa_add_col_005('tenants', 'established_year', 'SMALLINT UNSIGNED NULL');
CALL zaqsa_add_col_005('tenants', 'facilities_json', 'JSON NULL');
CALL zaqsa_add_col_005('tenants', 'emergency_phone', 'VARCHAR(30) NULL');
CALL zaqsa_add_col_005('tenants', 'booking_phone', 'VARCHAR(30) NULL');
CALL zaqsa_add_col_005('tenants', 'admission_phone', 'VARCHAR(30) NULL');

-- 2. Branch area and photo URL
CALL zaqsa_add_col_005('branches', 'area', 'VARCHAR(120) NULL');
CALL zaqsa_add_col_005('branches', 'image_url', 'VARCHAR(500) NULL');

-- 3. Department summary, detailed description, and Lucide icon key
CALL zaqsa_add_col_005('departments', 'summary', 'VARCHAR(255) NULL');
CALL zaqsa_add_col_005('departments', 'description', 'TEXT NULL');
CALL zaqsa_add_col_005('departments', 'icon_key', 'VARCHAR(60) NULL');

-- 4. Doctor / staff public profile attributes
CALL zaqsa_add_col_005('staff_profiles', 'experience_years', 'SMALLINT UNSIGNED NULL');
CALL zaqsa_add_col_005('staff_profiles', 'clinical_focus', 'TEXT NULL');
CALL zaqsa_add_col_005('staff_profiles', 'languages_spoken', 'VARCHAR(200) NULL');
CALL zaqsa_add_col_005('staff_profiles', 'photo_url', 'VARCHAR(500) NULL');

-- 5. Optional tenant isolation on radiology_orders
CALL zaqsa_add_col_005('radiology_orders', 'tenant_id', 'BIGINT UNSIGNED NULL');

DROP PROCEDURE IF EXISTS zaqsa_add_col_005;
