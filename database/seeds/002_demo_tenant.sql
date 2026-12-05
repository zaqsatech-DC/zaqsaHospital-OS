-- =============================================================================
-- Seed 002: Demo Hospital Tenant, Branch, Departments, Roles, Admin User,
--           Wards, Beds, Tariffs, Lab Tests, and Sample Drug Master
-- =============================================================================

-- 1. Demo Tenant
INSERT IGNORE INTO tenants (id, name, slug, plan, status, contact_email, contact_phone, address, country_code, timezone)
VALUES (1, 'ZAQSA Demo General Hospital', 'zaqsa-demo', 'ENTERPRISE', 'ACTIVE', 'admin@zaqsa-demo.in', '+919876543210', '100 Healthcare Avenue, Mumbai', 'IN', 'Asia/Kolkata');

-- 2. Demo Branch
INSERT IGNORE INTO branches (id, tenant_id, name, code, address, city, state, pincode, phone, email, bed_capacity, is_active)
VALUES (1, 1, 'Mumbai Main Campus', 'MUM', '100 Healthcare Avenue, Bandra West', 'Mumbai', 'Maharashtra', '400050', '+912226001000', 'mumbai@zaqsa-demo.in', 120, 1);

-- 3. Departments
INSERT IGNORE INTO departments (id, branch_id, name, code, type, is_active) VALUES
(1, 1, 'General Medicine OPD', 'OPD-MED', 'OPD', 1),
(2, 1, 'Emergency & Trauma', 'ER', 'EMERGENCY', 1),
(3, 1, 'General Ward', 'IPD-GEN', 'IPD', 1),
(4, 1, 'Intensive Care Unit', 'ICU', 'ICU', 1),
(5, 1, 'Central Laboratory', 'LAB', 'LAB', 1),
(6, 1, 'Radiology & Imaging', 'RAD', 'RADIOLOGY', 1),
(7, 1, 'Main Pharmacy', 'PHARM', 'PHARMACY', 1),
(8, 1, 'Operation Theatre Complex', 'OT', 'OT', 1),
(9, 1, 'Hospital Administration', 'ADMIN', 'ADMIN', 1);

-- 4. Roles
INSERT IGNORE INTO roles (id, tenant_id, name, slug, description, is_system) VALUES
(1, 1, 'Hospital Admin', 'HOSPITAL_ADMIN', 'Full hospital administrative access', 1),
(2, 1, 'Doctor', 'DOCTOR', 'Clinician with EMR, order, and sign-off rights', 1),
(3, 1, 'Nurse', 'NURSE', 'Nursing station, vitals, and MAR administration', 1),
(4, 1, 'Receptionist', 'RECEPTIONIST', 'Patient registration and appointment booking', 1),
(5, 1, 'Pharmacist', 'PHARMACIST', 'Pharmacy dispense and stock management', 1),
(6, 1, 'Lab Technician', 'LAB_TECH', 'LIMS sample collection and result entry', 1),
(7, 1, 'Cashier / Billing', 'BILLING', 'Billing, invoices, and payment collection', 1);

-- Grant all permissions to HOSPITAL_ADMIN (role_id = 1)
INSERT IGNORE INTO role_permissions (role_id, permission_id)
SELECT 1, id FROM permissions;

-- 5. Default Admin User (username: admin, password: Password@123 — BCrypt hash)
INSERT IGNORE INTO users (id, tenant_id, branch_id, department_id, employee_id, full_name, email, phone, username, password_hash, mfa_enabled, status)
VALUES (1, 1, 1, 9, 'EMP-001', 'Dr. ZAQSA Admin', 'admin@zaqsa-demo.in', '+919876543210', 'admin', '$2a$12$saUIyf/E8BpGYQdMuTRZA.8JWN7.rMBpm56G9DWXIauw87er1CrNm', 0, 'ACTIVE');

INSERT IGNORE INTO user_roles (user_id, role_id, granted_by) VALUES (1, 1, 1);

-- 6. Wards & Beds
INSERT IGNORE INTO wards (id, branch_id, department_id, name, code, ward_type, floor, is_active) VALUES
(1, 1, 3, 'Male General Ward', 'MGW', 'GENERAL', '2nd Floor', 1),
(2, 1, 4, 'Medical ICU', 'MICU', 'ICU', '3rd Floor', 1);

INSERT IGNORE INTO beds (id, ward_id, branch_id, bed_number, bed_type, status, is_active) VALUES
(1, 1, 1, 'MGW-101', 'STANDARD', 'AVAILABLE', 1),
(2, 1, 1, 'MGW-102', 'STANDARD', 'AVAILABLE', 1),
(3, 1, 1, 'MGW-103', 'STANDARD', 'AVAILABLE', 1),
(4, 2, 1, 'MICU-01', 'ICU', 'AVAILABLE', 1),
(5, 2, 1, 'MICU-02', 'VENTILATOR', 'AVAILABLE', 1);

-- 7. Sample Tariffs
INSERT IGNORE INTO tariffs (id, tenant_id, branch_id, name, service_code, service_type, category, price, tax_percent, is_active) VALUES
(1, 1, 1, 'OPD Consultation - General', 'CONS-GEN', 'CONSULTATION', 'GENERAL', 500.00, 0.00, 1),
(2, 1, 1, 'General Ward Bed Charge / Day', 'BED-GEN', 'BED', 'GENERAL', 1500.00, 0.00, 1),
(3, 1, 1, 'ICU Bed Charge / Day', 'BED-ICU', 'BED', 'ICU', 6500.00, 0.00, 1),
(4, 1, 1, 'Complete Blood Count (CBC)', 'LAB-CBC', 'LAB', 'GENERAL', 450.00, 0.00, 1);

-- 8. Sample Lab Tests Master
INSERT IGNORE INTO lab_tests_master (id, tenant_id, name, code, category, specimen_type, normal_range, unit, tat_hours, price, is_active) VALUES
(1, 1, 'Complete Blood Count (CBC)', 'CBC', 'Hematology', 'EDTA Whole Blood', '4.5-11.0', 'x10^9/L', 4, 450.00, 1),
(2, 1, 'Fasting Blood Glucose', 'FBS', 'Biochemistry', 'Fluoride Plasma', '70-100', 'mg/dL', 2, 200.00, 1);

-- 9. Sample Drug Master & Stock Location
INSERT IGNORE INTO drug_master (id, tenant_id, name, generic_name, brand_name, drug_code, category, form, strength, unit, schedule, is_narcotic, reorder_level, is_active) VALUES
(1, 1, 'Paracetamol 500mg Tablet', 'Paracetamol', 'Dolo 500', 'DRG-PCM500', 'Analgesic', 'Tablet', '500mg', 'TAB', 'OTC', 0, 100, 1),
(2, 1, 'Amoxicillin 500mg Capsule', 'Amoxicillin', 'Mox 500', 'DRG-AMX500', 'Antibiotic', 'Capsule', '500mg', 'CAP', 'H', 0, 50, 1);

INSERT IGNORE INTO stock_locations (id, branch_id, name, type, is_active) VALUES
(1, 1, 'Main Ground Floor Pharmacy', 'MAIN_PHARMACY', 1),
(2, 1, 'Central Medical Store', 'STORE', 1);

-- 10. Demo Patient & Encounter (shared FK baseline for Lab & Radiology modules)
INSERT IGNORE INTO patients (id, uuid, tenant_id, uhid, first_name, last_name, date_of_birth, gender, primary_phone, email, registration_branch)
VALUES (1, 'f2d48a79-90de-4fa1-9397-b29d3bb241c1', 1, 'MUM2026000001', 'Aarav', 'Sharma', '1992-05-14', 'MALE', '+919876500001', 'aarav.sharma@example.com', 1);

INSERT IGNORE INTO encounters (id, uuid, tenant_id, branch_id, patient_id, encounter_type, status, department_id, attending_doctor_id, visit_number, chief_complaint)
VALUES (1, '05e4c2f1-a497-4205-8d08-5a84ed12d6a4', 1, 1, 1, 'OPD', 'OPEN', 1, 1, 'OPD-2026-0001', 'Routine OPD follow-up');
