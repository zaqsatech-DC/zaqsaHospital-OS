// Declarative Route-Level RBAC Policy for ZAQSA Hospital OS API Gateway
// Aligned with ZAQSA 13-role governance structure + subscription enforcement

const ADMIN = ['HOSPITAL_ADMIN'];
const CLINICAL_LEAD = [
  'DOCTOR',
  'ATTENDING_PHYSICIAN',
  'SENIOR_CLINICIAN',
  'RESIDENT',
  'SURGEON',
  'MEDICAL_DIRECTOR',
  'MEDICAL_SUPERINTENDENT',
];

/**
 * Rules are evaluated top-to-bottom; first matching rule wins.
 */
const RBAC_RULES = [
  // Internal service-only auth endpoints blocked externally
  { prefix: '/auth/internal',     roles: [] },

  // ZAQSA Super Admin platform control (tenants, subscriptions, feature entitlements, roles)
  { prefix: '/auth/superadmin',   roles: ['SUPER_ADMIN'] },

  // Auth self-service (authenticated user actions)
  { prefix: '/auth/entitlements', roles: ['*'] },
  { prefix: '/auth/logout',       roles: ['*'] },
  { prefix: '/auth/mfa',          roles: ['*'] },
  { prefix: '/auth/register',     roles: [...ADMIN, 'SUPER_ADMIN', 'HR', 'HR_ADMIN'] },

  // Module 01 & 02: Organisation & Access Management (Admin & ZAQSA Super Admin)
  { prefix: '/auth/admin/users',       roles: [...ADMIN, 'SUPER_ADMIN', 'HR', 'HR_ADMIN'] },
  { prefix: '/auth/admin/roles',       roles: [...ADMIN, 'SUPER_ADMIN'] },
  { prefix: '/auth/admin/branches',    methods: ['GET'], roles: ['*'] },
  { prefix: '/auth/admin/branches',    roles: [...ADMIN, 'SUPER_ADMIN'] },
  { prefix: '/auth/admin/departments', methods: ['GET'], roles: ['*'] },
  { prefix: '/auth/admin/departments', roles: [...ADMIN, 'SUPER_ADMIN', 'DEPARTMENT_HEAD', 'MEDICAL_DIRECTOR'] },
  { prefix: '/auth/admin',             roles: [...ADMIN, 'SUPER_ADMIN'] },

  // Module 20: HR & Payroll
  { prefix: '/hr/attendance/enroll',    methods: ['POST'],   roles: [...ADMIN, 'HR', 'HR_ADMIN', 'DEPARTMENT_HEAD'] },
  { prefix: '/hr/attendance/templates', methods: ['DELETE'], roles: [...ADMIN, 'HR', 'HR_ADMIN', 'DEPARTMENT_HEAD'] },
  { prefix: '/hr/attendance',                                roles: ['*'] },
  { prefix: '/hr/payroll/staff',        methods: ['GET'],    roles: ['*'] },
  { prefix: '/hr/payroll',        roles: [...ADMIN, 'OWNER', 'HR', 'HR_ADMIN', 'FINANCE_ADMIN', 'PAYROLL_ADMIN'] },
  { prefix: '/hr',                roles: [...ADMIN, 'OWNER', 'HR', 'HR_ADMIN', 'DEPARTMENT_HEAD'] },

  // Module 06 & 09: EMR (Physicians, Medical Superintendent, Nurses, Emergency, ICU)
  { prefix: '/emr/notes',                     methods: ['POST', 'PUT', 'PATCH'], roles: [...ADMIN, ...CLINICAL_LEAD, 'EMERGENCY', 'ICU_STAFF', 'EMR_AMENDER'] },
  { prefix: '/emr/medication-orders',         methods: ['POST', 'PUT', 'PATCH'], roles: [...ADMIN, ...CLINICAL_LEAD, 'ICU_STAFF'] },
  { prefix: '/emr/medication-administrations',methods: ['POST', 'PUT', 'PATCH'], roles: [...ADMIN, 'NURSE', 'ICU_STAFF', 'EMERGENCY', ...CLINICAL_LEAD] },
  { prefix: '/emr/vitals',                    methods: ['POST', 'PUT'],          roles: [...ADMIN, 'NURSE', 'EMERGENCY', 'ICU_STAFF', ...CLINICAL_LEAD] },
  { prefix: '/emr/diagnoses',                 methods: ['POST', 'PUT'],          roles: [...ADMIN, ...CLINICAL_LEAD, 'EMERGENCY', 'ICU_STAFF'] },
  { prefix: '/emr/encounters',                methods: ['POST', 'PUT', 'PATCH'], roles: [...ADMIN, 'NURSE', 'EMERGENCY', 'ICU_STAFF', 'OT_COORDINATOR', 'RECEPTIONIST', ...CLINICAL_LEAD] },
  { prefix: '/emr',                           methods: ['GET'],                  roles: [...ADMIN, 'NURSE', 'EMERGENCY', 'ICU_STAFF', 'OT_COORDINATOR', 'PHARMACIST', ...CLINICAL_LEAD, 'PATIENT'] },

  // Module 05 & 18: Patient Registry (SUPER_ADMIN restricted to tenants/subscriptions/configs, not clinical PHI)
  { prefix: '/patients',          methods: ['POST', 'PUT', 'PATCH', 'DELETE'], roles: [...ADMIN, 'RECEPTIONIST', 'NURSE', 'EMERGENCY', 'ICU_STAFF', 'OT_COORDINATOR', ...CLINICAL_LEAD] },
  { prefix: '/patients',          methods: ['GET'],                  roles: [...ADMIN, 'OWNER', 'RECEPTIONIST', 'NURSE', 'EMERGENCY', 'ICU_STAFF', 'OT_COORDINATOR', 'PHARMACIST', 'LAB_TECH', 'RADIOLOGIST', 'BILLING', 'CLAIMS', ...CLINICAL_LEAD, 'PATIENT'] },

  // Module 05: Appointments, Slots & OPD Token Queue
  { prefix: '/queue/public',      roles: [] },
  { prefix: '/queue/demo/reset',  methods: ['POST'], roles: [...ADMIN, 'RECEPTIONIST', 'NURSE', ...CLINICAL_LEAD] },
  { prefix: '/queue/timings',     methods: ['PUT', 'POST', 'DELETE'], roles: [...ADMIN, 'SUPER_ADMIN', ...CLINICAL_LEAD] },
  { prefix: '/queue/timings',     methods: ['GET'], roles: ['*'] },
  { prefix: '/queue/tokens',      pattern: /^\/queue\/tokens\/\d+\/(call|complete|skip|recall)$/, methods: ['POST'], roles: [...ADMIN, ...CLINICAL_LEAD, 'NURSE'] },
  { prefix: '/queue/doctors',     pattern: /^\/queue\/doctors\/\d+\/(complete-and-call-next|session)$/, methods: ['POST'], roles: [...ADMIN, ...CLINICAL_LEAD, 'NURSE'] },
  { prefix: '/queue/tokens',      pattern: /^\/queue\/tokens\/\d+\/cancel$/, methods: ['POST'], roles: [...ADMIN, 'RECEPTIONIST', ...CLINICAL_LEAD, 'NURSE'] },
  { prefix: '/queue/tokens',      methods: ['POST'], roles: [...ADMIN, 'RECEPTIONIST', ...CLINICAL_LEAD, 'NURSE'] },
  { prefix: '/queue',             methods: ['GET'], roles: [...ADMIN, 'OWNER', 'RECEPTIONIST', 'NURSE', 'EMERGENCY', ...CLINICAL_LEAD] },
  { prefix: '/slots',             methods: ['POST', 'DELETE', 'PUT'], roles: [...ADMIN, 'RECEPTIONIST', ...CLINICAL_LEAD] },
  { prefix: '/slots',             methods: ['GET'],                   roles: ['*'] },
  { prefix: '/appointments',      roles: [...ADMIN, 'RECEPTIONIST', 'NURSE', 'EMERGENCY', ...CLINICAL_LEAD, 'PATIENT'] },

  // Module 08, 10, 14: IPD, ICU & Operation Theatre
  { prefix: '/ipd/surgeries',     roles: [...ADMIN, 'SURGEON', 'OT_COORDINATOR', 'OT_STAFF', 'ANESTHETIST', 'NURSE', ...CLINICAL_LEAD] },
  { prefix: '/ipd',               roles: [...ADMIN, 'ADMISSION_CLERK', 'NURSE', 'ICU_STAFF', 'EMERGENCY', 'OT_COORDINATOR', ...CLINICAL_LEAD] },

  // Module 15 & 16: Billing, Payments & Insurance Claims
  { prefix: '/billing/payments',  methods: ['POST'], roles: [...ADMIN, 'BILLING', 'CASHIER', 'FINANCE', 'FINANCE_ADMIN', 'PHARMACIST', 'PATIENT'] },
  { prefix: '/billing/invoices',  methods: ['GET'],  roles: [...ADMIN, 'OWNER', 'BILLING', 'CASHIER', 'FINANCE', 'FINANCE_ADMIN', 'PHARMACIST', 'CLAIMS', 'PATIENT'] },
  { prefix: '/billing',           roles: [...ADMIN, 'OWNER', 'BILLING', 'CASHIER', 'FINANCE', 'FINANCE_ADMIN', 'PHARMACIST', 'CLAIMS'] },

  // Module 13: Pharmacy
  { prefix: '/pharmacy/drugs',    methods: ['GET'], roles: [...ADMIN, 'PHARMACIST', 'NURSE', 'ICU_STAFF', ...CLINICAL_LEAD] },
  { prefix: '/pharmacy',          roles: [...ADMIN, 'PHARMACIST'] },

  // Module 11: Laboratory LIMS
  { prefix: '/lab/orders',        methods: ['POST'], roles: [...ADMIN, 'LAB_TECH', 'PATHOLOGIST', 'NURSE', 'EMERGENCY', 'ICU_STAFF', ...CLINICAL_LEAD] },
  { prefix: '/lab',               methods: ['GET'],  roles: [...ADMIN, 'LAB_TECH', 'PATHOLOGIST', 'NURSE', 'EMERGENCY', 'ICU_STAFF', ...CLINICAL_LEAD, 'PATIENT'] },
  { prefix: '/lab',               roles: [...ADMIN, 'LAB_TECH', 'PATHOLOGIST'] },

  // Module 12: Radiology RIS
  { prefix: '/radiology/orders',  methods: ['POST'], roles: [...ADMIN, 'RADIOLOGIST', 'RADIOLOGY_TECH', 'EMERGENCY', 'ICU_STAFF', ...CLINICAL_LEAD] },
  { prefix: '/radiology',         methods: ['GET'],  roles: [...ADMIN, 'RADIOLOGIST', 'RADIOLOGY_TECH', 'NURSE', 'EMERGENCY', 'ICU_STAFF', ...CLINICAL_LEAD, 'PATIENT'] },
  { prefix: '/radiology',         roles: [...ADMIN, 'RADIOLOGIST', 'RADIOLOGY_TECH'] },

  // Module 19, 21, 22, 23, 24, 26: Inventory & Support Services
  { prefix: '/inventory/housekeeping', roles: [...ADMIN, 'HOUSEKEEPING', 'NURSE', 'STOREKEEPER'] },
  { prefix: '/inventory/dietary',      roles: [...ADMIN, 'DIETITIAN', 'KITCHEN', 'NURSE', ...CLINICAL_LEAD] },
  { prefix: '/inventory/blood-bank',   roles: [...ADMIN, 'BLOOD_BANK', 'ICU_STAFF', 'EMERGENCY', ...CLINICAL_LEAD] },
  { prefix: '/inventory',              roles: [...ADMIN, 'STOREKEEPER', 'PURCHASING', 'CSSD', 'BIOMEDICAL', 'PHARMACIST'] },

  // Module 31 & 32: AI & Reports
  { prefix: '/ai',                roles: [...ADMIN, 'PHARMACIST', ...CLINICAL_LEAD] },
  { prefix: '/reports',           roles: [...ADMIN, 'OWNER', 'EXECUTIVE', 'FINANCE', 'FINANCE_ADMIN', 'BILLING', 'HR', 'HR_ADMIN', ...CLINICAL_LEAD] },

  // Notifications
  { prefix: '/notifications',     roles: [...ADMIN, 'SYSTEM'] },
];

function authorize(req, res, next) {
  if (!req.user) return next();

  const userRoles = Array.isArray(req.user.roles)
    ? req.user.roles.map(r => String(r).toUpperCase())
    : [];

  const path = req.path;
  const method = req.method.toUpperCase();

  for (const rule of RBAC_RULES) {
    if (!path.startsWith(rule.prefix)) continue;
    if (rule.pattern && !rule.pattern.test(path)) continue;
    if (rule.methods && !rule.methods.includes(method)) continue;

    if (rule.roles.includes('*')) return next();

    const allowed = rule.roles.some(r => userRoles.includes(r));
    if (!allowed) {
      return res.status(403).json({
        error: 'Forbidden',
        detail: `Role(s) [${userRoles.join(', ')}] not authorized for ${method} ${path}`,
      });
    }
    return next();
  }

  return next();
}

module.exports = { authorize, RBAC_RULES };
