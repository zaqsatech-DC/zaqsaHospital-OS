-- ============================================================
-- Seed: Default permissions for ZAQSA Hospital OS
-- Run after 001_init_schema.sql
-- ============================================================

INSERT IGNORE INTO permissions (module, action, description) VALUES
-- Auth
('auth', 'login',               'Login to the system'),
('auth', 'manage_users',        'Create/edit/deactivate users'),
('auth', 'manage_roles',        'Manage roles and permissions'),
('auth', 'view_audit',          'View audit logs'),

-- Platform
('platform', 'manage_tenants',  'Create and manage tenants (super admin)'),
('platform', 'manage_plans',    'Manage subscription plans'),

-- Patient
('patient', 'register',         'Register new patient'),
('patient', 'view',             'View patient details'),
('patient', 'edit',             'Edit patient demographics'),
('patient', 'merge_duplicate',  'Merge duplicate patient records'),

-- Appointments
('appointment', 'book',         'Book an appointment'),
('appointment', 'cancel',       'Cancel an appointment'),
('appointment', 'manage_slots', 'Create/edit doctor slots'),
('appointment', 'view_all',     'View all appointments'),

-- EMR
('emr', 'view_notes',           'View clinical notes'),
('emr', 'create_note',          'Create clinical note (doctor only)'),
('emr', 'sign_note',            'Sign/finalize a clinical note'),
('emr', 'amend_note',           'Amend a signed note'),
('emr', 'record_vitals',        'Record patient vitals'),
('emr', 'order_medication',     'Create medication orders'),
('emr', 'administer_medication','Record medication administration (nurse)'),

-- IPD
('ipd', 'admit_patient',        'Admit patient to ward/bed'),
('ipd', 'transfer_bed',         'Transfer patient between beds'),
('ipd', 'discharge_patient',    'Discharge a patient'),
('ipd', 'view_bed_board',       'View bed board'),

-- Lab
('lab', 'order_test',           'Order lab tests'),
('lab', 'collect_sample',       'Mark sample collected'),
('lab', 'enter_result',         'Enter lab results'),
('lab', 'approve_result',       'Approve and release results'),
('lab', 'view_result',          'View lab results'),

-- Radiology
('radiology', 'order_scan',     'Order radiology scan'),
('radiology', 'schedule_scan',  'Schedule scan'),
('radiology', 'report_scan',    'Write radiology report'),
('radiology', 'sign_report',    'Sign and release report'),

-- Pharmacy
('pharmacy', 'verify_order',    'Verify medication order'),
('pharmacy', 'dispense',        'Dispense medication'),
('pharmacy', 'manage_stock',    'Manage drug stock'),
('pharmacy', 'return_drug',     'Process drug returns'),

-- Billing
('billing', 'post_charge',      'Post service charge'),
('billing', 'create_invoice',   'Create invoice'),
('billing', 'collect_payment',  'Collect payment'),
('billing', 'apply_discount',   'Apply discount'),
('billing', 'issue_refund',     'Issue refund'),
('billing', 'view_ledger',      'View financial ledger'),

-- Insurance
('insurance', 'verify_policy',  'Verify insurance policy'),
('insurance', 'submit_claim',   'Submit insurance claim'),
('insurance', 'manage_claims',  'Manage claims and appeals'),

-- OT
('ot', 'schedule_surgery',      'Schedule surgery'),
('ot', 'confirm_consent',       'Confirm surgical consent'),
('ot', 'record_procedure',      'Record OT procedure details'),

-- Blood Bank
('blood_bank', 'screen_donor',  'Screen blood donor'),
('blood_bank', 'issue_unit',    'Issue blood unit'),
('blood_bank', 'view',          'View blood bank inventory'),

-- Inventory
('inventory', 'request_item',   'Create purchase request'),
('inventory', 'approve_pr',     'Approve purchase request'),
('inventory', 'receive_items',  'Receive purchased items'),
('inventory', 'issue_items',    'Issue items from store'),

-- HR
('hr', 'manage_employees',      'Create/edit employee records'),
('hr', 'view_attendance',       'View attendance records'),
('hr', 'run_payroll',           'Run payroll'),
('hr', 'view_payroll',          'View payroll data'),

-- Reports
('reports', 'view_operational', 'View operational reports'),
('reports', 'view_financial',   'View financial reports'),
('reports', 'view_clinical',    'View clinical quality reports'),
('reports', 'export',           'Export report data'),

-- AI
('ai', 'use_drafts',            'Use AI draft features (requires review)'),
('ai', 'manage_rules',          'Manage automation rules');


-- ── Default super-admin role for each fresh tenant (applied by onboarding service)
-- Note: The application layer inserts per-tenant roles and assigns all permissions.
-- This seed just defines the permission catalogue.
