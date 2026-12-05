// API Gateway — Node.js / Express
// Routes all requests to downstream microservices with JWT auth + rate limiting

const express = require('express');
const { createProxyMiddleware } = require('http-proxy-middleware');
const rateLimit = require('express-rate-limit');
const helmet = require('helmet');
const morgan = require('morgan');
const jwt = require('jsonwebtoken');
const Redis = require('ioredis');
const promClient = require('prom-client');
const { authorize } = require('./rbac');

const app = express();
const PORT = process.env.PORT || 8080;

// ── Prometheus metrics ──────────────────────────────────────────────────────
const register = new promClient.Registry();
promClient.collectDefaultMetrics({ register });

const httpRequestDuration = new promClient.Histogram({
  name: 'http_request_duration_seconds',
  help: 'HTTP request duration in seconds',
  labelNames: ['method', 'route', 'status_code'],
  buckets: [0.05, 0.1, 0.3, 0.5, 1, 2, 5],
  registers: [register],
});

// ── Redis client (token blacklist / cache) ──────────────────────────────────
const redis = new Redis(process.env.REDIS_URL);

// ── Middleware ──────────────────────────────────────────────────────────────
app.use(helmet({ crossOriginResourcePolicy: false }));
app.use(morgan('combined'));

// Configurable CORS for web & mobile clients
const allowedOrigins = (process.env.CORS_ORIGINS || 'http://localhost:3000,http://localhost:3001,http://localhost:5173,http://localhost:4173,http://127.0.0.1:3000,http://127.0.0.1:3001,http://127.0.0.1:5173,http://127.0.0.1:4173,http://localhost,https://localhost,capacitor://localhost')
  .split(',')
  .map(o => o.trim())
  .filter(Boolean);

app.use((req, res, next) => {
  const origin = req.headers.origin;
  if (origin && (allowedOrigins.includes('*') || allowedOrigins.includes(origin))) {
    res.setHeader('Access-Control-Allow-Origin', origin);
    res.setHeader('Vary', 'Origin');
    res.setHeader('Access-Control-Allow-Credentials', 'true');
    res.setHeader('Access-Control-Allow-Methods', 'GET,POST,PUT,PATCH,DELETE,OPTIONS');
    res.setHeader('Access-Control-Allow-Headers', 'Authorization,Content-Type,X-Idempotency-Key,X-Requested-With');
    res.setHeader('Access-Control-Max-Age', '86400');
  }
  if (req.method === 'OPTIONS') {
    return res.sendStatus(204);
  }
  next();
});
// Note: do NOT call express.json() globally before http-proxy-middleware,
// otherwise the request stream is consumed and proxied POST/PUT requests hang.

// Metrics endpoint
app.get('/metrics', async (req, res) => {
  res.set('Content-Type', register.contentType);
  res.end(await register.metrics());
});

// Health check
app.get('/health', (_, res) => res.json({ status: 'UP', timestamp: new Date() }));

// Global rate limit
const globalLimiter = rateLimit({
  windowMs: 60 * 1000,
  max: 200,
  standardHeaders: true,
  legacyHeaders: false,
});
app.use(globalLimiter);

// Auth rate limit (applied to credential/reset endpoints)
const authLimiter = rateLimit({
  windowMs: 60 * 1000,
  max: 30,
  message: { error: 'Too many auth attempts, slow down.' },
});

// ── JWT Validation Middleware ────────────────────────────────────────────────
const PUBLIC_PATHS = [
  '/auth/login',
  '/auth/refresh',
  '/auth/forgot-password',
  '/auth/reset-password',
  '/public/',
  '/health',
  '/metrics',
];

async function authenticate(req, res, next) {
  // Prevent external header spoofing on both public and authenticated routes
  delete req.headers['x-user-id'];
  delete req.headers['x-tenant-id'];
  delete req.headers['x-user-roles'];
  delete req.headers['x-user-role'];
  delete req.headers['x-branch-id'];

  const isPublic = PUBLIC_PATHS.some(p => req.path.startsWith(p));
  if (isPublic) return next();

  const authHeader = req.headers['authorization'];
  if (!authHeader?.startsWith('Bearer ')) {
    return res.status(401).json({ error: 'Missing Authorization header' });
  }

  const token = authHeader.split(' ')[1];

  // Check token blacklist in Redis
  const blacklisted = await redis.get(`blacklist:${token}`);
  if (blacklisted) {
    return res.status(401).json({ error: 'Token has been revoked' });
  }

  try {
    const payload = jwt.verify(token, process.env.JWT_SECRET);
    req.user = payload;
    const roles = Array.isArray(payload.roles) ? payload.roles : [];
    // Forward user context to downstream services (lowercase keys, string values)
    req.headers['x-user-id']    = String(payload.sub ?? '');
    req.headers['x-tenant-id']  = String(payload.tenantId ?? '');
    req.headers['x-user-roles'] = JSON.stringify(roles);
    req.headers['x-user-role']  = String(roles[0] ?? '');
    req.headers['x-branch-id']  = String(payload.branchId ?? '');
    next();
  } catch (err) {
    return res.status(401).json({ error: 'Invalid or expired token' });
  }
}

app.use(authenticate);
app.use(authorize);

// ── Subscription Feature Entitlement Enforcement ────────────────────────────
const entitlementCache = new Map(); // tenantId -> { data, fetchedAt }
const ENTITLEMENT_TTL_MS = 3000;

async function getTenantEntitlements(tenantId) {
  const key = String(tenantId || '1');
  const cached = entitlementCache.get(key);
  if (cached && (Date.now() - cached.fetchedAt) < ENTITLEMENT_TTL_MS) {
    return cached.data;
  }
  const resp = await serviceJson(`${process.env.AUTH_SERVICE_URL}/internal/entitlements/${encodeURIComponent(key)}`);
  if (resp.ok && resp.data) {
    entitlementCache.set(key, { data: resp.data, fetchedAt: Date.now() });
    return resp.data;
  }
  return null;
}

const FEATURE_PREFIX_MAP = [
  { prefix: '/ipd/surgeries', feature: 'OT' },
  { prefix: '/patients',      feature: 'PATIENTS' },
  { prefix: '/appointments',  feature: 'APPOINTMENTS' },
  { prefix: '/slots',         feature: 'APPOINTMENTS' },
  { prefix: '/emr',           feature: 'EMR' },
  { prefix: '/ipd',           feature: 'IPD' },
  { prefix: '/lab',           feature: 'LAB' },
  { prefix: '/radiology',     feature: 'RADIOLOGY' },
  { prefix: '/pharmacy',      feature: 'PHARMACY' },
  { prefix: '/billing',       feature: 'BILLING' },
  { prefix: '/inventory',     feature: 'INVENTORY' },
  { prefix: '/hr',            feature: 'HR_ATTENDANCE' },
  { prefix: '/reports',       feature: 'REPORTS' },
  { prefix: '/ai',            feature: 'AI_TOOLS' },
];

async function enforceSubscriptionFeature(req, res, next) {
  // Bust local gateway cache whenever Super Admin mutates subscriptions or feature flags
  if (req.path.startsWith('/auth/superadmin') && req.method !== 'GET') {
    entitlementCache.clear();
  }
  if (!req.user) return next();

  const roles = Array.isArray(req.user.roles) ? req.user.roles.map(r => String(r).toUpperCase()) : [];
  if (roles.includes('SUPER_ADMIN')) return next();

  if (req.path.startsWith('/auth') || req.path.startsWith('/health') || req.path.startsWith('/metrics')) {
    return next();
  }

  try {
    const ent = await getTenantEntitlements(req.user.tenantId);
    if (!ent) return next();

    if (ent.tenantStatus === 'SUSPENDED' || ent.subscriptionStatus === 'SUSPENDED') {
      return res.status(403).json({
        error: 'Subscription Suspended',
        detail: `${ent.tenantName || 'Hospital'} subscription is currently suspended by ZAQSA Super Admin.`,
      });
    }

    const match = FEATURE_PREFIX_MAP.find(m => req.path.startsWith(m.prefix));
    if (match && ent.featureMap && ent.featureMap[match.feature] === false) {
      return res.status(403).json({
        error: 'Module Disabled by Subscription',
        featureKey: match.feature,
        detail: `The ${match.feature} module is not enabled for ${ent.tenantName || 'this hospital'} under its current subscription plan.`,
      });
    }
  } catch (err) {
    console.warn('Entitlement check warning:', err.message);
  }
  return next();
}

app.use(enforceSubscriptionFeature);

// ── Request duration tracking ────────────────────────────────────────────────
app.use((req, res, next) => {
  const end = httpRequestDuration.startTimer();
  res.on('finish', () => {
    end({ method: req.method, route: req.route?.path || req.path, status_code: res.statusCode });
  });
  next();
});

// ── Proxy helper ─────────────────────────────────────────────────────────────
function proxy(target, pathRewrite = {}) {
  return createProxyMiddleware({
    target,
    changeOrigin: true,
    pathRewrite,
    on: {
      error: (err, req, res) => {
        console.error(`Proxy error → ${target}:`, err.message);
        res.status(502).json({ error: 'Service temporarily unavailable' });
      },
    },
  });
}

// ── Public Self-Registration & Appointment Booking (unauthenticated) ──────────
const publicBookingLimiter = rateLimit({
  windowMs: 60 * 1000,
  max: 30,
  message: { error: 'Too many public booking requests, please try again shortly.' },
});

function toNumericPatientId(uuid, uhid) {
  if (uhid === 'MUM2026000001') return 1;
  const hex = String(uuid || '').replace(/-/g, '').slice(0, 8);
  const n = parseInt(hex || '1', 16);
  return (Number.isFinite(n) ? (n % 900000000) : 1000) + 1000;
}

async function serviceJson(url, options = {}) {
  const res = await fetch(url, { signal: AbortSignal.timeout(15_000), ...options });
  const text = await res.text();
  let data = null;
  try { data = text ? JSON.parse(text) : null; } catch { data = { message: text }; }
  return { ok: res.ok, status: res.status, data };
}

app.get('/public/catalog', publicBookingLimiter, async (req, res) => {
  const tenantId = String(req.query.tenantId || '1');
  const branchId = String(req.query.branchId || '1');
  try {
    const ent = await getTenantEntitlements(tenantId);
    if (ent && (ent.tenantStatus === 'SUSPENDED' || ent.featureMap?.PUBLIC_PORTAL === false)) {
      return res.status(403).json({ error: 'Public online portal is disabled for this hospital subscription.' });
    }
  } catch { /* fallback open if auth warming */ }
  const svcToken = jwt.sign(
    { tenantId: Number(tenantId), branchId: Number(branchId), roles: ['HOSPITAL_ADMIN'] },
    process.env.JWT_SECRET,
    { subject: '0', expiresIn: '30s' },
  );
  const hdrs = {
    Authorization: `Bearer ${svcToken}`,
    'X-Tenant-Id': tenantId,
    'X-Branch-Id': branchId,
  };

  try {
    const [deptResp, userResp] = await Promise.all([
      serviceJson(`${process.env.AUTH_SERVICE_URL}/admin/departments?branchId=${encodeURIComponent(branchId)}`, { headers: hdrs }),
      serviceJson(`${process.env.AUTH_SERVICE_URL}/admin/users?tenantId=${encodeURIComponent(tenantId)}&size=100`, { headers: hdrs }),
    ]);

    const depts = Array.isArray(deptResp.data) ? deptResp.data : [];
    const safeDepts = depts
      .filter((d) => d.isActive !== false && ['OPD', 'EMERGENCY', 'IPD', 'ICU'].includes(String(d.type || '').toUpperCase()))
      .map((d) => ({ id: d.id, name: d.name, code: d.code, type: d.type }));

    const rawUsers = Array.isArray(userResp.data?.content) ? userResp.data.content : [];
    const doctorRoles = new Set(['DOCTOR', 'ATTENDING_PHYSICIAN', 'SENIOR_CLINICIAN', 'SURGEON', 'MEDICAL_DIRECTOR']);
    const safeDoctors = rawUsers
      .filter((u) => u.status === 'ACTIVE' && Array.isArray(u.roles) && u.roles.some((r) => doctorRoles.has(String(r).toUpperCase())))
      .map((u) => ({ id: u.id, fullName: u.fullName, departmentId: u.departmentId || 1 }));

    return res.json({ tenantId: Number(tenantId), branchId: Number(branchId), departments: safeDepts, doctors: safeDoctors });
  } catch (err) {
    console.error('Public catalog error:', err.message);
    return res.status(502).json({ error: 'Unable to load hospital booking catalog' });
  }
});

app.get('/public/slots', publicBookingLimiter, async (req, res) => {
  const tenantId = String(req.query.tenantId || '1');
  const doctorId = req.query.doctorId;
  const date = req.query.date;
  if (!doctorId || !date) {
    return res.status(400).json({ error: 'doctorId and date (YYYY-MM-DD) are required' });
  }
  try {
    const resp = await serviceJson(
      `${process.env.APPOINTMENT_SERVICE_URL}/slots?doctorId=${encodeURIComponent(doctorId)}&date=${encodeURIComponent(date)}`,
      { headers: { 'X-Tenant-Id': tenantId } },
    );
    if (!resp.ok) return res.status(resp.status).json(resp.data || { error: 'Failed to load slots' });
    const slots = (Array.isArray(resp.data) ? resp.data : [])
      .filter((s) => !s.isBlocked && (s.availableCapacity == null || s.availableCapacity > 0))
      .map((s) => ({
        id: s.id,
        doctorId: s.doctorId,
        departmentId: s.departmentId,
        slotDate: s.slotDate,
        startTime: s.startTime,
        endTime: s.endTime,
        availableCapacity: s.availableCapacity,
        maxCapacity: s.maxCapacity,
        slotType: s.slotType,
      }));
    return res.json(slots);
  } catch (err) {
    console.error('Public slots error:', err.message);
    return res.status(502).json({ error: 'Appointment service unavailable' });
  }
});

app.post('/public/appointments/book', publicBookingLimiter, express.json(), async (req, res) => {
  const body = req.body || {};
  const tenantId = String(body.tenantId || '1');
  const branchId = String(body.branchId || '1');
  const hdrs = { 'X-Tenant-Id': tenantId, 'X-Branch-Id': branchId, 'Content-Type': 'application/json' };

  if (!body.slotId || !body.doctorId || !body.departmentId) {
    return res.status(400).json({ error: 'doctorId, departmentId, and slotId are required' });
  }

  try {
    let patient = null;
    let isNewPatient = false;

    if (body.patientUhid && String(body.patientUhid).trim()) {
      const uhid = String(body.patientUhid).trim().toUpperCase();
      const lookup = await serviceJson(
        `${process.env.PATIENT_SERVICE_URL}/patients/uhid/${encodeURIComponent(uhid)}`,
        { headers: { 'X-Tenant-Id': tenantId } },
      );
      if (!lookup.ok) {
        return res.status(lookup.status === 404 ? 404 : lookup.status).json({
          error: lookup.status === 404 ? `No patient record found for UHID ${uhid}` : (lookup.data?.detail || lookup.data?.message || 'Patient lookup failed'),
        });
      }
      patient = lookup.data;
    } else {
      if (!body.firstName || !body.lastName || !body.phone || !body.dateOfBirth || !body.gender) {
        return res.status(400).json({ error: 'firstName, lastName, phone, dateOfBirth, and gender are required for new patient registration' });
      }
      const regPayload = {
        branchId,
        branchCode: 'MUM',
        firstName: String(body.firstName).trim(),
        lastName: String(body.lastName).trim(),
        dateOfBirth: String(body.dateOfBirth).trim(),
        gender: String(body.gender).trim().toUpperCase(),
        phone: String(body.phone).trim(),
        ...(body.email ? { email: String(body.email).trim() } : {}),
        ...(body.bloodGroup ? { bloodGroup: String(body.bloodGroup).trim() } : {}),
        ...(body.city ? { city: String(body.city).trim() } : {}),
      };
      const reg = await serviceJson(`${process.env.PATIENT_SERVICE_URL}/patients`, {
        method: 'POST',
        headers: hdrs,
        body: JSON.stringify(regPayload),
      });
      if (reg.ok) {
        patient = reg.data;
        isNewPatient = true;
      } else if (reg.status === 409) {
        const search = await serviceJson(
          `${process.env.PATIENT_SERVICE_URL}/patients/search?q=${encodeURIComponent(regPayload.phone)}&size=5`,
          { headers: { 'X-Tenant-Id': tenantId } },
        );
        const matches = Array.isArray(search.data?.content) ? search.data.content : [];
        const exact = matches.find(
          (m) => String(m.phone || '').trim() === regPayload.phone
            && String(m.dateOfBirth || '').slice(0, 10) === regPayload.dateOfBirth
            && String(m.lastName || '').trim().toLowerCase() === regPayload.lastName.toLowerCase(),
        );
        if (!exact) {
          return res.status(409).json({
            error: 'A patient profile with this phone/DOB already exists. Please use "Returning Patient (UHID)" to book.',
          });
        }
        patient = exact;
      } else {
        const fieldMsgs = reg.data?.errors && typeof reg.data.errors === 'object'
          ? Object.entries(reg.data.errors).map(([k, v]) => `${k}: ${v}`).join('; ')
          : '';
        return res.status(reg.status).json({
          error: fieldMsgs || reg.data?.detail || reg.data?.message || reg.data?.error || 'Patient registration failed',
        });
      }
    }

    const numericPatientId = toNumericPatientId(patient.id, patient.uhid);
    const apptPayload = {
      patientId: numericPatientId,
      patientUhid: patient.uhid,
      doctorId: Number(body.doctorId),
      doctorName: body.doctorName || undefined,
      departmentId: Number(body.departmentId),
      departmentName: body.departmentName || undefined,
      slotId: Number(body.slotId),
      appointmentType: 'SCHEDULED',
      source: 'ONLINE_PORTAL',
      branchId,
      chiefComplaint: body.chiefComplaint ? String(body.chiefComplaint).trim() : undefined,
      notes: 'Self-booked via Public Patient Portal',
      createdBy: 'PATIENT_SELF',
    };

    const appt = await serviceJson(`${process.env.APPOINTMENT_SERVICE_URL}/appointments`, {
      method: 'POST',
      headers: hdrs,
      body: JSON.stringify(apptPayload),
    });

    if (!appt.ok) {
      const apptFields = appt.data?.errors && typeof appt.data.errors === 'object'
        ? Object.entries(appt.data.errors).map(([k, v]) => `${k}: ${v}`).join('; ')
        : '';
      return res.status(appt.status).json({
        error: apptFields || appt.data?.detail || appt.data?.message || appt.data?.error || 'Appointment booking failed',
        patient: { id: patient.id, uhid: patient.uhid, firstName: patient.firstName, lastName: patient.lastName },
      });
    }

    return res.status(201).json({
      isNewPatient,
      patient: {
        id: patient.id,
        uhid: patient.uhid,
        firstName: patient.firstName,
        lastName: patient.lastName,
        phone: patient.phone,
      },
      appointment: appt.data,
    });
  } catch (err) {
    console.error('Public booking error:', err.message);
    return res.status(502).json({ error: 'Self-registration booking service temporarily unavailable' });
  }
});

// ── Route definitions ─────────────────────────────────────────────────────────
// Express app.use('/prefix', ...) strips '/prefix' from req.url before proxy runs.
const keepPrefix = (prefix) => (path) => {
  if (path === '/') return prefix;
  if (path.startsWith('/?')) return prefix + path.slice(1);
  return prefix + path;
};

// Auth (AuthController mounted at root: /login, /logout, /refresh, /register, /mfa/*)
// Apply authLimiter only to login and password-reset flows, not /auth/superadmin/*, /auth/entitlements, /auth/me, or org reads
app.use('/auth', (req, res, next) => (['/login', '/forgot-password', '/reset-password'].some((p) => req.path.startsWith(p)) ? authLimiter(req, res, next) : next()), proxy(process.env.AUTH_SERVICE_URL));
// Patient registry & consent (PatientController at /patients)
app.use('/patients',      proxy(process.env.PATIENT_SERVICE_URL,                  keepPrefix('/patients')));
// Appointments & slots (AppointmentController at /appointments, SlotController at /slots)
app.use('/appointments',  proxy(process.env.APPOINTMENT_SERVICE_URL,              keepPrefix('/appointments')));
app.use('/slots',         proxy(process.env.APPOINTMENT_SERVICE_URL,              keepPrefix('/slots')));
// EMR — /encounters, /notes, /vitals, /diagnoses, /medication-orders, /medication-administrations
app.use('/emr',           proxy(process.env.EMR_SERVICE_URL));
// IPD — /ipd/admissions, /ipd/beds, /ipd/surgeries
app.use('/ipd',           proxy(process.env.IPD_SERVICE_URL,                      keepPrefix('/ipd')));
// Billing — /billing/charges, /billing/invoices, /billing/payments, /billing/claims, /billing/ledger
app.use('/billing',       proxy(process.env.BILLING_SERVICE_URL,                  keepPrefix('/billing')));
// Pharmacy — /pharmacy/*
app.use('/pharmacy',      proxy(process.env.PHARMACY_SERVICE_URL,                 keepPrefix('/pharmacy')));
// Lab LIMS — /lab/*
app.use('/lab',           proxy(process.env.LAB_SERVICE_URL,                      keepPrefix('/lab')));
// Radiology RIS — /api/v1/radiology/*
app.use('/radiology',     proxy(process.env.RADIOLOGY_SERVICE_URL,                keepPrefix('/api/v1/radiology')));
// Inventory & support — /api/v1/{procurement,housekeeping,cssd,dietary,blood-bank,biomedical-assets}
app.use('/inventory',     proxy(process.env.INVENTORY_SERVICE_URL,                keepPrefix('/api/v1')));
// HR & payroll — /api/v1/hr/*
app.use('/hr',            proxy(process.env.HR_SERVICE_URL,                       keepPrefix('/api/v1/hr')));
// Notifications — /send, /health
app.use('/notifications', proxy(process.env.NOTIFICATION_SERVICE_URL));
// AI & automation — /ai/*
app.use('/ai',            proxy(process.env.AI_SERVICE_URL,                       keepPrefix('/ai')));
// Reports & analytics — /reports/*
app.use('/reports',       proxy(process.env.REPORT_SERVICE_URL,                   keepPrefix('/reports')));

// ── 404 fallback ──────────────────────────────────────────────────────────────
app.use((_, res) => res.status(404).json({ error: 'Route not found' }));

app.listen(PORT, () => console.log(`API Gateway running on port ${PORT}`));
