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
const IS_PROD = process.env.NODE_ENV === 'production';

if (IS_PROD && (!process.env.JWT_SECRET || process.env.JWT_SECRET === 'super-secret-change-me' || process.env.JWT_SECRET.length < 32)) {
  throw new Error('Fatal: JWT_SECRET environment variable must be set to a strong >=32-char secret in production.');
}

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

// Strict CORS: allow only FRONTEND_URL (plus explicit CORS_ORIGINS) in production; localhost only in local dev
const DEV_ORIGINS = [
  'http://localhost:3000',
  'http://localhost:3001',
  'http://localhost:5173',
  'http://localhost:4173',
  'http://127.0.0.1:3000',
  'http://127.0.0.1:3001',
  'http://127.0.0.1:5173',
  'http://127.0.0.1:4173',
  'capacitor://localhost',
];
const configuredOrigins = [
  process.env.FRONTEND_URL || '',
  ...(process.env.CORS_ORIGINS || '').split(','),
]
  .map(o => o.trim())
  .filter(o => Boolean(o) && !(IS_PROD && o === '*'));

const allowedOrigins = Array.from(
  new Set(IS_PROD ? configuredOrigins : [...configuredOrigins, ...DEV_ORIGINS]),
);

app.use((req, res, next) => {
  const origin = req.headers.origin;
  if (origin && (allowedOrigins.includes(origin) || (!IS_PROD && allowedOrigins.includes('*')))) {
    res.setHeader('Access-Control-Allow-Origin', origin);
    res.setHeader('Vary', 'Origin');
    res.setHeader('Access-Control-Allow-Credentials', 'true');
    res.setHeader('Access-Control-Allow-Methods', 'GET,POST,PUT,PATCH,DELETE,OPTIONS');
    res.setHeader('Access-Control-Allow-Headers', 'Authorization,Content-Type,X-Idempotency-Key,X-Requested-With');
    res.setHeader('Access-Control-Max-Age', '86400');
  }
  if (req.method === 'OPTIONS') {
    if (origin && !allowedOrigins.includes(origin) && !(!IS_PROD && allowedOrigins.includes('*'))) {
      return res.sendStatus(403);
    }
    return res.sendStatus(204);
  }
  next();
});
// Note: do NOT call express.json() globally before http-proxy-middleware,
// otherwise the request stream is consumed and proxied POST/PUT requests hang.

// Block public Swagger / OpenAPI / Spring Actuator debug endpoints in production
app.use((req, res, next) => {
  if (IS_PROD && process.env.ENABLE_SWAGGER !== 'true') {
    const p = req.path.toLowerCase();
    if (
      p.includes('/swagger-ui') ||
      p.includes('/v3/api-docs') ||
      p.endsWith('/api-docs') ||
      p.includes('/api-docs/') ||
      p.endsWith('/openapi.json') ||
      p.endsWith('/redoc') ||
      (p.includes('/actuator') && !p.endsWith('/actuator/health'))
    ) {
      return res.status(403).json({ error: 'Debug/documentation endpoints are disabled in production' });
    }
  }
  next();
});

// Metrics endpoint (disabled publicly in production unless METRICS_PUBLIC=true)
app.get('/metrics', async (req, res) => {
  if (IS_PROD && process.env.METRICS_PUBLIC !== 'true') {
    return res.status(403).json({ error: 'Metrics endpoint disabled in production' });
  }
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
  delete req.headers['x-tenant-timezone'];
  delete req.headers['x-queue-opening-minutes'];
  delete req.headers['x-demo-ignore-hours'];
  delete req.headers['x-demo-tenant'];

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
  { prefix: '/queue',         feature: 'APPOINTMENTS' },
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
  if ((req.path.startsWith('/auth/superadmin') || req.path.startsWith('/auth/admin/queue-settings')) && req.method !== 'GET') {
    entitlementCache.clear();
  }
  if (!req.user) return next();

  const roles = Array.isArray(req.user.roles) ? req.user.roles.map(r => String(r).toUpperCase()) : [];

  try {
    const ent = await getTenantEntitlements(req.user.tenantId);
    if (ent) {
      req.headers['x-tenant-timezone'] = String(ent.timezone || 'Asia/Kolkata');
      req.headers['x-queue-opening-minutes'] = String(ent.queueOpeningMinutesBefore ?? 60);
      req.headers['x-demo-ignore-hours'] = (ent.isDemo && ent.demoIgnoreSessionHours) ? 'true' : 'false';
      req.headers['x-demo-tenant'] = ent.isDemo ? 'true' : 'false';

      if (roles.includes('SUPER_ADMIN') || req.path.startsWith('/auth') || req.path.startsWith('/health') || req.path.startsWith('/metrics')) {
        return next();
      }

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

// ── Public Self-Registration, OPD Queue & Appointment Booking (unauthenticated) ──
const publicBookingLimiter = rateLimit({
  windowMs: 60 * 1000,
  max: 30,
  message: { error: 'Too many public booking requests, please try again shortly.' },
});

const publicQueueReadLimiter = rateLimit({
  windowMs: 60 * 1000,
  max: 120,
  message: { error: 'Too many queue status requests, please wait a moment.' },
});

const publicQueueTrackLimiter = rateLimit({
  windowMs: 60 * 1000,
  max: 30,
  message: { error: 'Too many tracking requests, please wait a moment.' },
});

const publicQueueIssueLimiter = rateLimit({
  windowMs: 60 * 1000,
  max: 12,
  message: { error: 'Too many token requests from your network, please wait a minute.' },
});

const PUBLIC_GENERIC_LOOKUP_ERROR = 'We could not find a matching patient';

function getClientIp(req) {
  const fwd = String(req.headers['x-forwarded-for'] || '').split(',')[0].trim();
  return fwd || req.ip || req.socket?.remoteAddress || 'unknown';
}

function hasHoneypotTripped(body) {
  if (!body || typeof body !== 'object') return false;
  return Boolean(
    String(body.website || '').trim()
    || String(body.company || '').trim()
    || String(body.hp || '').trim(),
  );
}

async function checkPublicFailedAttemptThrottle(tenantId, uhid, ip) {
  try {
    const keys = [
      uhid ? `pub_q_fail_uhid:${tenantId}:${uhid}` : null,
      ip ? `pub_q_fail_ip:${tenantId}:${ip}` : null,
    ].filter(Boolean);
    for (const key of keys) {
      const count = Number(await redis.get(key) || '0');
      if (count >= 6) return true;
    }
  } catch { /* fail open if Redis is briefly unavailable */ }
  return false;
}

async function recordPublicFailedAttempt(tenantId, uhid, ip) {
  try {
    const keys = [
      uhid ? `pub_q_fail_uhid:${tenantId}:${uhid}` : null,
      ip ? `pub_q_fail_ip:${tenantId}:${ip}` : null,
    ].filter(Boolean);
    for (const key of keys) {
      const n = await redis.incr(key);
      if (n === 1) await redis.expire(key, 300);
    }
  } catch { /* ignore transient redis error */ }
}

async function clearPublicFailedAttempt(tenantId, uhid) {
  if (!uhid) return;
  try {
    await redis.del(`pub_q_fail_uhid:${tenantId}:${uhid}`);
  } catch { /* ignore */ }
}

async function checkPublicUhidRate(tenantId, uhid, maxPerMin = 25) {
  if (!uhid) return false;
  try {
    const bucket = Math.floor(Date.now() / 60000);
    const key = `pub_q_uhid:${tenantId}:${uhid}:${bucket}`;
    const n = await redis.incr(key);
    if (n === 1) await redis.expire(key, 70);
    return n > maxPerMin;
  } catch {
    return false;
  }
}

async function verifyPatientByUhidAndLast4(tenantId, rawUhid, rawLast4, req) {
  const uhid = String(rawUhid || '').trim().toUpperCase();
  const last4 = String(rawLast4 || '').trim();
  const ip = getClientIp(req);

  if (await checkPublicFailedAttemptThrottle(tenantId, uhid, ip)) {
    return { status: 429, error: 'Too many failed verification attempts. Please try again in a few minutes.' };
  }
  if (!uhid || !/^\d{4}$/.test(last4)) {
    await recordPublicFailedAttempt(tenantId, uhid || 'missing', ip);
    return { status: 404, error: PUBLIC_GENERIC_LOOKUP_ERROR };
  }
  if (await checkPublicUhidRate(tenantId, uhid, 25)) {
    return { status: 429, error: 'Too many requests for this UHID. Please wait a moment.' };
  }

  const lookup = await serviceJson(
    `${process.env.PATIENT_SERVICE_URL}/patients/uhid/${encodeURIComponent(uhid)}`,
    { headers: { 'X-Tenant-Id': tenantId } },
  );
  if (!lookup.ok || !lookup.data) {
    await recordPublicFailedAttempt(tenantId, uhid, ip);
    return { status: 404, error: PUBLIC_GENERIC_LOOKUP_ERROR };
  }

  const phoneDigits = String(lookup.data.phone || '').replace(/\D/g, '');
  if (phoneDigits.length < 4 || phoneDigits.slice(-4) !== last4) {
    await recordPublicFailedAttempt(tenantId, uhid, ip);
    return { status: 404, error: PUBLIC_GENERIC_LOOKUP_ERROR };
  }

  await clearPublicFailedAttempt(tenantId, uhid);
  return { status: 200, patient: lookup.data };
}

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

async function resolvePublicTenantId(req) {
  const defaultId = String(process.env.PUBLIC_DEFAULT_TENANT_ID || '1');
  if (!IS_PROD && req.query.tenantId) {
    return String(req.query.tenantId);
  }
  const rawHost = String(req.headers['x-forwarded-host'] || req.headers.host || '').split(':')[0].toLowerCase();
  const sub = rawHost && !rawHost.startsWith('localhost') && !/^\d+\.\d+\.\d+\.\d+$/.test(rawHost)
    ? rawHost.split('.')[0]
    : '';
  const slugHint = (req.query.hospital ? String(req.query.hospital).toLowerCase() : '')
    || (sub && !['www', 'app', 'api'].includes(sub) ? sub : '')
    || String(process.env.PUBLIC_DEFAULT_TENANT_SLUG || '').toLowerCase();

  if (!slugHint) return defaultId;

  try {
    const svcToken = jwt.sign(
      { tenantId: Number(defaultId), roles: ['SUPER_ADMIN'] },
      process.env.JWT_SECRET,
      { subject: '0', expiresIn: '30s' },
    );
    const resp = await serviceJson(`${process.env.AUTH_SERVICE_URL}/superadmin/tenants`, {
      headers: { Authorization: `Bearer ${svcToken}` },
    });
    if (resp.ok && Array.isArray(resp.data)) {
      const matched = resp.data.find((t) => String(t.slug || '').toLowerCase() === slugHint);
      if (matched?.id) return String(matched.id);
    }
  } catch { /* fallback to defaultId */ }
  return defaultId;
}

const PUBLIC_CLINICAL_DEPT_TYPES = new Set(['OPD', 'EMERGENCY', 'IPD', 'ICU']);
const PUBLIC_PRIMARY_DOCTOR_ROLES = new Set(['DOCTOR', 'ATTENDING_PHYSICIAN', 'SENIOR_CLINICIAN', 'SURGEON']);

function isPublicDoctorUser(u) {
  if (!u || u.status !== 'ACTIVE' || !Array.isArray(u.roles)) return false;
  const upper = u.roles.map((r) => String(r).toUpperCase());
  if (upper.some((r) => PUBLIC_PRIMARY_DOCTOR_ROLES.has(r))) return true;
  // Medical Directors appear in public directory only when assigned to a clinical department
  return Boolean(u.departmentId) && upper.includes('MEDICAL_DIRECTOR');
}

function normalizePhoneInput(raw) {
  return String(raw || '').trim().replace(/[\s()-]/g, '');
}

async function fetchPublicHospitalBundle(tenantId, reqBranchId) {
  const ent = await getTenantEntitlements(tenantId);
  if (ent && (ent.tenantStatus === 'SUSPENDED' || ent.featureMap?.PUBLIC_PORTAL === false)) {
    const err = new Error('Public online portal is disabled for this hospital subscription.');
    err.statusCode = 403;
    throw err;
  }

  const branchHint = reqBranchId ? String(reqBranchId) : '1';
  const svcToken = jwt.sign(
    { tenantId: Number(tenantId), branchId: Number(branchHint), roles: ['SUPER_ADMIN', 'HOSPITAL_ADMIN'] },
    process.env.JWT_SECRET,
    { subject: '0', expiresIn: '30s' },
  );
  const hdrs = {
    Authorization: `Bearer ${svcToken}`,
    'X-Tenant-Id': tenantId,
    'X-Branch-Id': branchHint,
  };

  const [tenantResp, branchesResp, userResp, profileResp] = await Promise.all([
    serviceJson(`${process.env.AUTH_SERVICE_URL}/superadmin/tenants/${encodeURIComponent(tenantId)}`, { headers: hdrs }),
    serviceJson(`${process.env.AUTH_SERVICE_URL}/admin/branches?tenantId=${encodeURIComponent(tenantId)}`, { headers: hdrs }),
    serviceJson(`${process.env.AUTH_SERVICE_URL}/admin/users?tenantId=${encodeURIComponent(tenantId)}&size=200`, { headers: hdrs }),
    serviceJson(`${process.env.AUTH_SERVICE_URL}/admin/staff-profiles?tenantId=${encodeURIComponent(tenantId)}`, { headers: hdrs }),
  ]);

  const tenant = tenantResp.ok && tenantResp.data ? tenantResp.data : null;
  if (tenant && String(tenant.status || '').toUpperCase() === 'SUSPENDED') {
    const err = new Error('Public online portal is unavailable for this hospital.');
    err.statusCode = 403;
    throw err;
  }

  const rawBranches = Array.isArray(branchesResp.data) ? branchesResp.data : [];
  const activeBranches = rawBranches
    .filter((b) => b.isActive !== false)
    .map((b) => ({
      id: b.id,
      name: b.name,
      code: b.code,
      address: b.address || null,
      city: b.city || null,
      state: b.state || null,
      pincode: b.pincode || null,
      phone: b.phone || null,
      email: b.email || null,
      area: b.area || null,
      imageUrl: b.imageUrl || null,
      bedCapacity: typeof b.bedCapacity === 'number' && b.bedCapacity > 0 ? b.bedCapacity : null,
    }));

  const branchIdsToFetch = activeBranches.length > 0 ? activeBranches.map((b) => b.id) : [Number(branchHint)];
  const deptResponses = await Promise.all(
    branchIdsToFetch.map((bid) =>
      serviceJson(`${process.env.AUTH_SERVICE_URL}/admin/departments?branchId=${encodeURIComponent(bid)}`, { headers: hdrs }),
    ),
  );

  const branchById = new Map(activeBranches.map((b) => [b.id, b]));
  const rawDepts = [];
  deptResponses.forEach((resp, idx) => {
    const bid = branchIdsToFetch[idx];
    const list = Array.isArray(resp.data) ? resp.data : [];
    list.forEach((d) => {
      if (d.isActive !== false && PUBLIC_CLINICAL_DEPT_TYPES.has(String(d.type || '').toUpperCase())) {
        rawDepts.push({
          id: d.id,
          branchId: d.branchId ?? bid,
          branchName: branchById.get(d.branchId ?? bid)?.name || null,
          name: d.name,
          code: d.code,
          type: d.type,
          summary: d.summary || null,
          description: d.description || null,
          iconKey: d.iconKey || null,
        });
      }
    });
  });

  // Merge DB staff_profiles from auth-service first, then enrich from optional hr-service if online
  const hrByUserId = new Map();
  if (profileResp.ok && Array.isArray(profileResp.data)) {
    profileResp.data.forEach((sp) => {
      if (sp?.userId) hrByUserId.set(Number(sp.userId), sp);
    });
  }
  if (process.env.HR_SERVICE_URL) {
    try {
      const hrResp = await fetch(`${process.env.HR_SERVICE_URL}/api/v1/hr/staff?activeOnly=true`, {
        signal: AbortSignal.timeout(2000),
        headers: hdrs,
      });
      if (hrResp.ok) {
        const staffList = await hrResp.json();
        if (Array.isArray(staffList)) {
          staffList.forEach((sp) => {
            if (sp?.userId) {
              const prev = hrByUserId.get(Number(sp.userId)) || {};
              hrByUserId.set(Number(sp.userId), { ...prev, ...sp });
            }
          });
        }
      }
    } catch { /* hr-service optional in lean stack */ }
  }

  const deptById = new Map(rawDepts.map((d) => [d.id, d]));
  const rawUsers = Array.isArray(userResp.data?.content) ? userResp.data.content : [];
  const doctors = rawUsers
    .filter(isPublicDoctorUser)
    .map((u) => {
      const dept = deptById.get(u.departmentId);
      const hr = hrByUserId.get(Number(u.id));
      const bId = u.branchId ?? dept?.branchId ?? activeBranches[0]?.id ?? null;
      return {
        id: u.id,
        fullName: u.fullName,
        branchId: bId,
        branchName: bId ? branchById.get(bId)?.name || null : null,
        departmentId: u.departmentId || rawDepts[0]?.id || 1,
        departmentName: dept?.name || null,
        departmentCode: dept?.code || null,
        departmentType: dept?.type || null,
        designation: hr?.designation || null,
        specialization: hr?.specialization || null,
        qualification: hr?.qualification || null,
        experienceYears: hr?.experienceYears ?? null,
        clinicalFocus: hr?.clinicalFocus || null,
        languagesSpoken: hr?.languagesSpoken || null,
        photoUrl: hr?.photoUrl || null,
      };
    });

  const departments = rawDepts.map((d) => ({
    ...d,
    doctorCount: doctors.filter((doc) => doc.departmentId === d.id).length,
  }));

  const bedSum = activeBranches.reduce((acc, b) => acc + (b.bedCapacity || 0), 0);

  return {
    hospital: {
      name: tenant?.name || ent?.tenantName || 'Hospital Portal',
      slug: tenant?.slug || null,
      contactEmail: tenant?.contactEmail || null,
      contactPhone: tenant?.contactPhone || null,
      address: tenant?.address || null,
      queueMode: Boolean(tenant?.queueMode ?? ent?.queueMode ?? false),
      queueOpeningMinutesBefore: Number(tenant?.queueOpeningMinutesBefore ?? ent?.queueOpeningMinutesBefore ?? 60),
      timezone: tenant?.timezone || ent?.timezone || 'Asia/Kolkata',
      isDemo: Boolean(tenant?.isDemo ?? ent?.isDemo ?? false),
      demoIgnoreSessionHours: Boolean(tenant?.demoIgnoreSessionHours ?? ent?.demoIgnoreSessionHours ?? false),
      tagline: tenant?.tagline || null,
      aboutText: tenant?.aboutText || null,
      heroHeadline: tenant?.heroHeadline || null,
      heroSubline: tenant?.heroSubline || null,
      heroImageUrl: tenant?.heroImageUrl || null,
      campusImageUrl: tenant?.campusImageUrl || null,
      logoUrl: tenant?.logoUrl || null,
      establishedYear: tenant?.establishedYear ?? null,
      facilities: Array.isArray(tenant?.facilities) ? tenant.facilities : [],
      emergencyPhone: tenant?.emergencyPhone || null,
      bookingPhone: tenant?.bookingPhone || null,
      admissionPhone: tenant?.admissionPhone || null,
    },
    branches: activeBranches,
    departments,
    doctors,
    stats: {
      totalBeds: bedSum > 0 ? bedSum : null,
      branchCount: activeBranches.length > 0 ? activeBranches.length : null,
      departmentCount: departments.length > 0 ? departments.length : null,
      doctorCount: doctors.length > 0 ? doctors.length : null,
    },
  };
}

app.get('/public/hospital', publicBookingLimiter, async (req, res) => {
  try {
    const tenantId = await resolvePublicTenantId(req);
    const bundle = await fetchPublicHospitalBundle(tenantId, req.query.branchId);
    return res.json({
      hospital: bundle.hospital,
      branches: bundle.branches,
      stats: bundle.stats,
    });
  } catch (err) {
    if (err.statusCode === 403) return res.status(403).json({ error: err.message });
    console.error('Public hospital error:', err.message);
    return res.status(502).json({ error: 'Unable to load hospital details' });
  }
});

app.get('/public/departments', publicBookingLimiter, async (req, res) => {
  try {
    const tenantId = await resolvePublicTenantId(req);
    const bundle = await fetchPublicHospitalBundle(tenantId, req.query.branchId);
    const branchIdFilter = req.query.branchId ? Number(req.query.branchId) : null;
    const list = branchIdFilter
      ? bundle.departments.filter((d) => Number(d.branchId) === branchIdFilter)
      : bundle.departments;
    return res.json(list);
  } catch (err) {
    if (err.statusCode === 403) return res.status(403).json({ error: err.message });
    console.error('Public departments error:', err.message);
    return res.status(502).json({ error: 'Unable to load hospital departments' });
  }
});

app.get('/public/doctors', publicBookingLimiter, async (req, res) => {
  try {
    const tenantId = await resolvePublicTenantId(req);
    const bundle = await fetchPublicHospitalBundle(tenantId, req.query.branchId);
    const branchFilter = req.query.branchId ? Number(req.query.branchId) : null;
    const deptFilter = req.query.departmentId ? Number(req.query.departmentId) : null;
    const q = req.query.q ? String(req.query.q).trim().toLowerCase() : '';
    const list = bundle.doctors.filter((doc) => {
      if (branchFilter && Number(doc.branchId) !== branchFilter) return false;
      if (deptFilter && Number(doc.departmentId) !== deptFilter) return false;
      if (q) {
        const hay = `${doc.fullName} ${doc.departmentName || ''} ${doc.specialization || ''} ${doc.designation || ''}`.toLowerCase();
        if (!hay.includes(q)) return false;
      }
      return true;
    });
    return res.json(list);
  } catch (err) {
    if (err.statusCode === 403) return res.status(403).json({ error: err.message });
    console.error('Public doctors error:', err.message);
    return res.status(502).json({ error: 'Unable to load hospital doctors' });
  }
});

app.get('/public/doctors/:id', publicBookingLimiter, async (req, res) => {
  try {
    const tenantId = await resolvePublicTenantId(req);
    const bundle = await fetchPublicHospitalBundle(tenantId, req.query.branchId);
    const doc = bundle.doctors.find((d) => String(d.id) === String(req.params.id));
    if (!doc) return res.status(404).json({ error: 'Doctor not found in active public directory' });
    const branch = bundle.branches.find((b) => Number(b.id) === Number(doc.branchId)) || null;
    return res.json({ ...doc, branch });
  } catch (err) {
    if (err.statusCode === 403) return res.status(403).json({ error: err.message });
    console.error('Public doctor detail error:', err.message);
    return res.status(502).json({ error: 'Unable to load doctor profile' });
  }
});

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
    const safeDoctors = rawUsers
      .filter(isPublicDoctorUser)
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
        phone: normalizePhoneInput(body.phone),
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

// ── Privacy-Hardened Public OPD Token Queue Endpoints ────────────────────────

async function loadPublicDoctorQueueStatus(req, doctorIdParam) {
  const tenantId = await resolvePublicTenantId(req);
  const bundle = await fetchPublicHospitalBundle(tenantId, req.query.branchId);
  if (!bundle.hospital.queueMode) {
    return { status: 404, data: { error: 'OPD token queue is not enabled for this hospital' } };
  }
  const doctor = bundle.doctors.find((d) => String(d.id) === String(doctorIdParam));
  if (!doctor) {
    return { status: 404, data: { error: 'Doctor not found in active public directory' } };
  }
  const resp = await serviceJson(
    `${process.env.APPOINTMENT_SERVICE_URL}/queue/public/doctors/${encodeURIComponent(doctor.id)}/status`,
    {
      headers: {
        'X-Tenant-Id': tenantId,
        'X-Tenant-Timezone': bundle.hospital.timezone || 'Asia/Kolkata',
        'X-Queue-Opening-Minutes': String(bundle.hospital.queueOpeningMinutesBefore ?? 60),
        'X-Demo-Ignore-Hours': (bundle.hospital.isDemo && bundle.hospital.demoIgnoreSessionHours) ? 'true' : 'false',
      },
    },
  );
  if (!resp.ok) {
    return { status: resp.status, data: resp.data || { error: 'Unable to load doctor queue status' } };
  }
  return { status: 200, bundle, doctor, queueData: resp.data };
}

app.get('/public/queue/doctors/:doctorId/status', publicQueueReadLimiter, async (req, res) => {
  try {
    const out = await loadPublicDoctorQueueStatus(req, req.params.doctorId);
    if (out.status !== 200) return res.status(out.status).json(out.data);
    return res.json({
      doctor: out.doctor,
      openingMinutesBefore: out.bundle.hospital.queueOpeningMinutesBefore ?? 60,
      ...out.queueData,
    });
  } catch (err) {
    if (err.statusCode === 403) return res.status(403).json({ error: err.message });
    console.error('Public queue status error:', err.message);
    return res.status(502).json({ error: 'Queue status service unavailable' });
  }
});

app.get('/public/queue/display/:doctorId', publicQueueReadLimiter, async (req, res) => {
  try {
    const out = await loadPublicDoctorQueueStatus(req, req.params.doctorId);
    if (out.status !== 200) return res.status(out.status).json(out.data);
    return res.json({
      hospital: {
        name: out.bundle.hospital.name,
        slug: out.bundle.hospital.slug,
      },
      doctor: {
        id: out.doctor.id,
        fullName: out.doctor.fullName,
        departmentName: out.doctor.departmentName,
        branchName: out.doctor.branchName,
        designation: out.doctor.designation,
      },
      date: out.queueData.date,
      timezone: out.queueData.timezone,
      sessions: out.queueData.sessions,
    });
  } catch (err) {
    if (err.statusCode === 403) return res.status(403).json({ error: err.message });
    console.error('Public queue display error:', err.message);
    return res.status(502).json({ error: 'Queue display service unavailable' });
  }
});

app.post('/public/queue/tokens', publicQueueIssueLimiter, express.json(), async (req, res) => {
  const body = req.body || {};
  if (hasHoneypotTripped(body)) {
    return res.status(400).json({ error: 'Invalid submission' });
  }
  if (!body.doctorId) {
    return res.status(400).json({ error: 'Please select a doctor' });
  }

  try {
    const tenantId = await resolvePublicTenantId(req);
    const bundle = await fetchPublicHospitalBundle(tenantId, body.branchId);
    if (!bundle.hospital.queueMode) {
      return res.status(404).json({ error: 'OPD token queue is not enabled for this hospital' });
    }

    const doctor = bundle.doctors.find((d) => String(d.id) === String(body.doctorId));
    if (!doctor) {
      return res.status(404).json({ error: 'Doctor not found in active public directory' });
    }

    const chosenBranch = bundle.branches.find((b) => String(b.id) === String(body.branchId || doctor.branchId))
      || bundle.branches[0];
    const branchId = String(chosenBranch?.id || doctor.branchId || '1');
    const branchCode = String(chosenBranch?.code || 'MUM').toUpperCase();

    let patient = null;
    let isNewPatient = false;

    if (body.patientUhid && String(body.patientUhid).trim()) {
      const check = await verifyPatientByUhidAndLast4(tenantId, body.patientUhid, body.phoneLast4, req);
      if (check.status !== 200) {
        return res.status(check.status).json({ error: check.error });
      }
      patient = check.patient;
    } else {
      if (!body.firstName || !body.lastName || !body.phone || !body.dateOfBirth || !body.gender) {
        return res.status(400).json({ error: 'First name, last name, phone, date of birth, and gender are required.' });
      }
      const regPayload = {
        branchId,
        branchCode,
        firstName: String(body.firstName).trim(),
        lastName: String(body.lastName).trim(),
        dateOfBirth: String(body.dateOfBirth).trim(),
        gender: String(body.gender).trim().toUpperCase(),
        phone: normalizePhoneInput(body.phone),
        ...(body.email ? { email: String(body.email).trim() } : {}),
        ...(body.city ? { city: String(body.city).trim() } : {}),
      };
      const reg = await serviceJson(`${process.env.PATIENT_SERVICE_URL}/patients`, {
        method: 'POST',
        headers: {
          'X-Tenant-Id': tenantId,
          'X-Branch-Id': branchId,
          'Content-Type': 'application/json',
        },
        body: JSON.stringify(regPayload),
      });
      if (reg.ok) {
        patient = reg.data;
        isNewPatient = true;
      } else if (reg.status === 409) {
        return res.status(409).json({
          error: 'An account with these details already exists. Switch to "Returning patient (UHID)" and verify with the last 4 digits of your phone number.',
        });
      } else {
        const fieldMsgs = reg.data?.errors && typeof reg.data.errors === 'object'
          ? Object.entries(reg.data.errors).map(([k, v]) => `${k}: ${v}`).join('; ')
          : '';
        return res.status(reg.status).json({
          error: fieldMsgs || reg.data?.detail || reg.data?.message || reg.data?.error || 'Patient registration failed',
        });
      }
    }

    const patientName = [patient.firstName, patient.lastName].filter(Boolean).join(' ').trim();
    const tokenResp = await serviceJson(`${process.env.APPOINTMENT_SERVICE_URL}/queue/tokens`, {
      method: 'POST',
      headers: {
        'X-Tenant-Id': tenantId,
        'X-User-Id': '0',
        'X-Tenant-Timezone': bundle.hospital.timezone || 'Asia/Kolkata',
        'X-Queue-Opening-Minutes': String(bundle.hospital.queueOpeningMinutesBefore ?? 60),
        'X-Demo-Ignore-Hours': (bundle.hospital.isDemo && bundle.hospital.demoIgnoreSessionHours) ? 'true' : 'false',
        'Content-Type': 'application/json',
      },
      body: JSON.stringify({
        doctorId: Number(doctor.id),
        doctorName: doctor.fullName,
        departmentId: Number(doctor.departmentId),
        branchId,
        ...(body.sessionId ? { sessionId: Number(body.sessionId) } : {}),
        patientId: String(patient.id),
        patientUhid: patient.uhid,
        patientName,
        source: 'SELF',
        ...(body.chiefComplaint ? { chiefComplaint: String(body.chiefComplaint).trim().slice(0, 500) } : {}),
      }),
    });

    if (!tokenResp.ok) {
      return res.status(tokenResp.status).json({
        error: tokenResp.data?.detail || tokenResp.data?.message || tokenResp.data?.error || 'Could not issue token right now',
        ...(isNewPatient ? { registeredUhid: patient.uhid } : {}),
      });
    }

    const t = tokenResp.data;
    return res.status(201).json({
      isNewPatient,
      patient: {
        uhid: patient.uhid,
        firstName: patient.firstName,
      },
      token: {
        id: t.id,
        formattedToken: t.formattedToken,
        tokenNumber: t.tokenNumber,
        doctorId: t.doctorId,
        doctorName: t.doctorName || doctor.fullName,
        departmentName: doctor.departmentName || null,
        branchName: chosenBranch?.name || doctor.branchName || null,
        sessionId: t.sessionId,
        sessionLabel: t.sessionLabel,
        sessionStartTime: t.sessionStartTime,
        sessionEndTime: t.sessionEndTime,
        queueDate: t.queueDate,
        status: t.status,
      },
    });
  } catch (err) {
    if (err.statusCode === 403) return res.status(403).json({ error: err.message });
    console.error('Public issue token error:', err.message);
    return res.status(502).json({ error: 'Token issuance service temporarily unavailable' });
  }
});

app.post('/public/queue/track', publicQueueTrackLimiter, express.json(), async (req, res) => {
  const body = req.body || {};
  if (hasHoneypotTripped(body)) {
    return res.status(400).json({ error: 'Invalid submission' });
  }
  try {
    const tenantId = await resolvePublicTenantId(req);
    const bundle = await fetchPublicHospitalBundle(tenantId);
    if (!bundle.hospital.queueMode) {
      return res.status(404).json({ error: 'OPD token queue is not enabled for this hospital' });
    }

    const check = await verifyPatientByUhidAndLast4(tenantId, body.uhid ?? body.patientUhid, body.phoneLast4, req);
    if (check.status !== 200) {
      return res.status(check.status).json({ error: check.error });
    }

    const trackResp = await serviceJson(`${process.env.APPOINTMENT_SERVICE_URL}/queue/public/track`, {
      method: 'POST',
      headers: {
        'X-Tenant-Id': tenantId,
        'X-Tenant-Timezone': bundle.hospital.timezone || 'Asia/Kolkata',
        'Content-Type': 'application/json',
      },
      body: JSON.stringify({ patientUhid: check.patient.uhid }),
    });

    if (!trackResp.ok) {
      return res.status(trackResp.status).json({ error: trackResp.data?.detail || trackResp.data?.message || 'Unable to track token' });
    }

    const docMap = new Map(bundle.doctors.map((d) => [Number(d.id), d]));
    const tokens = (Array.isArray(trackResp.data) ? trackResp.data : []).map((t) => {
      const doc = docMap.get(Number(t.doctorId));
      return {
        ...t,
        doctorName: t.doctorName || doc?.fullName || `Doctor #${t.doctorId}`,
        departmentName: doc?.departmentName || null,
        branchName: doc?.branchName || null,
      };
    });

    return res.json({
      uhid: check.patient.uhid,
      timezone: bundle.hospital.timezone || 'Asia/Kolkata',
      tokens,
    });
  } catch (err) {
    if (err.statusCode === 403) return res.status(403).json({ error: err.message });
    console.error('Public track error:', err.message);
    return res.status(502).json({ error: 'Queue tracking service unavailable' });
  }
});

app.post('/public/queue/cancel', publicQueueIssueLimiter, express.json(), async (req, res) => {
  const body = req.body || {};
  if (hasHoneypotTripped(body)) {
    return res.status(400).json({ error: 'Invalid submission' });
  }
  if (!body.tokenId) {
    return res.status(400).json({ error: 'Token ID is required' });
  }
  try {
    const tenantId = await resolvePublicTenantId(req);
    const bundle = await fetchPublicHospitalBundle(tenantId);
    if (!bundle.hospital.queueMode) {
      return res.status(404).json({ error: 'OPD token queue is not enabled for this hospital' });
    }

    const check = await verifyPatientByUhidAndLast4(tenantId, body.uhid ?? body.patientUhid, body.phoneLast4, req);
    if (check.status !== 200) {
      return res.status(check.status).json({ error: check.error });
    }

    const cancelResp = await serviceJson(`${process.env.APPOINTMENT_SERVICE_URL}/queue/public/cancel`, {
      method: 'POST',
      headers: {
        'X-Tenant-Id': tenantId,
        'X-Tenant-Timezone': bundle.hospital.timezone || 'Asia/Kolkata',
        'Content-Type': 'application/json',
      },
      body: JSON.stringify({ tokenId: Number(body.tokenId), patientUhid: check.patient.uhid }),
    });

    if (!cancelResp.ok) {
      return res.status(cancelResp.status).json({
        error: cancelResp.data?.detail || cancelResp.data?.message || 'Unable to cancel token',
      });
    }
    return res.json(cancelResp.data);
  } catch (err) {
    if (err.statusCode === 403) return res.status(403).json({ error: err.message });
    console.error('Public cancel error:', err.message);
    return res.status(502).json({ error: 'Token cancellation service unavailable' });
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
function buildDemoQueueSnapshot(doctors, patients) {
  const findDoc = (nameHint, idx) =>
    doctors.find((d) => String(d.fullName || '').toLowerCase().includes(nameHint)) || doctors[idx];
  const p = (idx) => {
    const row = patients[idx % Math.max(patients.length, 1)];
    if (!row) return null;
    return {
      patientId: String(row.id),
      patientUhid: String(row.uhid),
      patientName: [row.firstName, row.lastName].filter(Boolean).join(' ').trim() || String(row.uhid),
    };
  };

  if (!patients.length || doctors.length < 4) return { doctors: [] };

  const doc1 = findDoc('ananya', 0);
  const doc2 = findDoc('imran', 1);
  const doc3 = findDoc('kavita', 2);
  const doc4 = findDoc('debashis', 3);

  const complaintsCard = [
    'BP review and chest tightness on exertion',
    'Follow-up ECG & lipid profile check',
    'Palpitations for 3 days',
    'Routine hypertension medication refill',
    'Breathlessness on stairs',
    'Diabetes & cardiac risk checkup',
    'Mild pedal oedema follow-up',
    'Annual cardiac wellness screening',
    'Raised blood pressure reading at home',
    'Dizziness on standing',
    'Post-medication follow-up',
    'Mild chest discomfort after meals',
    'Missed morning call — stepped out briefly',
  ];

  const doc1Tokens = [
    ...([1, 2, 3, 4].map((num, i) => ({
      tokenNumber: num,
      ...p(i),
      status: 'COMPLETED',
      source: i % 2 === 0 ? 'SELF' : 'RECEPTION',
      chiefComplaint: complaintsCard[i],
      issuedAgoMinutes: 95 - i * 8,
      calledAgoMinutes: 72 - i * 11,
      completedAgoMinutes: 62 - i * 11,
    }))),
    {
      tokenNumber: 5,
      ...p(4),
      status: 'IN_CONSULTATION',
      source: 'SELF',
      chiefComplaint: complaintsCard[4],
      issuedAgoMinutes: 48,
      calledAgoMinutes: 6,
    },
    ...([6, 7, 8, 9, 10, 11, 12].map((num, idx) => ({
      tokenNumber: num,
      ...p(5 + idx),
      status: 'WAITING',
      source: idx % 2 === 0 ? 'RECEPTION' : 'SELF',
      chiefComplaint: complaintsCard[5 + idx],
      issuedAgoMinutes: 42 - idx * 5,
    }))),
    {
      tokenNumber: 13,
      ...p(12),
      status: 'SKIPPED',
      source: 'SELF',
      chiefComplaint: complaintsCard[12],
      issuedAgoMinutes: 52,
      calledAgoMinutes: 26,
    },
  ];

  const doc2Tokens = [1, 2, 3, 4].map((num, i) => ({
    tokenNumber: num,
    ...p(13 + i),
    status: 'WAITING',
    source: i % 2 === 0 ? 'SELF' : 'RECEPTION',
    chiefComplaint: ['Right knee pain for 2 weeks', 'Lower back stiffness', 'Shoulder sprain follow-up', 'Post-cast wrist check'][i],
    issuedAgoMinutes: 28 - i * 5,
  }));

  const doc3Tokens = [
    { tokenNumber: 1, ...p(17), status: 'COMPLETED', source: 'RECEPTION', chiefComplaint: 'Migraine frequency review', issuedAgoMinutes: 65, calledAgoMinutes: 45, completedAgoMinutes: 35 },
    { tokenNumber: 2, ...p(18), status: 'COMPLETED', source: 'SELF', chiefComplaint: 'Numbness in fingers follow-up', issuedAgoMinutes: 55, calledAgoMinutes: 33, completedAgoMinutes: 21 },
    { tokenNumber: 3, ...p(19), status: 'WAITING', source: 'SELF', chiefComplaint: 'Recurrent tension headaches', issuedAgoMinutes: 24 },
    { tokenNumber: 4, ...p(20), status: 'WAITING', source: 'RECEPTION', chiefComplaint: 'Vertigo episode assessment', issuedAgoMinutes: 18 },
    { tokenNumber: 5, ...p(21), status: 'WAITING', source: 'SELF', chiefComplaint: 'Annual neuropathy review', issuedAgoMinutes: 10 },
  ];

  const doc4Tokens = [1, 2, 3, 4, 5, 6].map((num, i) => ({
    tokenNumber: num,
    ...p(18 + i),
    status: 'COMPLETED',
    source: i % 2 === 0 ? 'RECEPTION' : 'SELF',
    chiefComplaint: ['Acidity & reflux follow-up', 'Fatty liver LFT review', 'Post-meal bloating', 'IBS dietary plan', 'Epigastric discomfort', 'Routine GI review'][i],
    issuedAgoMinutes: 140 - i * 12,
    calledAgoMinutes: 120 - i * 13,
    completedAgoMinutes: 110 - i * 13,
  }));

  return {
    doctors: [
      { doctorId: Number(doc1.id), doctorName: doc1.fullName, departmentId: Number(doc1.departmentId), branchId: String(doc1.branchId || 1), sessionStatus: 'RUNNING', sessionLabel: 'Morning OPD', tokens: doc1Tokens },
      { doctorId: Number(doc2.id), doctorName: doc2.fullName, departmentId: Number(doc2.departmentId), branchId: String(doc2.branchId || 1), sessionStatus: 'NOT_STARTED', sessionLabel: 'Morning OPD', tokens: doc2Tokens },
      { doctorId: Number(doc3.id), doctorName: doc3.fullName, departmentId: Number(doc3.departmentId), branchId: String(doc3.branchId || 1), sessionStatus: 'PAUSED', sessionLabel: 'Morning OPD', tokens: doc3Tokens },
      { doctorId: Number(doc4.id), doctorName: doc4.fullName, departmentId: Number(doc4.departmentId), branchId: String(doc4.branchId || 1), sessionStatus: 'CLOSED', sessionLabel: 'Morning OPD', tokens: doc4Tokens },
    ],
  };
}

app.post('/queue/demo/reset', express.json({ limit: '1mb' }), async (req, res) => {
  try {
    const tenantId = String(req.user?.tenantId || '');
    const ent = await getTenantEntitlements(tenantId);
    if (!ent?.isDemo) {
      return res.status(403).json({ error: 'Demo queue reset is available only on demo hospital tenants.' });
    }
    let payload = req.body && Array.isArray(req.body.doctors) ? req.body : null;
    if (!payload) {
      const [bundle, ptResp] = await Promise.all([
        fetchPublicHospitalBundle(tenantId),
        serviceJson(`${process.env.PATIENT_SERVICE_URL}/patients/search?q=&size=25`, {
          headers: {
            'X-Tenant-Id': tenantId,
            'X-User-Id': String(req.user?.id || '0'),
            'X-User-Roles': Array.isArray(req.user?.roles) ? req.user.roles.join(',') : '',
          },
        }),
      ]);
      const patients = Array.isArray(ptResp.data?.content) ? ptResp.data.content : [];
      payload = buildDemoQueueSnapshot(bundle.doctors || [], patients);
    }
    const resetResp = await serviceJson(`${process.env.APPOINTMENT_SERVICE_URL}/queue/demo/reset`, {
      method: 'POST',
      headers: {
        'X-Tenant-Id': tenantId,
        'X-User-Id': String(req.user?.id || 'STAFF'),
        'X-Tenant-Timezone': ent.timezone || 'Asia/Kolkata',
        'X-Demo-Tenant': 'true',
        'Content-Type': 'application/json',
      },
      body: JSON.stringify(payload),
    });
    if (!resetResp.ok) {
      return res.status(resetResp.status).json(resetResp.data || { error: 'Failed to reset demo queue' });
    }
    return res.json(resetResp.data);
  } catch (err) {
    console.error('Demo queue reset error:', err.message);
    return res.status(502).json({ error: 'Demo queue reset failed' });
  }
});

// Appointments, slots & OPD token queue
app.use('/appointments',  proxy(process.env.APPOINTMENT_SERVICE_URL,              keepPrefix('/appointments')));
app.use('/slots',         proxy(process.env.APPOINTMENT_SERVICE_URL,              keepPrefix('/slots')));
app.use('/queue',         proxy(process.env.APPOINTMENT_SERVICE_URL,              keepPrefix('/queue')));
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
