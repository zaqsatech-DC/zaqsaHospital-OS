import axios from 'axios';

const BASE_URL =
  import.meta.env.VITE_API_URL ||
  import.meta.env.VITE_API_BASE_URL ||
  '/api';

export const api = axios.create({
  baseURL: BASE_URL,
  timeout: 15_000,
  headers: { 'Content-Type': 'application/json' },
});

// Attach JWT from localStorage on every request
api.interceptors.request.use((config) => {
  const token = localStorage.getItem('accessToken');
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  if (config.data instanceof FormData && config.headers) {
    delete config.headers['Content-Type'];
  }
  return config;
});

// Auto-refresh on 401 (never hijack login/refresh errors or hard-reload /login)
api.interceptors.response.use(
  (res) => res,
  async (error) => {
    const original = error.config;
    const url = String(original?.url || '');
    const isAuthAttempt = url.includes('/auth/login') || url.includes('/auth/refresh');
    if (error.response?.status === 401 && !original?._retry && !isAuthAttempt) {
      original._retry = true;
      const refreshToken = localStorage.getItem('refreshToken');
      if (refreshToken) {
        try {
          const { data } = await axios.post(`${BASE_URL}/auth/refresh`, { refreshToken });
          localStorage.setItem('accessToken', data.accessToken);
          localStorage.setItem('refreshToken', data.refreshToken);
          original.headers.Authorization = `Bearer ${data.accessToken}`;
          return api(original);
        } catch {
          localStorage.clear();
          if (window.location.pathname !== '/login') window.location.href = '/login';
        }
      } else {
        localStorage.clear();
        if (window.location.pathname !== '/login') window.location.href = '/login';
      }
    }
    return Promise.reject(error);
  }
);

// ── Auth ───────────────────────────────────────────────────────────────────
export const authApi = {
  login: (body: { username: string; password: string; tenantId: number; mfaCode?: string }) =>
    api.post('/auth/login', body).then((r) => r.data),
  logout: () =>
    api.post('/auth/logout', { refreshToken: localStorage.getItem('refreshToken') }),
  register: (body: Record<string, unknown>) =>
    api.post('/auth/register', body).then((r) => r.data),
  setupMfa: () =>
    api.post('/auth/mfa/setup').then((r) => r.data),
  verifyMfa: (code: string) =>
    api.post('/auth/mfa/verify', { code }).then((r) => r.data),
  getEntitlements: () =>
    api.get('/auth/entitlements').then((r) => r.data),
};

// ── ZAQSA Super Admin ──────────────────────────────────────────────────────
export const superAdminApi = {
  getRoles: () =>
    api.get('/auth/superadmin/roles').then((r) => r.data),
  getFeatures: () =>
    api.get('/auth/superadmin/features').then((r) => r.data),
  listTenants: () =>
    api.get('/auth/superadmin/tenants').then((r) => r.data),
  getTenant: (id: number) =>
    api.get(`/auth/superadmin/tenants/${id}`).then((r) => r.data),
  createTenant: (body: Record<string, unknown>) =>
    api.post('/auth/superadmin/tenants', body).then((r) => r.data),
  updateSubscription: (id: number, body: Record<string, unknown>) =>
    api.put(`/auth/superadmin/tenants/${id}/subscription`, body).then((r) => r.data),
  updateFeatures: (id: number, features: Record<string, boolean>) =>
    api.put(`/auth/superadmin/tenants/${id}/features`, features).then((r) => r.data),
  updateTenantStatus: (id: number, status: string) =>
    api.put(`/auth/superadmin/tenants/${id}/status`, { status }).then((r) => r.data),
};

// ── Org Management ─────────────────────────────────────────────────────────
export const orgApi = {
  listBranches: (tenantId: number) =>
    api.get('/auth/admin/branches', { params: { tenantId } }).then((r) => r.data),
  createBranch: (body: Record<string, unknown>) =>
    api.post('/auth/admin/branches', body).then((r) => r.data),
  updateBranch: (id: number, tenantId: number, body: Record<string, unknown>) =>
    api.put(`/auth/admin/branches/${id}`, body, { params: { tenantId } }).then((r) => r.data),

  listDepartments: (branchId: number) =>
    api.get('/auth/admin/departments', { params: { branchId } }).then((r) => r.data),
  createDepartment: (body: Record<string, unknown>) =>
    api.post('/auth/admin/departments', body).then((r) => r.data),

  listRoles: (tenantId: number) =>
    api.get('/auth/admin/roles', { params: { tenantId } }).then((r) => r.data),
  createRole: (body: Record<string, unknown>) =>
    api.post('/auth/admin/roles', body).then((r) => r.data),

  listUsers: (tenantId: number, page = 0, size = 20) =>
    api.get('/auth/admin/users', { params: { tenantId, page, size } }).then((r) => r.data),
  getUser: (id: number, tenantId: number) =>
    api.get(`/auth/admin/users/${id}`, { params: { tenantId } }).then((r) => r.data),
  createUser: (body: Record<string, unknown>) =>
    api.post('/auth/admin/users', body).then((r) => r.data),
  updateUser: (id: number, tenantId: number, body: Record<string, unknown>) =>
    api.put(`/auth/admin/users/${id}`, body, { params: { tenantId } }).then((r) => r.data),
  assignRoles: (id: number, tenantId: number, roleSlugs: string[]) =>
    api.put(`/auth/admin/users/${id}/roles`, { roleSlugs }, { params: { tenantId } }).then((r) => r.data),
  deleteUser: (id: number, tenantId: number) =>
    api.delete(`/auth/admin/users/${id}`, { params: { tenantId } }).then((r) => r.data),
};

// ── Patients ───────────────────────────────────────────────────────────────
export const patientApi = {
  search: (q: string, page = 0, size = 50) =>
    api.get('/patients/search', { params: { q, page, size } }).then((r) => r.data),
  get: (id: string) =>
    api.get(`/patients/${id}`).then((r) => r.data),
  getByUhid: (uhid: string) =>
    api.get(`/patients/uhid/${encodeURIComponent(uhid)}`).then((r) => r.data),
  register: (body: Record<string, unknown>) =>
    api.post('/patients', body).then((r) => r.data),
  update: (id: string, body: Record<string, unknown>) =>
    api.put(`/patients/${id}`, body).then((r) => r.data),
  getConfig: () =>
    api.get('/patients/config').then((r) => r.data),
  updateConfig: (body: Record<string, unknown>) =>
    api.put('/patients/config', body).then((r) => r.data),
  verifyBloodGroup: (id: string, body: { bloodGroup?: string; verified: boolean; verifiedBy?: string }) =>
    api.put(`/patients/${id}/blood-group/verify`, body).then((r) => r.data),
  updateAllergyStatus: (id: string, allergyStatus: 'KNOWN' | 'NONE_KNOWN' | 'UNKNOWN') =>
    api.put(`/patients/${id}/allergy-status`, { allergyStatus }).then((r) => r.data),
  getAllergies: (id: string) =>
    api.get(`/patients/${id}/allergies`).then((r) => r.data),
  addAllergy: (id: string, body: Record<string, unknown>) =>
    api.post(`/patients/${id}/allergies`, body).then((r) => r.data),
  getConsents: (id: string) =>
    api.get(`/patients/${id}/consents`).then((r) => r.data),
  addConsent: (id: string, body: Record<string, unknown>) =>
    api.post(`/patients/${id}/consents`, body).then((r) => r.data),
  revokeConsent: (id: string, consentId: string, reason?: string) =>
    api.put(`/patients/${id}/consents/${consentId}/revoke`, { reason }).then((r) => r.data),
  listDocuments: (id: string) =>
    api.get(`/patients/${id}/documents`).then((r) => r.data),
  uploadDocument: (id: string, formData: FormData) =>
    api.post(`/patients/${id}/documents`, formData).then((r) => r.data),
  downloadDocumentBlob: (id: string, docId: string) =>
    api.get(`/patients/${id}/documents/${docId}/download`, { responseType: 'blob' }).then((r) => r.data as Blob),
  deleteDocument: (id: string, docId: string) =>
    api.delete(`/patients/${id}/documents/${docId}`).then((r) => r.data),
  uploadPhoto: (id: string, formData: FormData) =>
    api.post(`/patients/${id}/photo`, formData).then((r) => r.data),
  downloadPhotoBlob: (id: string) =>
    api.get(`/patients/${id}/photo`, { responseType: 'blob' }).then((r) => r.data as Blob),
  checkDuplicates: (body: Record<string, unknown>) =>
    api.post('/patients/duplicates/check', body).then((r) => r.data),
  listDuplicateClusters: () =>
    api.get('/patients/duplicates').then((r) => r.data),
  mergePatients: (body: {
    sourcePatientId: string;
    targetPatientId: string;
    reason?: string;
    mergedBy?: string;
    preferSourceDemographics?: boolean;
  }) => api.post('/patients/merge', body).then((r) => r.data),
};

// ── Appointments ───────────────────────────────────────────────────────────
export const appointmentApi = {
  getSlots: (doctorId: number, date: string) =>
    api.get('/slots', { params: { doctorId, date } }).then((r) => r.data),
  createSlots: (slots: Record<string, unknown>[]) =>
    api.post('/slots', slots).then((r) => r.data),
  blockSlot: (id: number, reason?: string) =>
    api.delete(`/slots/${id}`, { params: { reason } }).then((r) => r.data),
  book: (body: Record<string, unknown>) =>
    api.post('/appointments', body).then((r) => r.data),
  getDepartmentQueue: (departmentId: number, date?: string) =>
    api.get(`/appointments/queue/${departmentId}`, { params: date ? { date } : undefined }).then((r) => r.data),
  getDoctorAppointments: (doctorId: number, date?: string) =>
    api.get(`/appointments/doctor/${doctorId}`, { params: date ? { date } : undefined }).then((r) => r.data),
  updateStatus: (id: number, body: { status: string; reason?: string; updatedBy?: string }) =>
    api.put(`/appointments/${id}/status`, body).then((r) => r.data),
  generateToken: (id: number) =>
    api.post(`/appointments/${id}/token`).then((r) => r.data),
};

// ── EMR ────────────────────────────────────────────────────────────────────
export const emrApi = {
  openEncounter: (body: Record<string, unknown>) =>
    api.post('/emr/encounters', body).then((r) => r.data),
  getEncounter: (id: string) =>
    api.get(`/emr/encounters/${id}`).then((r) => r.data),
  getPatientEncounters: (patientId: string) =>
    api.get(`/emr/encounters/patient/${patientId}`).then((r) => r.data),
  closeEncounter: (id: string, closedBy: string) =>
    api.put(`/emr/encounters/${id}/close`, null, { params: { closedBy } }).then((r) => r.data),
  getVitals: (encounterId: string) =>
    api.get(`/emr/vitals/encounter/${encounterId}`).then((r) => r.data),
  recordVitals: (body: Record<string, unknown>) =>
    api.post('/emr/vitals', body).then((r) => r.data),
  getNotes: (encounterId: string) =>
    api.get(`/emr/notes/encounter/${encounterId}`).then((r) => r.data),
  createNote: (body: Record<string, unknown>) =>
    api.post('/emr/notes', body).then((r) => r.data),
  signNote: (id: string, body: { signerId: string; signerRole: string }) =>
    api.post(`/emr/notes/${id}/sign`, body).then((r) => r.data),
};

// ── Billing ────────────────────────────────────────────────────────────────
export const billingApi = {
  getLedger: (from?: string, to?: string) =>
    api.get('/billing/ledger', { params: { ...(from ? { from } : {}), ...(to ? { to } : {}) } }).then((r) => r.data),
  getInvoice: (id: string) =>
    api.get(`/billing/invoices/${id}`).then((r) => r.data),
  generateInvoice: (body: Record<string, unknown>) =>
    api.post('/billing/invoices', body).then((r) => r.data),
  getEncounterCharges: (encounterId: string) =>
    api.get(`/billing/charges/encounter/${encounterId}`).then((r) => r.data),
  postCharge: (body: Record<string, unknown>) =>
    api.post('/billing/charges', body).then((r) => r.data),
  collectPayment: (body: Record<string, unknown>) =>
    api.post('/billing/payments', body).then((r) => r.data),
};

// ── Reports ────────────────────────────────────────────────────────────────
export const reportApi = {
  bedOccupancy: (params?: { report_date?: string; branch_id?: number }) =>
    api.get('/reports/bed-occupancy', { params }).then((r) => r.data),
  revenueSummary: (params?: { from_date?: string; to_date?: string; branch_id?: number }) =>
    api.get('/reports/revenue-summary', { params: { ...params, format: 'json' } }).then((r) => r.data),
  exportRevenue: async (format: 'pdf' | 'excel', params?: { from_date?: string; to_date?: string; branch_id?: number }) => {
    const res = await api.get('/reports/revenue-summary', {
      params: { ...params, format },
      responseType: 'blob',
    });
    const url = URL.createObjectURL(res.data);
    const a = document.createElement('a');
    a.href = url;
    a.download = format === 'pdf' ? 'revenue_summary.pdf' : 'revenue_summary.xlsx';
    a.click();
    URL.revokeObjectURL(url);
  },
  opdStatistics: (params?: { from_date?: string; to_date?: string }) =>
    api.get('/reports/opd-statistics', { params }).then((r) => r.data),
  pharmacyStockAlert: () =>
    api.get('/reports/pharmacy-stock-alert').then((r) => r.data),
};

// ── IPD ────────────────────────────────────────────────────────────────────
export const ipdApi = {
  getBedBoard: () =>
    api.get('/ipd/beds/board').then((r) => r.data),
  getAvailableBeds: (params?: { wardId?: string; bedType?: string }) =>
    api.get('/ipd/beds/available', { params }).then((r) => r.data),
  getAdmission: (id: string) =>
    api.get(`/ipd/admissions/${id}`).then((r) => r.data),
  admitPatient: (body: Record<string, unknown>) =>
    api.post('/ipd/admissions', body).then((r) => r.data),
};

// ── Pharmacy ───────────────────────────────────────────────────────────────
export const pharmacyApi = {
  listDrugs: (q?: string, page = 0, size = 20) =>
    api.get('/pharmacy/drugs', { params: { ...(q ? { q } : {}), page, size } }).then((r) => r.data),
  createDrug: (body: Record<string, unknown>) =>
    api.post('/pharmacy/drugs', body).then((r) => r.data),
  listStock: (locationId?: number, page = 0, size = 20) =>
    api.get('/pharmacy/stock', { params: { ...(locationId ? { locationId } : {}), page, size } }).then((r) => r.data),
  getDispenseQueue: (page = 0, size = 20) =>
    api.get('/pharmacy/dispense/queue', { params: { page, size } }).then((r) => r.data),
  getAlerts: () =>
    api.get('/pharmacy/alerts').then((r) => r.data),
};

// ── Lab LIMS ───────────────────────────────────────────────────────────────
export const labApi = {
  getWorklist: (department?: string) =>
    api.get('/lab/worklist', { params: department ? { department } : undefined }).then((r) => r.data),
  getOrder: (id: number) =>
    api.get(`/lab/orders/${id}`).then((r) => r.data),
  getByBarcode: (barcode: string) =>
    api.get(`/lab/orders/barcode/${encodeURIComponent(barcode)}`).then((r) => r.data),
  createOrder: (body: Record<string, unknown>) =>
    api.post('/lab/orders', body).then((r) => r.data),
};

// ── Radiology RIS ──────────────────────────────────────────────────────────
export const radiologyApi = {
  listOrders: (status = 'ORDERED') =>
    api.get('/radiology/orders', { params: { status } }).then((r) => r.data),
  getOrder: (id: number) =>
    api.get(`/radiology/orders/${id}`).then((r) => r.data),
  orderScan: (body: Record<string, unknown>) =>
    api.post('/radiology/orders', body).then((r) => r.data),
};

// ── Inventory & Support ────────────────────────────────────────────────────
export const inventoryApi = {
  listVendors: () =>
    api.get('/inventory/procurement/vendors').then((r) => r.data),
  listPurchaseRequests: () =>
    api.get('/inventory/procurement/purchase-requests').then((r) => r.data),
  listPurchaseOrders: () =>
    api.get('/inventory/procurement/purchase-orders').then((r) => r.data),
  listBiomedicalAssets: (branchId: number) =>
    api.get('/inventory/biomedical-assets', { params: { branchId } }).then((r) => r.data),
  registerBiomedicalAsset: (body: Record<string, unknown>) =>
    api.post('/inventory/biomedical-assets', body).then((r) => r.data),
};

// ── HR & Payroll ───────────────────────────────────────────────────────────
export const hrApi = {
  listStaff: (activeOnly = false) =>
    api.get('/hr/staff', { params: { activeOnly } }).then((r) => r.data),
  onboardStaff: (body: Record<string, unknown>) =>
    api.post('/hr/staff', body).then((r) => r.data),
  listPayrollRuns: () =>
    api.get('/hr/payroll/runs').then((r) => r.data),
  listAttendanceSummary: (date?: string) =>
    api.get('/hr/attendance/summary', { params: date ? { date } : undefined }).then((r) => r.data),
  listAttendanceLogs: (date?: string, staffId?: number) =>
    api.get('/hr/attendance/logs', {
      params: { ...(date ? { date } : {}), ...(staffId ? { staffId } : {}) },
    }).then((r) => r.data),
  listBiometrics: (staffId?: number) =>
    api.get('/hr/attendance/templates', { params: staffId ? { staffId } : undefined }).then((r) => r.data),
  enrollBiometric: (body: Record<string, unknown>) =>
    api.post('/hr/attendance/enroll', body).then((r) => r.data),
  revokeBiometric: (id: number) =>
    api.delete(`/hr/attendance/templates/${id}`),
  recordFingerprintPunch: (body: Record<string, unknown>) =>
    api.post('/hr/attendance/punch', body).then((r) => r.data),
};

// ── AI Clinical Assistant ──────────────────────────────────────────────────
export const aiApi = {
  checkDrugInteractions: (medications: string[]) =>
    api.post('/ai/drug-interactions', { medications }).then((r) => r.data),
  draftDischargeSummary: (body: Record<string, unknown>) =>
    api.post('/ai/discharge-summary', body).then((r) => r.data),
};

// ── Public Self-Registration & Appointment Booking (no JWT) ────────────────
const publicClient = axios.create({
  baseURL: BASE_URL,
  timeout: 15_000,
  headers: { 'Content-Type': 'application/json' },
});

export const publicApi = {
  getCatalog: (tenantId = 1, branchId = 1) =>
    publicClient.get('/public/catalog', { params: { tenantId, branchId } }).then((r) => r.data),
  getSlots: (doctorId: number, date: string, tenantId = 1) =>
    publicClient.get('/public/slots', { params: { doctorId, date, tenantId } }).then((r) => r.data),
  bookAppointment: (body: Record<string, unknown>) =>
    publicClient.post('/public/appointments/book', body).then((r) => r.data),
};
