#!/usr/bin/env node
import fs from 'node:fs';
import path from 'node:path';
import crypto from 'node:crypto';
import mysql from 'mysql2/promise';

function uuidFromTag(tag) {
  const b = Buffer.from(crypto.createHash('sha256').update(String(tag)).digest().subarray(0, 16));
  b[6] = (b[6] & 0x0f) | 0x40;
  b[8] = (b[8] & 0x3f) | 0x80;
  const h = b.toString('hex');
  return `${h.slice(0, 8)}-${h.slice(8, 12)}-${h.slice(12, 16)}-${h.slice(16, 20)}-${h.slice(20, 32)}`;
}

function uuidToBin(uuidStr) {
  return Buffer.from(String(uuidStr).replace(/-/g, ''), 'hex');
}

function longToUuidBuf(num) {
  return Buffer.from(BigInt(num).toString(16).padStart(32, '0'), 'hex');
}

function toNumericId(uuidStr, uhid) {
  if (uhid === 'MUM2026000001') return 1;
  const hex = String(uuidStr || '').replace(/-/g, '').slice(0, 8);
  const n = parseInt(hex || '1', 16);
  return (Number.isFinite(n) ? (n % 900000000) : 1000) + 1000;
}

function istDateOffset(daysOffset) {
  const target = new Date(Date.now() + daysOffset * 86_400_000);
  return new Intl.DateTimeFormat('en-CA', {
    timeZone: 'Asia/Kolkata',
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
  }).format(target);
}

function istDateTimeOffset(daysOffset, hour = 10, minute = 30) {
  const d = istDateOffset(daysOffset);
  return `${d} ${String(hour).padStart(2, '0')}:${String(minute).padStart(2, '0')}:00`;
}

// ── Top-Level Configuration Constants (Steps 1 & 2 Demo Tenant) ─────────────
export const DEMO_HOSPITAL_NAME = 'Aarogya Demo Multispeciality Hospital';
export const DEMO_HOSPITAL_SLUG = 'aarogya-demo';

const DB = process.env.MYSQL_DATABASE || 'zaqsa_hospital';
const API_BASE = (process.env.API_BASE_URL || 'http://localhost:8080').replace(/\/$/, '');
const DEMO_ADMIN_USERNAME = 'admin_aarogya';
const DEMO_STAFF_PASSWORD = process.env.DEMO_STAFF_PASSWORD || 'Demo@2026!';
const ARGS = new Set(process.argv.slice(2));
const RESET_MODE = ARGS.has('--reset');

function loadDotEnv() {
  const envPath = path.resolve(process.cwd(), '.env');
  if (!fs.existsSync(envPath)) return;
  const lines = fs.readFileSync(envPath, 'utf8').split(/\r?\n/);
  for (const raw of lines) {
    const line = raw.trim();
    if (!line || line.startsWith('#')) continue;
    const eq = line.indexOf('=');
    if (eq <= 0) continue;
    const key = line.slice(0, eq).trim();
    let val = line.slice(eq + 1).trim();
    if ((val.startsWith('"') && val.endsWith('"')) || (val.startsWith("'") && val.endsWith("'"))) {
      val = val.slice(1, -1);
    }
    if (process.env[key] === undefined) {
      process.env[key] = val;
    }
  }
}

async function apiJson(pathname, { method = 'GET', token, body } = {}) {
  const headers = { 'Content-Type': 'application/json' };
  if (token) headers.Authorization = `Bearer ${token}`;
  const resp = await fetch(`${API_BASE}${pathname}`, {
    method,
    headers,
    body: body !== undefined ? JSON.stringify(body) : undefined,
  });
  const text = await resp.text();
  let parsed = null;
  try {
    parsed = text ? JSON.parse(text) : null;
  } catch {
    parsed = text;
  }
  if (!resp.ok) {
    const detail = typeof parsed === 'object' && parsed ? JSON.stringify(parsed) : String(parsed || resp.statusText);
    throw new Error(`${method} ${pathname} failed (${resp.status}): ${detail}`);
  }
  return parsed;
}

async function getSuperAdminToken() {
  if (process.env.SEED_SUPERADMIN_TOKEN) {
    return process.env.SEED_SUPERADMIN_TOKEN.trim();
  }
  const username = process.env.SUPERADMIN_USERNAME || 'superadmin';
  const password = process.env.SUPERADMIN_PASSWORD || process.env.SUPERADMIN_BOOTSTRAP_PASSWORD;
  if (!password) {
    throw new Error(
      `Cannot onboard '${DEMO_HOSPITAL_SLUG}' via POST /auth/superadmin/tenants: set SUPERADMIN_PASSWORD (or SEED_SUPERADMIN_TOKEN) in your environment or .env and re-run.`,
    );
  }
  const login = await apiJson('/auth/login', {
    method: 'POST',
    body: { username, password, tenantId: 1 },
  });
  if (!login?.accessToken) {
    throw new Error('Super Admin login did not return an accessToken.');
  }
  return login.accessToken;
}

async function deleteIfExists(conn, schema, table, whereClause, params) {
  const [rows] = await conn.query(
    'SELECT COUNT(*) AS cnt FROM INFORMATION_SCHEMA.TABLES WHERE TABLE_SCHEMA = ? AND TABLE_NAME = ?',
    [schema, table],
  );
  if (!Number(rows[0]?.cnt)) return;
  await conn.query(`DELETE FROM \`${schema}\`.\`${table}\` WHERE ${whereClause}`, params);
}

async function deleteByTenant(conn, schema, table, tenantId, tenantUuid) {
  const [cols] = await conn.query(
    `SELECT COLUMN_TYPE FROM INFORMATION_SCHEMA.COLUMNS
     WHERE TABLE_SCHEMA = ? AND TABLE_NAME = ? AND COLUMN_NAME = 'tenant_id' LIMIT 1`,
    [schema, table],
  );
  if (!cols.length) return;
  const colType = String(cols[0].COLUMN_TYPE || '').toLowerCase();
  if (colType.startsWith('binary(16)')) {
    const paddedHex = tenantId.toString(16).padStart(32, '0');
    await conn.query(
      `DELETE FROM \`${schema}\`.\`${table}\` WHERE tenant_id = UNHEX(?) OR tenant_id = UUID_TO_BIN(?)`,
      [paddedHex, tenantUuid],
    );
  } else if (colType.includes('char') || colType.includes('text')) {
    await conn.query(`DELETE FROM \`${schema}\`.\`${table}\` WHERE tenant_id = ?`, [String(tenantId)]);
  } else {
    await conn.query(`DELETE FROM \`${schema}\`.\`${table}\` WHERE tenant_id = ?`, [tenantId]);
  }
}

// ── Seed Datasets (100% Fictional, Safe, Internally Consistent) ─────────────

const HOSPITAL_PROFILE = {
  name: DEMO_HOSPITAL_NAME,
  slug: DEMO_HOSPITAL_SLUG,
  tagline: 'Multidisciplinary outpatient and inpatient care across Kolkata.',
  aboutText:
    'Aarogya Demo Multispeciality Hospital is a fictional demonstration healthcare network showcasing real-world OPD token queues, clinical departments, and coordinated specialist care. Across our Salt Lake flagship campus, Newtown Annexe, and Park Street Polyclinic, multidisciplinary teams manage outpatient clinics, 24x7 emergency stabilisation, modular surgical suites, and diagnostics. Every department operates on live digital queues and unified medical records so patients spend less time waiting in lobbies.',
  heroHeadline: 'Coordinated specialist care with live OPD token tracking',
  heroSubline:
    'Register once for a digital UHID, choose your department across three Kolkata campuses, and track your turn live.',
  heroImageUrl: '/demo/hero-1.jpg',
  campusImageUrl: '/demo/hospital-building.jpg',
  logoUrl: '/demo/logo.svg',
  establishedYear: 2014,
  facilities: [
    'Inpatient Wards (220 Beds)',
    '24x7 Emergency & Critical Care ICU',
    'Modular Operating Theatres',
    '24x7 Hospital Pharmacy',
    'Diagnostic Laboratory',
    'Digital Radiology & Imaging',
  ],
  contactEmail: 'info@example.com',
  contactPhone: '+910000012340',
  emergencyPhone: '+910000012345',
  bookingPhone: '03300001234',
  admissionPhone: '03300001235',
  address: 'Demo Health Campus, Sector V, Salt Lake, Kolkata, West Bengal 700091',
  timezone: 'Asia/Kolkata',
};

const BRANCHES = [
  {
    code: 'SLK',
    name: 'Salt Lake Main Campus',
    area: 'Salt Lake, Sector V',
    address: 'Plot 14, Demo Health Campus, Sector V, Salt Lake',
    city: 'Kolkata',
    state: 'West Bengal',
    pincode: '700091',
    phone: '03300001231',
    email: 'saltlake@example.com',
    bedCapacity: 140,
    imageUrl: '/demo/branch-1.jpg',
  },
  {
    code: 'NEW',
    name: 'Newtown Medical Annexe',
    area: 'Newtown Action Area II',
    address: 'Block B-8, Demo Wellness Boulevard, Action Area II, Newtown',
    city: 'Kolkata',
    state: 'West Bengal',
    pincode: '700156',
    phone: '03300001232',
    email: 'newtown@example.com',
    bedCapacity: 60,
    imageUrl: '/demo/branch-2.jpg',
  },
  {
    code: 'PRK',
    name: 'Park Street Polyclinic',
    area: 'Park Street',
    address: '42 Demo Civic Centre, Park Street',
    city: 'Kolkata',
    state: 'West Bengal',
    pincode: '700016',
    phone: '03300001233',
    email: 'parkstreet@example.com',
    bedCapacity: 20,
    imageUrl: '/demo/branch-3.jpg',
  },
];

const DEPARTMENTS = [
  {
    code: 'CARD',
    name: 'Cardiology',
    type: 'OPD',
    iconKey: 'heart-pulse',
    summary: 'Comprehensive preventive, diagnostic, and non-invasive cardiac clinics.',
    description:
      'Our Cardiology unit evaluates hypertension, coronary artery disease, rhythm disorders, and heart failure through structured outpatient risk profiling. Non-invasive cardiac monitoring, ECG triage, and longitudinal rehabilitation plans are coordinated seamlessly.',
  },
  {
    code: 'ORTH',
    name: 'Orthopaedics',
    type: 'OPD',
    iconKey: 'bone',
    summary: 'Joint reconstruction, arthroscopy, sports injury, and fracture care.',
    description:
      'The Orthopaedics department manages degenerative joint conditions, ligament injuries, spine complaints, and trauma recovery. Specialists partner with physiotherapy teams for post-operative mobility restoration.',
  },
  {
    code: 'GAST',
    name: 'Gastroenterology',
    type: 'OPD',
    iconKey: 'activity',
    summary: 'Digestive, hepatobiliary, and pancreatic outpatient consultations.',
    description:
      'Gastroenterology provides diagnostic workups and nutrition-aligned treatment plans for acid-peptic disorders, liver disease, and inflammatory bowel conditions. Endoscopic evaluation pathways are coordinated on-site with day-care recovery support.',
  },
  {
    code: 'NEUR',
    name: 'Neurology',
    type: 'OPD',
    iconKey: 'brain',
    summary: 'Stroke follow-up, headache, epilepsy, and movement disorder clinics.',
    description:
      'Neurology specialists manage migraine syndromes, neuropathies, seizure disorders, and secondary stroke prevention. Detailed neuro-cognitive and electrodiagnostic assessments guide personalised outpatient regimens.',
  },
  {
    code: 'PAED',
    name: 'Paediatrics',
    type: 'OPD',
    iconKey: 'baby',
    summary: 'Newborn wellness, immunisation, and childhood acute care.',
    description:
      'Paediatrics offers developmental screening, childhood vaccination schedules, and fever or respiratory triage in a family-friendly setting. Dedicated neonatology clinics support follow-up care for preterm infants.',
  },
  {
    code: 'PULM',
    name: 'Pulmonology',
    type: 'OPD',
    iconKey: 'wind',
    summary: 'Asthma, COPD, sleep apnoea, and respiratory infection management.',
    description:
      'The Pulmonology unit focuses on chronic airway obstruction, interstitial lung conditions, and post-infectious recovery. Pulmonary function evaluation and inhaler technique education are integrated into every clinic visit.',
  },
  {
    code: 'UROL',
    name: 'Urology',
    type: 'OPD',
    iconKey: 'droplets',
    summary: 'Kidney stone care, prostate health, and reconstructive urology.',
    description:
      'Urology clinics address urinary tract calculi, benign prostatic hyperplasia, and functional bladder conditions with minimally invasive protocols. Preventive metabolic stone counselling helps reduce recurrence risk.',
  },
  {
    code: 'DERM',
    name: 'Dermatology',
    type: 'OPD',
    iconKey: 'sparkles',
    summary: 'Clinical skin, hair, allergy, and pigment disorder dermatology.',
    description:
      'Our Dermatology service diagnoses chronic eczema, psoriasis, fungal infections, and urticaria using evidence-based regimens. Safe minor outpatient procedures and paediatric skin clinics run throughout the week.',
  },
  {
    code: 'GMED',
    name: 'General Medicine',
    type: 'OPD',
    iconKey: 'stethoscope',
    summary: 'Adult primary medicine, diabetes, thyroid, and multisystem care.',
    description:
      'General Medicine serves as the cornerstone for undifferentiated fevers, metabolic syndromes, hypertension, and chronic lifestyle conditions. Physicians coordinate multidisciplinary referrals when subspecialty evaluation is needed.',
  },
  {
    code: 'OBGY',
    name: 'Obstetrics and Gynaecology',
    type: 'OPD',
    iconKey: 'shield-plus',
    summary: 'Antenatal monitoring, reproductive endocrinology, and women’s wellness.',
    description:
      'Obstetrics and Gynaecology delivers structured antenatal checkups, high-risk pregnancy guidance, and PCOS management. Compassionate counselling and routine preventive screenings support women across every life stage.',
  },
  {
    code: 'ENT',
    name: 'ENT',
    type: 'OPD',
    iconKey: 'ear',
    summary: 'Ear, sinus, allergy, voice, and balance outpatient clinics.',
    description:
      'The ENT department evaluates chronic sinusitis, hearing loss, tonsillar infections, and vertigo disorders. Office nasal endoscopy and audiology screening help streamline outpatient diagnosis.',
  },
  {
    code: 'OPHT',
    name: 'Ophthalmology',
    type: 'OPD',
    iconKey: 'eye',
    summary: 'Comprehensive refraction, cataract, glaucoma, and retinal screening.',
    description:
      'Ophthalmology clinics conduct comprehensive vision testing, diabetic retinopathy screening, and cataract pre-operative assessments. Slit-lamp evaluations and intraocular pressure monitoring support early detection.',
  },
];

// Schedule patterns (1=Mon .. 6=Sat)
const TWO_SESSIONS_MON_SAT = [1, 2, 3, 4, 5, 6].flatMap((weekday) => [
  { weekday, startTime: '10:00:00', endTime: '14:00:00', label: 'Morning OPD', avgMinutes: 10 },
  { weekday, startTime: '17:00:00', endTime: '20:00:00', label: 'Evening OPD', avgMinutes: 10 },
]);
const MORNING_ONLY_MON_SAT = [1, 2, 3, 4, 5, 6].map((weekday) => ({
  weekday,
  startTime: '09:30:00',
  endTime: '13:30:00',
  label: 'Morning OPD',
  avgMinutes: 12,
}));
const ALT_MWF_TWO_SESSIONS = [1, 3, 5].flatMap((weekday) => [
  { weekday, startTime: '10:00:00', endTime: '14:00:00', label: 'Morning OPD', avgMinutes: 12 },
  { weekday, startTime: '17:00:00', endTime: '19:30:00', label: 'Evening OPD', avgMinutes: 12 },
]);
const ALT_TTS_TWO_SESSIONS = [2, 4, 6].flatMap((weekday) => [
  { weekday, startTime: '10:30:00', endTime: '14:00:00', label: 'Morning OPD', avgMinutes: 10 },
  { weekday, startTime: '16:30:00', endTime: '19:30:00', label: 'Evening OPD', avgMinutes: 10 },
]);
const ALT_TTS_MORNING = [2, 4, 6].map((weekday) => ({
  weekday,
  startTime: '10:00:00',
  endTime: '13:30:00',
  label: 'Morning OPD',
  avgMinutes: 12,
}));

const DOCTORS = [
  {
    username: 'dr_ananya_mukherjee',
    empCode: 'DOC-001',
    fullName: 'Dr. Ananya Mukherjee',
    deptCode: 'CARD',
    branchCode: 'SLK',
    designation: 'Senior Consultant (Sample Profile)',
    specialization: 'Interventional & Preventive Cardiology',
    qualification: 'MBBS, MD (Medicine), DM (Cardiology)',
    experienceYears: 18,
    phone: '+910000010101',
    email: 'ananya.mukherjee@example.com',
    languagesSpoken: 'English, Bengali, Hindi',
    photoUrl: '/demo/doctor-ananya-mukherjee.jpg',
    clinicalFocus:
      'Focuses on hypertension control, preventive lipid care, and early evaluation of chest discomfort and exertional breathlessness. Guides patients with chronic coronary risk through structured lifestyle and medication plans.',
    timings: TWO_SESSIONS_MON_SAT,
  },
  {
    username: 'dr_rohan_bhattacharya',
    empCode: 'DOC-002',
    fullName: 'Dr. Rohan Bhattacharya',
    deptCode: 'CARD',
    branchCode: 'NEW',
    designation: 'Consultant (Sample Profile)',
    specialization: 'Non-Invasive Cardiology',
    qualification: 'MBBS, MD, DNB (Cardiology)',
    experienceYears: 11,
    phone: '+910000010102',
    email: 'rohan.bhattacharya@example.com',
    languagesSpoken: 'English, Bengali, Hindi',
    photoUrl: '/demo/doctor-rohan-bhattacharya.jpg',
    clinicalFocus:
      'Specialises in echocardiography, arrhythmia screening, and outpatient heart failure follow-up. Works closely with primary physicians on post-discharge cardiac rehabilitation.',
    timings: TWO_SESSIONS_MON_SAT,
  },
  {
    username: 'dr_imran_qureshi',
    empCode: 'DOC-003',
    fullName: 'Dr. Imran Qureshi',
    deptCode: 'ORTH',
    branchCode: 'SLK',
    designation: 'Senior Consultant, Joint Replacement (Sample Profile)',
    specialization: 'Joint Replacement & Adult Reconstruction',
    qualification: 'MBBS, MS (Orthopaedics)',
    experienceYears: 20,
    phone: '+910000010103',
    email: 'imran.qureshi@example.com',
    languagesSpoken: 'English, Hindi, Urdu, Bengali',
    photoUrl: '/demo/doctor-imran-qureshi.jpg',
    clinicalFocus:
      'Evaluates advanced knee and hip osteoarthritis, degenerative spine pain, and complex fracture recovery. Emphasises conservative joint-preservation therapy before considering surgical reconstruction.',
    timings: TWO_SESSIONS_MON_SAT,
  },
  {
    username: 'dr_sneha_iyer',
    empCode: 'DOC-004',
    fullName: 'Dr. Sneha Iyer',
    deptCode: 'ORTH',
    branchCode: 'NEW',
    designation: 'Consultant, Sports Injury (Sample Profile)',
    specialization: 'Sports Injury & Arthroscopy',
    qualification: 'MBBS, MS (Orthopaedics)',
    experienceYears: 9,
    phone: '+910000010104',
    email: 'sneha.iyer@example.com',
    languagesSpoken: 'English, Tamil, Hindi',
    photoUrl: '/demo/doctor-sneha-iyer.jpg',
    clinicalFocus:
      'Treats ligament sprains, rotator cuff impingement, and meniscal knee injuries for active adults and adolescent athletes. Partners with rehabilitation specialists on progressive return-to-activity protocols.',
    timings: ALT_MWF_TWO_SESSIONS,
  },
  {
    username: 'dr_debashis_roy',
    empCode: 'DOC-005',
    fullName: 'Dr. Debashis Roy',
    deptCode: 'GAST',
    branchCode: 'SLK',
    designation: 'Senior Consultant (Sample Profile)',
    specialization: 'Medical Gastroenterology & Hepatology',
    qualification: 'MBBS, MD, DM (Gastroenterology)',
    experienceYears: 16,
    phone: '+910000010105',
    email: 'debashis.roy@example.com',
    languagesSpoken: 'English, Bengali, Hindi',
    photoUrl: '/demo/doctor-debashis-roy.jpg',
    clinicalFocus:
      'Manages fatty liver disease, reflux esophagitis, chronic dyspepsia, and inflammatory bowel disorders. Integrates dietary modification with targeted diagnostic endoscopy pathways.',
    timings: MORNING_ONLY_MON_SAT,
  },
  {
    username: 'dr_kavita_nair',
    empCode: 'DOC-006',
    fullName: 'Dr. Kavita Nair',
    deptCode: 'NEUR',
    branchCode: 'SLK',
    designation: 'Consultant (Sample Profile)',
    specialization: 'Clinical Neurology & Headache Medicine',
    qualification: 'MBBS, MD, DM (Neurology)',
    experienceYears: 12,
    phone: '+910000010106',
    email: 'kavita.nair@example.com',
    languagesSpoken: 'English, Malayalam, Hindi',
    photoUrl: '/demo/doctor-kavita-nair.jpg',
    clinicalFocus:
      'Provides structured evaluation for recurrent migraines, peripheral neuropathy, seizure control, and stroke prevention. Designs sustainable outpatient regimens tailored to daily functional routines.',
    timings: TWO_SESSIONS_MON_SAT,
  },
  {
    username: 'dr_sayan_ghosh',
    empCode: 'DOC-007',
    fullName: 'Dr. Sayan Ghosh',
    deptCode: 'PAED',
    branchCode: 'SLK',
    designation: 'Senior Consultant (Sample Profile)',
    specialization: 'General Paediatrics & Adolescent Health',
    qualification: 'MBBS, MD (Paediatrics)',
    experienceYears: 15,
    phone: '+910000010107',
    email: 'sayan.ghosh@example.com',
    languagesSpoken: 'English, Bengali, Hindi',
    photoUrl: '/demo/doctor-sayan-ghosh.jpg',
    clinicalFocus:
      'Looks after childhood respiratory illnesses, growth milestones, nutritional counselling, and routine immunisations. Supports parents with practical guidance for acute fever and school-age allergies.',
    timings: TWO_SESSIONS_MON_SAT,
  },
  {
    username: 'dr_meera_kulkarni',
    empCode: 'DOC-008',
    fullName: 'Dr. Meera Kulkarni',
    deptCode: 'PAED',
    branchCode: 'NEW',
    designation: 'Consultant, Neonatology (Sample Profile)',
    specialization: 'Neonatology & Infant Development',
    qualification: 'MBBS, DCH',
    experienceYears: 8,
    phone: '+910000010108',
    email: 'meera.kulkarni@example.com',
    languagesSpoken: 'English, Marathi, Hindi',
    photoUrl: '/demo/doctor-meera-kulkarni.jpg',
    clinicalFocus:
      'Leads newborn checkups, breastfeeding support, and early developmental follow-up clinics for preterm infants. Monitors infant weight trajectories and vaccination adherence throughout the first year.',
    timings: MORNING_ONLY_MON_SAT,
  },
  {
    username: 'dr_vikram_malhotra',
    empCode: 'DOC-009',
    fullName: 'Dr. Vikram Malhotra',
    deptCode: 'PULM',
    branchCode: 'SLK',
    designation: 'Consultant (Sample Profile)',
    specialization: 'Pulmonary & Sleep Medicine',
    qualification: 'MBBS, MD (Pulmonary Medicine)',
    experienceYears: 14,
    phone: '+910000010109',
    email: 'vikram.malhotra@example.com',
    languagesSpoken: 'English, Hindi, Punjabi',
    photoUrl: '/demo/doctor-vikram-malhotra.svg',
    clinicalFocus:
      'Focuses on bronchial asthma, COPD management, allergic bronchitis, and sleep-related breathing issues. Uses structured spirometry tracking to step-calibrate inhaled therapy.',
    timings: TWO_SESSIONS_MON_SAT,
  },
  {
    username: 'dr_farhan_siddiqui',
    empCode: 'DOC-010',
    fullName: 'Dr. Farhan Siddiqui',
    deptCode: 'UROL',
    branchCode: 'SLK',
    designation: 'Consultant (Sample Profile)',
    specialization: 'Endourology & Stone Disease',
    qualification: 'MBBS, MS, MCh (Urology)',
    experienceYears: 13,
    phone: '+910000010110',
    email: 'farhan.siddiqui@example.com',
    languagesSpoken: 'English, Hindi, Urdu',
    photoUrl: '/demo/doctor-farhan-siddiqui.svg',
    clinicalFocus:
      'Evaluates renal colic, recurrent kidney stones, and prostate enlargement symptoms in outpatient clinics. Emphasises metabolic prevention and minimally invasive stone clearance.',
    timings: TWO_SESSIONS_MON_SAT,
  },
  {
    username: 'dr_pooja_agarwal',
    empCode: 'DOC-011',
    fullName: 'Dr. Pooja Agarwal',
    deptCode: 'DERM',
    branchCode: 'PRK',
    designation: 'Consultant (Sample Profile)',
    specialization: 'Clinical Dermatology',
    qualification: 'MBBS, MD (Dermatology)',
    experienceYears: 10,
    phone: '+910000010111',
    email: 'pooja.agarwal@example.com',
    languagesSpoken: 'English, Hindi, Bengali',
    photoUrl: '/demo/doctor-pooja-agarwal.svg',
    clinicalFocus:
      'Treats atopic dermatitis, psoriasis, acne vulgaris, and hair-loss disorders with tailored medical skincare. Offers patch testing and gentle clinic-based dermatological care.',
    timings: TWO_SESSIONS_MON_SAT,
  },
  {
    username: 'dr_subhajit_dutta',
    empCode: 'DOC-012',
    fullName: 'Dr. Subhajit Dutta',
    deptCode: 'GMED',
    branchCode: 'SLK',
    designation: 'Senior Consultant (Sample Profile)',
    specialization: 'Internal Medicine & Diabetology',
    qualification: 'MBBS, MD (Medicine)',
    experienceYears: 22,
    phone: '+910000010112',
    email: 'subhajit.dutta@example.com',
    languagesSpoken: 'English, Bengali, Hindi',
    photoUrl: '/demo/doctor-subhajit-dutta.svg',
    clinicalFocus:
      'Leads long-term care for type 2 diabetes, thyroid disorders, seasonal fevers, and hypertension. Coordinates preventive geriatric health reviews and multimorbidity medication reconciliation.',
    timings: TWO_SESSIONS_MON_SAT,
  },
  {
    username: 'dr_lakshmi_narayanan',
    empCode: 'DOC-013',
    fullName: 'Dr. Lakshmi Narayanan',
    deptCode: 'GMED',
    branchCode: 'PRK',
    designation: 'Consultant (Sample Profile)',
    specialization: 'Adult Outpatient & Infectious Disease Medicine',
    qualification: 'MBBS, MD (Medicine)',
    experienceYears: 7,
    phone: '+910000010113',
    email: 'lakshmi.narayanan@example.com',
    languagesSpoken: 'English, Tamil, Hindi',
    photoUrl: '/demo/doctor-lakshmi-narayanan.svg',
    clinicalFocus:
      'Provides timely assessment for acute febrile illnesses, metabolic fatigue, anaemia, and preventive adult vaccinations. Partners with patients on clear lifestyle milestones.',
    timings: MORNING_ONLY_MON_SAT,
  },
  {
    username: 'dr_nandini_sengupta',
    empCode: 'DOC-014',
    fullName: 'Dr. Nandini Sengupta',
    deptCode: 'OBGY',
    branchCode: 'SLK',
    designation: 'Senior Consultant (Sample Profile)',
    specialization: 'Obstetrics & High-Risk Antenatal Care',
    qualification: 'MBBS, MS (Obstetrics and Gynaecology)',
    experienceYears: 17,
    phone: '+910000010114',
    email: 'nandini.sengupta@example.com',
    languagesSpoken: 'English, Bengali, Hindi',
    photoUrl: '/demo/doctor-nandini-sengupta.svg',
    clinicalFocus:
      'Guides expectant mothers through antenatal milestones, gestational diabetes monitoring, and postpartum recovery. Also leads outpatient clinics for PCOS and perimenopausal health.',
    timings: TWO_SESSIONS_MON_SAT,
  },
  {
    username: 'dr_tanvir_ahmed',
    empCode: 'DOC-015',
    fullName: 'Dr. Tanvir Ahmed',
    deptCode: 'ENT',
    branchCode: 'NEW',
    designation: 'Consultant (Sample Profile)',
    specialization: 'Rhinology & General ENT',
    qualification: 'MBBS, MS (ENT)',
    experienceYears: 12,
    phone: '+910000010115',
    email: 'tanvir.ahmed@example.com',
    languagesSpoken: 'English, Bengali, Hindi',
    photoUrl: '/demo/doctor-tanvir-ahmed.svg',
    clinicalFocus:
      'Manages allergic rhinitis, recurrent sinusitis, ear infections, and voice strain in outpatient clinics. Performs diagnostic video-endoscopic assessments of the upper airway.',
    timings: ALT_TTS_TWO_SESSIONS,
  },
  {
    username: 'dr_rhea_kapoor',
    empCode: 'DOC-016',
    fullName: 'Dr. Rhea Kapoor',
    deptCode: 'OPHT',
    branchCode: 'SLK',
    designation: 'Consultant (Sample Profile)',
    specialization: 'Cataract & Comprehensive Ophthalmology',
    qualification: 'MBBS, MS (Ophthalmology)',
    experienceYears: 9,
    phone: '+910000010116',
    email: 'rhea.kapoor@example.com',
    languagesSpoken: 'English, Hindi, Bengali',
    photoUrl: '/demo/doctor-rhea-kapoor.svg',
    clinicalFocus:
      'Conducts comprehensive eye exams, diabetic retinal screening, dry-eye therapy, and glaucoma pressure tracking. Counsels patients on cataract planning and visual ergonomics.',
    timings: ALT_TTS_MORNING,
  },
];

// Additional role users so every single hospital role has 1 named login (besides HOSPITAL_ADMIN + DOCTORs)
const ROLE_STAFF_USERS = [
  {
    username: 'owner_aarogya',
    empCode: 'STF-001',
    fullName: 'Soumya Chatterjee',
    designation: 'Hospital Trustee & Director',
    roleSlug: 'OWNER',
    deptCode: 'GMED',
    branchCode: 'SLK',
    phone: '+910000010301',
    email: 'owner@example.com',
  },
  {
    username: 'ms_aarogya',
    empCode: 'STF-002',
    fullName: 'Dr. Rituparna Banerjee',
    designation: 'Medical Superintendent',
    roleSlug: 'MEDICAL_DIRECTOR',
    deptCode: 'GMED',
    branchCode: 'SLK',
    phone: '+910000010302',
    email: 'ms@example.com',
  },
  {
    username: 'reception_aarogya',
    empCode: 'STF-003',
    fullName: 'Pallabi Mondal',
    designation: 'Senior Front Desk Coordinator',
    roleSlug: 'RECEPTIONIST',
    deptCode: 'GMED',
    branchCode: 'SLK',
    phone: '+910000010303',
    email: 'reception@example.com',
  },
  {
    username: 'nurse_aarogya',
    empCode: 'STF-004',
    fullName: 'Anjali Das',
    designation: 'Senior Nursing Sister',
    roleSlug: 'NURSE',
    deptCode: 'GMED',
    branchCode: 'SLK',
    phone: '+910000010304',
    email: 'nursing@example.com',
  },
  {
    username: 'emergency_aarogya',
    empCode: 'STF-005',
    fullName: 'Dr. Kunal Bose',
    designation: 'Emergency Medical Officer',
    roleSlug: 'EMERGENCY',
    deptCode: 'GMED',
    branchCode: 'SLK',
    phone: '+910000010305',
    email: 'emergency@example.com',
  },
  {
    username: 'ot_aarogya',
    empCode: 'STF-006',
    fullName: 'Subhadeep Ghosh',
    designation: 'OT Theatre Coordinator',
    roleSlug: 'OT_COORDINATOR',
    deptCode: 'ORTH',
    branchCode: 'SLK',
    phone: '+910000010306',
    email: 'ot@example.com',
  },
  {
    username: 'icu_aarogya',
    empCode: 'STF-007',
    fullName: 'Nabanita Dey',
    designation: 'Critical Care ICU Supervisor',
    roleSlug: 'ICU_STAFF',
    deptCode: 'PULM',
    branchCode: 'SLK',
    phone: '+910000010307',
    email: 'icu@example.com',
  },
  {
    username: 'pharmacy_aarogya',
    empCode: 'STF-008',
    fullName: 'Ritwik Pal',
    designation: 'Chief Clinical Pharmacist',
    roleSlug: 'PHARMACIST',
    deptCode: 'GMED',
    branchCode: 'SLK',
    phone: '+910000010308',
    email: 'pharmacy@example.com',
  },
  {
    username: 'lab_aarogya',
    empCode: 'STF-009',
    fullName: 'Tanushree Sarkar',
    designation: 'Senior Lab Technologist',
    roleSlug: 'LAB_TECH',
    deptCode: 'GMED',
    branchCode: 'SLK',
    phone: '+910000010309',
    email: 'lab@example.com',
  },
  {
    username: 'radiology_aarogya',
    empCode: 'STF-010',
    fullName: 'Dr. Siddhartha Basu',
    designation: 'Consultant Radiologist',
    roleSlug: 'RADIOLOGIST',
    deptCode: 'GMED',
    branchCode: 'SLK',
    phone: '+910000010310',
    email: 'radiology@example.com',
  },
];

// 25 completely fictional patients with unique last-4 phone digits (1001..1025)
const PATIENTS = [
  { firstName: 'Ayan', lastName: 'Chakraborty', dob: '1986-03-14', gender: 'MALE', bloodGroup: 'O+', phone: '+910000011001', branchCode: 'SLK', area: 'Salt Lake Block EC', postalCode: '700064', emergencyName: 'Mousumi Chakraborty', emergencyRel: 'Spouse', allergy: null },
  { firstName: 'Sreeparna', lastName: 'Sen', dob: '1991-07-22', gender: 'FEMALE', bloodGroup: 'A+', phone: '+910000011002', branchCode: 'SLK', area: 'Kankurgachi Main Road', postalCode: '700054', emergencyName: 'Debanjan Sen', emergencyRel: 'Spouse', allergy: 'Penicillin' },
  { firstName: 'Ramesh', lastName: 'Mahato', dob: '1958-11-03', gender: 'MALE', bloodGroup: 'B+', phone: '+910000011003', branchCode: 'SLK', area: 'Ultadanga HUDCO', postalCode: '700067', emergencyName: 'Bikash Mahato', emergencyRel: 'Son', allergy: null },
  { firstName: 'Zoya', lastName: 'Begum', dob: '1997-01-19', gender: 'FEMALE', bloodGroup: 'AB+', phone: '+910000011004', branchCode: 'SLK', area: 'Park Circus Maidan', postalCode: '700017', emergencyName: 'Imtiyaz Ali', emergencyRel: 'Father', allergy: null },
  { firstName: 'Pradip', lastName: 'Kundu', dob: '1952-09-08', gender: 'MALE', bloodGroup: 'O-', phone: '+910000011005', branchCode: 'SLK', area: 'Garia Station Road', postalCode: '700084', emergencyName: 'Rupa Kundu', emergencyRel: 'Daughter', allergy: 'Sulfonamides' },
  { firstName: 'Meghna', lastName: 'Biswas', dob: '2001-05-27', gender: 'FEMALE', bloodGroup: 'A+', phone: '+910000011006', branchCode: 'SLK', area: 'Dum Dum Cantt', postalCode: '700028', emergencyName: 'Aloke Biswas', emergencyRel: 'Father', allergy: null },
  { firstName: 'Arjun', lastName: 'Halder', dob: '2021-08-15', gender: 'MALE', bloodGroup: 'B+', phone: '+910000011007', branchCode: 'SLK', area: 'Lake Town Block A', postalCode: '700089', emergencyName: 'Rina Halder', emergencyRel: 'Mother', allergy: null },
  { firstName: 'Sharmistha', lastName: 'Ray', dob: '1964-12-30', gender: 'FEMALE', bloodGroup: 'O+', phone: '+910000011008', branchCode: 'SLK', area: 'Ballygunge Circular Road', postalCode: '700019', emergencyName: 'Souvik Ray', emergencyRel: 'Son', allergy: null },
  { firstName: 'Nikhil', lastName: 'Jaiswal', dob: '1983-06-11', gender: 'MALE', bloodGroup: 'A-', phone: '+910000011009', branchCode: 'SLK', area: 'Phoolbagan Crossing', postalCode: '700010', emergencyName: 'Sunita Jaiswal', emergencyRel: 'Spouse', allergy: null },
  { firstName: 'Tania', lastName: 'Mazumdar', dob: '1994-10-05', gender: 'FEMALE', bloodGroup: 'B+', phone: '+910000011010', branchCode: 'SLK', area: 'Behala Chowrasta', postalCode: '700008', emergencyName: 'Samar Mazumdar', emergencyRel: 'Father', allergy: null },
  { firstName: 'Harpreet', lastName: 'Singh', dob: '1976-02-18', gender: 'MALE', bloodGroup: 'O+', phone: '+910000011011', branchCode: 'SLK', area: 'Bhowanipore Elgin Road', postalCode: '700020', emergencyName: 'Jaspreet Kaur', emergencyRel: 'Spouse', allergy: 'Aspirin' },
  { firstName: 'Ishita', lastName: 'Saha', dob: '1989-04-24', gender: 'FEMALE', bloodGroup: 'AB+', phone: '+910000011012', branchCode: 'SLK', area: 'Kasba Bosepukur', postalCode: '700042', emergencyName: 'Anirban Saha', emergencyRel: 'Spouse', allergy: null },
  { firstName: 'Bimal', lastName: 'Barua', dob: '1950-08-02', gender: 'MALE', bloodGroup: 'B-', phone: '+910000011013', branchCode: 'SLK', area: 'Jadavpur 8B', postalCode: '700032', emergencyName: 'Ritu Barua', emergencyRel: 'Daughter', allergy: null },
  { firstName: 'Kavya', lastName: 'Nambiar', dob: '2019-11-12', gender: 'FEMALE', bloodGroup: 'O+', phone: '+910000011014', branchCode: 'SLK', area: 'Tollygunge Golf Green', postalCode: '700095', emergencyName: 'Rajesh Nambiar', emergencyRel: 'Father', allergy: null },
  { firstName: 'Saurav', lastName: 'Dey', dob: '1979-07-09', gender: 'MALE', bloodGroup: 'A+', phone: '+910000011015', branchCode: 'SLK', area: 'Salt Lake AE Block', postalCode: '700064', emergencyName: 'Piyali Dey', emergencyRel: 'Spouse', allergy: null },
  { firstName: 'Rukhsar', lastName: 'Parveen', dob: '1993-03-28', gender: 'FEMALE', bloodGroup: 'B+', phone: '+910000011016', branchCode: 'SLK', area: 'Topsia Tiljala', postalCode: '700039', emergencyName: 'Salman Ansari', emergencyRel: 'Spouse', allergy: null },
  { firstName: 'Devendra', lastName: 'Tiwari', dob: '1969-09-17', gender: 'MALE', bloodGroup: 'O+', phone: '+910000011017', branchCode: 'NEW', area: 'Newtown Action Area I', postalCode: '700156', emergencyName: 'Rekha Tiwari', emergencyRel: 'Spouse', allergy: null },
  { firstName: 'Madhumita', lastName: 'Mitra', dob: '1984-12-06', gender: 'FEMALE', bloodGroup: 'A+', phone: '+910000011018', branchCode: 'NEW', area: 'Newtown Uniworld City', postalCode: '700160', emergencyName: 'Subhojit Mitra', emergencyRel: 'Spouse', allergy: 'Ibuprofen' },
  { firstName: 'Koushik', lastName: 'Bhattacharjee', dob: '1996-05-01', gender: 'MALE', bloodGroup: 'B+', phone: '+910000011019', branchCode: 'NEW', area: 'Chinar Park Teghoria', postalCode: '700157', emergencyName: 'Tapan Bhattacharjee', emergencyRel: 'Father', allergy: null },
  { firstName: 'Anwesha', lastName: 'Sengupta', dob: '2023-02-20', gender: 'FEMALE', bloodGroup: 'O+', phone: '+910000011020', branchCode: 'NEW', area: 'Rajarhat Derozio', postalCode: '700136', emergencyName: 'Sohini Sengupta', emergencyRel: 'Mother', allergy: null },
  { firstName: 'Firoz', lastName: 'Alam', dob: '1961-04-13', gender: 'MALE', bloodGroup: 'AB-', phone: '+910000011021', branchCode: 'NEW', area: 'Baguiati Joramandir', postalCode: '700059', emergencyName: 'Shabana Alam', emergencyRel: 'Spouse', allergy: null },
  { firstName: 'Pallavi', lastName: 'Choudhary', dob: '1988-08-25', gender: 'FEMALE', bloodGroup: 'O+', phone: '+910000011022', branchCode: 'NEW', area: 'Newtown Eco Space', postalCode: '700163', emergencyName: 'Vivek Choudhary', emergencyRel: 'Spouse', allergy: null },
  { firstName: 'Subrata', lastName: 'Naskar', dob: '1955-06-30', gender: 'MALE', bloodGroup: 'B+', phone: '+910000011023', branchCode: 'PRK', area: 'Alipore Belvedere Road', postalCode: '700027', emergencyName: 'Suman Naskar', emergencyRel: 'Son', allergy: null },
  { firstName: 'Gargi', lastName: 'Bhatia', dob: '1999-09-14', gender: 'FEMALE', bloodGroup: 'A+', phone: '+910000011024', branchCode: 'PRK', area: 'Camac Street', postalCode: '700016', emergencyName: 'Rohan Bhatia', emergencyRel: 'Brother', allergy: null },
  { firstName: 'Tarun', lastName: 'Pramanik', dob: '1973-01-07', gender: 'MALE', bloodGroup: 'O+', phone: '+910000011025', branchCode: 'PRK', area: 'Esplanade Elliot Road', postalCode: '700016', emergencyName: 'Kajal Pramanik', emergencyRel: 'Spouse', allergy: null },
];

async function resetDemoTenant(conn) {
  const [rows] = await conn.query(
    `SELECT id, uuid, name, slug, is_demo FROM ${DB}.tenants WHERE slug = ? AND deleted_at IS NULL LIMIT 1`,
    [DEMO_HOSPITAL_SLUG],
  );
  if (!rows.length) {
    console.log(`[RESET] No existing tenant found for slug '${DEMO_HOSPITAL_SLUG}'. Nothing to delete.`);
    return;
  }
  const tenant = rows[0];
  const tenantId = Number(tenant.id);
  const tenantUuid = String(tenant.uuid);
  if (tenantId === 1 || Number(tenant.is_demo) !== 1) {
    throw new Error(
      `REFUSING --reset: tenant id=${tenantId} slug='${tenant.slug}' is_demo=${tenant.is_demo} is protected and cannot be deleted.`,
    );
  }
  console.log(`[RESET] Removing demo tenant '${tenant.name}' (id=${tenantId}) and its isolated data...`);

  // Appointment / Queue DB
  await deleteByTenant(conn, DB, 'queue_events', tenantId, tenantUuid);
  await deleteByTenant(conn, DB, 'queue_tokens', tenantId, tenantUuid);
  await deleteByTenant(conn, DB, 'doctor_queue_sessions', tenantId, tenantUuid);
  await deleteByTenant(conn, DB, 'doctor_opd_timings', tenantId, tenantUuid);
  await deleteByTenant(conn, DB, 'appointments', tenantId, tenantUuid);
  await deleteByTenant(conn, DB, 'appointment_slots', tenantId, tenantUuid);

  // Billing DB
  await deleteByTenant(conn, DB, 'payments', tenantId, tenantUuid);
  await deleteByTenant(conn, DB, 'insurance_claims', tenantId, tenantUuid);
  await deleteByTenant(conn, DB, 'invoices', tenantId, tenantUuid);
  await deleteByTenant(conn, DB, 'encounter_charges', tenantId, tenantUuid);
  await deleteByTenant(conn, DB, 'insurance_payers', tenantId, tenantUuid);
  await deleteByTenant(conn, DB, 'tariffs', tenantId, tenantUuid);

  // EMR DB
  await deleteByTenant(conn, DB, 'medication_administrations', tenantId, tenantUuid);
  await deleteByTenant(conn, DB, 'medication_orders', tenantId, tenantUuid);
  await deleteByTenant(conn, DB, 'diagnoses', tenantId, tenantUuid);
  await deleteByTenant(conn, DB, 'vitals', tenantId, tenantUuid);
  await deleteByTenant(conn, DB, 'clinical_notes', tenantId, tenantUuid);
  await deleteByTenant(conn, DB, 'encounters', tenantId, tenantUuid);

  // IPD DB
  await deleteByTenant(conn, DB, 'bed_transfers', tenantId, tenantUuid);
  await deleteByTenant(conn, DB, 'admissions', tenantId, tenantUuid);
  await deleteByTenant(conn, DB, 'surgery_schedules', tenantId, tenantUuid);
  await deleteByTenant(conn, DB, 'beds', tenantId, tenantUuid);
  await deleteByTenant(conn, DB, 'operation_theatres', tenantId, tenantUuid);
  await deleteByTenant(conn, DB, 'wards', tenantId, tenantUuid);

  // Patients DB
  await deleteByTenant(conn, DB, 'patient_documents', tenantId, tenantUuid);
  await deleteByTenant(conn, DB, 'patient_allergies', tenantId, tenantUuid);
  await deleteByTenant(conn, DB, 'patient_consents', tenantId, tenantUuid);
  await deleteByTenant(conn, DB, 'patient_proxies', tenantId, tenantUuid);
  await deleteByTenant(conn, DB, 'patient_merge_audits', tenantId, tenantUuid);
  await deleteByTenant(conn, DB, 'patient_registration_configs', tenantId, tenantUuid);
  await deleteByTenant(conn, DB, 'patients', tenantId, tenantUuid);

  // Core zaqsa_db child rows
  await deleteIfExists(
    conn,
    DB,
    'radiology_reports',
    `order_id IN (SELECT id FROM ${DB}.radiology_orders WHERE tenant_id = ?)`,
    [tenantId],
  );
  await deleteByTenant(conn, DB, 'radiology_orders', tenantId, tenantUuid);
  await deleteByTenant(conn, DB, 'lab_results', tenantId, tenantUuid);
  await deleteByTenant(conn, DB, 'lab_orders', tenantId, tenantUuid);
  await deleteByTenant(conn, DB, 'lab_tests_master', tenantId, tenantUuid);
  await deleteByTenant(conn, DB, 'attendance_logs', tenantId, tenantUuid);
  await deleteByTenant(conn, DB, 'staff_biometrics', tenantId, tenantUuid);
  await deleteByTenant(conn, DB, 'staff_rosters', tenantId, tenantUuid);
  await deleteByTenant(conn, DB, 'leave_requests', tenantId, tenantUuid);
  await deleteByTenant(conn, DB, 'payroll_items', tenantId, tenantUuid);
  await deleteByTenant(conn, DB, 'payroll_runs', tenantId, tenantUuid);
  await deleteByTenant(conn, DB, 'shifts', tenantId, tenantUuid);
  await deleteByTenant(conn, DB, 'staff_profiles', tenantId, tenantUuid);
  await deleteByTenant(conn, DB, 'notifications', tenantId, tenantUuid);
  await deleteByTenant(conn, DB, 'audit_events', tenantId, tenantUuid);
  await deleteIfExists(
    conn,
    DB,
    'refresh_tokens',
    `user_id IN (SELECT id FROM ${DB}.users WHERE tenant_id = ?)`,
    [tenantId],
  );
  await deleteIfExists(
    conn,
    DB,
    'user_roles',
    `user_id IN (SELECT id FROM ${DB}.users WHERE tenant_id = ?)`,
    [tenantId],
  );
  await deleteIfExists(conn, DB, 'users', 'tenant_id = ?', [tenantId]);
  await deleteIfExists(
    conn,
    DB,
    'departments',
    `branch_id IN (SELECT id FROM ${DB}.branches WHERE tenant_id = ?)`,
    [tenantId],
  );
  await deleteIfExists(conn, DB, 'branches', 'tenant_id = ?', [tenantId]);
  await deleteIfExists(
    conn,
    DB,
    'role_permissions',
    `role_id IN (SELECT id FROM ${DB}.roles WHERE tenant_id = ?)`,
    [tenantId],
  );
  await deleteIfExists(conn, DB, 'roles', 'tenant_id = ?', [tenantId]);
  await deleteIfExists(conn, DB, 'tenant_features', 'tenant_id = ?', [tenantId]);
  await deleteIfExists(conn, DB, 'tenant_subscriptions', 'tenant_id = ?', [tenantId]);
  await conn.query(`DELETE FROM ${DB}.tenants WHERE id = ? AND is_demo = 1 AND id <> 1`, [tenantId]);
  console.log(`[RESET] Cleanly deleted demo tenant id=${tenantId}.`);
}

async function main() {
  if (process.env.NODE_ENV === 'production') {
    throw new Error('REFUSING seed:demo execution in NODE_ENV=production (demo credentials must never run in production).');
  }

  loadDotEnv();
  const mysqlPassword = process.env.MYSQL_PASSWORD;
  if (!mysqlPassword) {
    throw new Error('MYSQL_PASSWORD is required (set in .env or environment).');
  }

  const useSsl = /^(1|true|yes|required)$/i.test(String(process.env.MYSQL_SSL || '').trim());
  const conn = await mysql.createConnection({
    host: process.env.MYSQL_HOST || '127.0.0.1',
    port: Number(process.env.MYSQL_PORT || 3307),
    user: process.env.MYSQL_USER || 'zaqsa',
    password: mysqlPassword,
    ...(useSsl ? { ssl: { minVersion: 'TLSv1.2', rejectUnauthorized: true } } : {}),
    multipleStatements: false,
  });

  try {
    if (RESET_MODE) {
      await resetDemoTenant(conn);
    }

    // ── Section 1: Onboard Demo Tenant via Existing SubscriptionService Path ──
    console.log(`\n[1/4] Checking tenant '${DEMO_HOSPITAL_SLUG}'...`);
    let [tenantRows] = await conn.query(
      `SELECT id, name, slug FROM ${DB}.tenants WHERE slug = ? AND deleted_at IS NULL LIMIT 1`,
      [DEMO_HOSPITAL_SLUG],
    );

    let tenantId = tenantRows[0]?.id ? Number(tenantRows[0].id) : null;
    if (!tenantId) {
      console.log(`      Onboarding '${DEMO_HOSPITAL_NAME}' via POST /auth/superadmin/tenants...`);
      const superToken = await getSuperAdminToken();
      const created = await apiJson('/auth/superadmin/tenants', {
        method: 'POST',
        token: superToken,
        body: {
          name: DEMO_HOSPITAL_NAME,
          slug: DEMO_HOSPITAL_SLUG,
          contactEmail: HOSPITAL_PROFILE.contactEmail,
          contactPhone: HOSPITAL_PROFILE.contactPhone,
          address: HOSPITAL_PROFILE.address,
          planCode: 'ENTERPRISE',
          billingCycle: 'ANNUAL',
          branchName: BRANCHES[0].name,
          branchCode: BRANCHES[0].code,
          branchCity: BRANCHES[0].city,
          adminFullName: 'Arindam Sen (Demo Admin)',
          adminUsername: DEMO_ADMIN_USERNAME,
          adminPassword: DEMO_STAFF_PASSWORD,
        },
      });
      tenantId = Number(created.id);
      console.log(`      Created tenant id=${tenantId} (${created.slug}) via SubscriptionService.`);
    } else {
      console.log(`      Found existing demo tenant id=${tenantId}. Updating settings idempotently.`);
    }

    // Apply extended public metadata + demo flags cleanly on demo tenant only
    await conn.query(
      `UPDATE ${DB}.tenants
       SET name = ?,
           contact_email = ?,
           contact_phone = ?,
           address = ?,
           timezone = ?,
           queue_mode = 1,
           queue_opening_minutes_before = 60,
           is_demo = 1,
           demo_ignore_session_hours = 1,
           tagline = ?,
           about_text = ?,
           hero_headline = ?,
           hero_subline = ?,
           hero_image_url = ?,
           campus_image_url = ?,
           logo_url = ?,
           established_year = ?,
           facilities_json = ?,
           emergency_phone = ?,
           booking_phone = ?,
           admission_phone = ?
       WHERE id = ? AND slug = ? AND id <> 1`,
      [
        HOSPITAL_PROFILE.name,
        HOSPITAL_PROFILE.contactEmail,
        HOSPITAL_PROFILE.contactPhone,
        HOSPITAL_PROFILE.address,
        HOSPITAL_PROFILE.timezone,
        HOSPITAL_PROFILE.tagline,
        HOSPITAL_PROFILE.aboutText,
        HOSPITAL_PROFILE.heroHeadline,
        HOSPITAL_PROFILE.heroSubline,
        HOSPITAL_PROFILE.heroImageUrl,
        HOSPITAL_PROFILE.campusImageUrl,
        HOSPITAL_PROFILE.logoUrl,
        HOSPITAL_PROFILE.establishedYear,
        JSON.stringify(HOSPITAL_PROFILE.facilities),
        HOSPITAL_PROFILE.emergencyPhone,
        HOSPITAL_PROFILE.bookingPhone,
        HOSPITAL_PROFILE.admissionPhone,
        tenantId,
        DEMO_HOSPITAL_SLUG,
      ],
    );

    const adminLogin = await apiJson('/auth/login', {
      method: 'POST',
      body: { username: DEMO_ADMIN_USERNAME, password: DEMO_STAFF_PASSWORD, tenantId },
    });
    const adminToken = adminLogin.accessToken;
    if (!adminToken) throw new Error('Failed to authenticate demo hospital admin.');

    // ── Section 2: 3 Branches (Idempotent Upsert via Admin API) ─────────────
    console.log('\n[2/4] Seeding 3 hospital branches...');
    const existingBranches = await apiJson(`/auth/admin/branches?tenantId=${tenantId}`, { token: adminToken });
    const branchByCode = new Map(existingBranches.map((b) => [String(b.code).toUpperCase(), b]));

    for (const b of BRANCHES) {
      const existing = branchByCode.get(b.code);
      const payload = { tenantId, ...b, isActive: true };
      const saved = existing
        ? await apiJson(`/auth/admin/branches/${existing.id}?tenantId=${tenantId}`, {
            method: 'PUT',
            token: adminToken,
            body: payload,
          })
        : await apiJson('/auth/admin/branches', {
            method: 'POST',
            token: adminToken,
            body: payload,
          });
      branchByCode.set(b.code, saved);
    }
    const mainBranch = branchByCode.get('SLK');
    console.log(`      Active branches: ${BRANCHES.map((b) => `${b.code}(id=${branchByCode.get(b.code).id})`).join(', ')}`);

    // ── Section 3: 12 Clinical Departments on Main Campus ────────────────────
    console.log('\n[3/4] Seeding 12 clinical departments...');
    const existingDepts = await apiJson(`/auth/admin/departments?branchId=${mainBranch.id}`, { token: adminToken });
    const deptByCode = new Map(existingDepts.map((d) => [String(d.code).toUpperCase(), d]));

    for (const d of DEPARTMENTS) {
      const existing = deptByCode.get(d.code);
      const payload = { branchId: mainBranch.id, ...d, isActive: true };
      const saved = existing
        ? await apiJson(`/auth/admin/departments/${existing.id}?branchId=${mainBranch.id}`, {
            method: 'PUT',
            token: adminToken,
            body: payload,
          })
        : await apiJson('/auth/admin/departments', {
            method: 'POST',
            token: adminToken,
            body: payload,
          });
      deptByCode.set(d.code, saved);
    }
    console.log(`      Active departments on SLK: ${deptByCode.size}`);

    // ── Section 4: 16 Doctors + Profiles + Weekly OPD Timings ────────────────
    console.log('\n[4/4] Seeding 16 fictional doctors, profiles & OPD timings...');
    const [existingUsers] = await conn.query(
      `SELECT id, username FROM ${DB}.users WHERE tenant_id = ? AND deleted_at IS NULL`,
      [tenantId],
    );
    const userByUsername = new Map(existingUsers.map((u) => [u.username, u]));

    let createdDoctors = 0;
    let updatedDoctors = 0;
    let timingsSaved = 0;

    for (const doc of DOCTORS) {
      const branch = branchByCode.get(doc.branchCode);
      const dept = deptByCode.get(doc.deptCode);
      if (!branch || !dept) {
        throw new Error(`Missing branch(${doc.branchCode}) or dept(${doc.deptCode}) for ${doc.fullName}`);
      }

      let userId = userByUsername.get(doc.username)?.id ? Number(userByUsername.get(doc.username).id) : null;
      if (!userId) {
        const createdUser = await apiJson('/auth/admin/users', {
          method: 'POST',
          token: adminToken,
          body: {
            tenantId,
            branchId: branch.id,
            departmentId: dept.id,
            employeeId: doc.empCode,
            fullName: doc.fullName,
            email: doc.email,
            phone: doc.phone,
            username: doc.username,
            password: DEMO_STAFF_PASSWORD,
            roleSlugs: ['DOCTOR'],
          },
        });
        userId = Number(createdUser.id);
        createdDoctors += 1;
      } else {
        await apiJson(`/auth/admin/users/${userId}?tenantId=${tenantId}`, {
          method: 'PUT',
          token: adminToken,
          body: {
            fullName: doc.fullName,
            email: doc.email,
            phone: doc.phone,
            employeeId: doc.empCode,
            branchId: branch.id,
            departmentId: dept.id,
            status: 'ACTIVE',
          },
        });
        updatedDoctors += 1;
      }

      await conn.query(
        `INSERT INTO ${DB}.staff_profiles
          (uuid, user_id, tenant_id, employee_code, designation, department_id, employment_type, join_date,
           registration_number, specialization, qualification, experience_years, clinical_focus, languages_spoken, photo_url, is_active)
         VALUES (?, ?, ?, ?, ?, ?, 'CONSULTANT', '2023-04-01', ?, ?, ?, ?, ?, ?, ?, 1)
         ON DUPLICATE KEY UPDATE
           employee_code = VALUES(employee_code),
           designation = VALUES(designation),
           department_id = VALUES(department_id),
           specialization = VALUES(specialization),
           qualification = VALUES(qualification),
           experience_years = VALUES(experience_years),
           clinical_focus = VALUES(clinical_focus),
           languages_spoken = VALUES(languages_spoken),
           photo_url = VALUES(photo_url),
           is_active = 1`,
        [
          uuidFromTag(`aarogya-staff-${doc.empCode}`),
          userId,
          tenantId,
          doc.empCode,
          doc.designation,
          dept.id,
          `SAMPLE-${doc.empCode}`,
          doc.specialization,
          doc.qualification,
          doc.experienceYears,
          doc.clinicalFocus,
          doc.languagesSpoken,
          doc.photoUrl,
        ],
      );

      // Save weekly OPD timings only if missing (preserves active daily sessions/tokens on idempotent re-runs)
      const [timingCntRows] = await conn.query(
        `SELECT COUNT(*) AS cnt FROM ${DB}.doctor_opd_timings WHERE tenant_id = ? AND doctor_id = ? AND active = 1`,
        [String(tenantId), userId],
      );
      if (Number(timingCntRows[0]?.cnt) === 0) {
        await apiJson(`/queue/timings/${userId}`, {
          method: 'PUT',
          token: adminToken,
          body: {
            entries: doc.timings.map((t) => ({
              departmentId: dept.id,
              branchId: String(branch.id),
              weekday: t.weekday,
              startTime: t.startTime,
              endTime: t.endTime,
              label: t.label,
              maxTokens: 25,
              avgMinutes: t.avgMinutes,
              active: true,
            })),
          },
        });
        timingsSaved += doc.timings.length;
      }
    }

    // ── Section 5: 1 Role Staff Account Per Hospital Role ───────────────────
    if (process.env.NODE_ENV === 'production') {
      throw new Error('REFUSING staff user creation in NODE_ENV=production.');
    }
    console.log('\n[5/6] Seeding 1 staff account per hospital role...');
    const [latestUsers] = await conn.query(
      `SELECT id, username FROM ${DB}.users WHERE tenant_id = ? AND deleted_at IS NULL`,
      [tenantId],
    );
    const staffUserMap = new Map(latestUsers.map((u) => [u.username, u]));

    let createdStaff = 0;
    let updatedStaff = 0;

    for (const st of ROLE_STAFF_USERS) {
      const branch = branchByCode.get(st.branchCode) || mainBranch;
      const dept = deptByCode.get(st.deptCode);
      let userId = staffUserMap.get(st.username)?.id ? Number(staffUserMap.get(st.username).id) : null;
      if (!userId) {
        const created = await apiJson('/auth/admin/users', {
          method: 'POST',
          token: adminToken,
          body: {
            tenantId,
            branchId: branch.id,
            departmentId: dept?.id ?? null,
            employeeId: st.empCode,
            fullName: st.fullName,
            email: st.email,
            phone: st.phone,
            username: st.username,
            password: DEMO_STAFF_PASSWORD,
            roleSlugs: [st.roleSlug],
          },
        });
        userId = Number(created.id);
        createdStaff += 1;
      } else {
        await apiJson(`/auth/admin/users/${userId}?tenantId=${tenantId}`, {
          method: 'PUT',
          token: adminToken,
          body: {
            fullName: st.fullName,
            email: st.email,
            phone: st.phone,
            employeeId: st.empCode,
            branchId: branch.id,
            departmentId: dept?.id ?? null,
            status: 'ACTIVE',
          },
        });
        updatedStaff += 1;
      }

      await conn.query(
        `INSERT INTO ${DB}.staff_profiles
          (uuid, user_id, tenant_id, employee_code, designation, department_id, employment_type, join_date, is_active)
         VALUES (?, ?, ?, ?, ?, ?, 'FULL_TIME', '2024-01-15', 1)
         ON DUPLICATE KEY UPDATE
           employee_code = VALUES(employee_code),
           designation = VALUES(designation),
           department_id = VALUES(department_id),
           is_active = 1`,
        [uuidFromTag(`aarogya-staff-${st.empCode}`), userId, tenantId, st.empCode, st.designation, dept?.id ?? null],
      );
    }

    // ── Section 6: 25 Fictional Patients via patient-service UHID generator ─
    console.log('\n[6/6] Seeding 25 fictional patients via patient-service...');
    const [existingPatients] = await conn.query(
      `SELECT id, uhid, phone FROM ${DB}.patients WHERE tenant_id = ?`,
      [String(tenantId)],
    );
    const patientByPhone = new Map(existingPatients.map((p) => [String(p.phone), p]));

    let createdPatients = 0;
    const sampleUhids = [];

    for (const pt of PATIENTS) {
      const existingPt = patientByPhone.get(pt.phone);
      if (existingPt) {
        sampleUhids.push({ name: `${pt.firstName} ${pt.lastName}`, uhid: existingPt.uhid, last4: pt.phone.slice(-4) });
        continue;
      }

      const branch = branchByCode.get(pt.branchCode) || mainBranch;
      const email = `${pt.firstName.toLowerCase()}.${pt.lastName.toLowerCase()}@example.com`;
      const createdPt = await apiJson('/patients', {
        method: 'POST',
        token: adminToken,
        body: {
          branchId: String(branch.id),
          branchCode: branch.code,
          firstName: pt.firstName,
          lastName: pt.lastName,
          dateOfBirth: pt.dob,
          gender: pt.gender,
          bloodGroup: pt.bloodGroup,
          bloodGroupVerified: true,
          allergyStatus: pt.allergy ? 'KNOWN' : 'NONE_KNOWN',
          phone: pt.phone,
          email,
          addressLine1: pt.area,
          city: 'Kolkata',
          state: 'West Bengal',
          postalCode: pt.postalCode,
          country: 'India',
          preferredLanguage: 'English',
          emergencyContactName: pt.emergencyName,
          emergencyContactPhone: pt.phone.replace(/\d{2}$/, '99'),
          emergencyContactRelation: pt.emergencyRel,
          bypassDuplicateCheck: false,
          initialAllergies: pt.allergy
            ? [{
                allergenName: pt.allergy,
                allergenType: 'DRUG',
                severity: 'MODERATE',
                verificationStatus: 'CONFIRMED',
                reaction: 'Rash / Urticaria',
              }]
            : [],
        },
      });
      createdPatients += 1;
      sampleUhids.push({ name: `${pt.firstName} ${pt.lastName}`, uhid: createdPt.uhid, last4: pt.phone.slice(-4) });
    }

    // ── Section 7: Today's Live OPD Queue Sessions (4 doctors) ──────────────
    console.log('\n[7/7] Seeding today’s live OPD queue sessions (RUNNING, NOT_STARTED, PAUSED, CLOSED)...');
    const todayKolkata = new Intl.DateTimeFormat('en-CA', {
      timeZone: HOSPITAL_PROFILE.timezone,
      year: 'numeric',
      month: '2-digit',
      day: '2-digit',
    }).format(new Date());

    const [todayRows] = await conn.query(
      `SELECT
        (SELECT COUNT(*) FROM ${DB}.doctor_queue_sessions WHERE tenant_id = ? AND queue_date = ?) AS sessionCnt,
        (SELECT COUNT(*) FROM ${DB}.queue_tokens WHERE tenant_id = ? AND queue_date = ?) AS tokenCnt`,
      [String(tenantId), todayKolkata, String(tenantId), todayKolkata],
    );
    let queueSeedNote = 'already seeded for today (skipped; use Reset demo queue in app or --reset)';
    if (Number(todayRows[0]?.tokenCnt) === 0 || RESET_MODE) {
      const resetRes = await apiJson('/queue/demo/reset', {
        method: 'POST',
        token: adminToken,
        body: {},
      });
      queueSeedNote = `seeded ${resetRes.sessionsSeeded} sessions, ${resetRes.tokensSeeded} tokens for ${resetRes.date}`;
    }

    // ── Section 8: 40 Encounters (Vitals, Notes, Diagnoses, Rx) + Shadow FKs ─
    console.log('\n[8/13] Seeding 40 EMR encounters & clinical records over the last 30 days...');
    const [allDemoPatients] = await conn.query(
      `SELECT id, uhid, first_name, last_name, date_of_birth, gender, blood_group, phone, email, address_line1, city, state, postal_code, branch_id FROM ${DB}.patients WHERE tenant_id = ? ORDER BY uhid`,
      [String(tenantId)],
    );
    const [allDoctorUsers] = await conn.query(
      `SELECT u.id, u.username, u.full_name, u.department_id, u.branch_id, d.code AS dept_code
       FROM ${DB}.users u
       LEFT JOIN ${DB}.departments d ON d.id = u.department_id
       WHERE u.tenant_id = ? AND u.username LIKE 'dr_%' AND u.deleted_at IS NULL
       ORDER BY u.id`,
      [tenantId],
    );

    // Numeric ID mapping for Lab/Radiology scalar patient_id/encounter_id columns in zaqsa_hospital
    const shadowPatientsByUhid = new Map();
    for (const pt of allDemoPatients) {
      shadowPatientsByUhid.set(pt.uhid, { ...pt, numericId: toNumericId(pt.id, pt.uhid) });
    }

    const CLINICAL_CASES = [
      { deptCode: 'CARD', complaint: 'Exertional chest tightness & raised BP readings', icd10: 'I10', diag: 'Essential (primary) hypertension', subj: 'Patient reports occasional occipital headache and home systolic readings of 150 mmHg over 2 weeks.', obj: 'Alert, heart sounds S1 S2 regular, no murmur, mild ankle fullness.', assess: 'Stage 1 uncontrolled hypertension; low-moderate cardiac risk.', plan: 'Start amlodipine 5mg OD, low-sodium DASH diet, lipid profile & ECG review in 2 weeks.', drug: 'Amlodipine', generic: 'Amlodipine Besylate', dose: 5, unit: 'mg', freq: 'OD', days: 30, sys: 148, dia: 92, hr: 78, spo2: 98, temp: 36.7 },
      { deptCode: 'GMED', complaint: 'Persistent fatigue, increased thirst and fasting sugar 162 mg/dL', icd10: 'E11.9', diag: 'Type 2 diabetes mellitus without complications', subj: 'Reports polyuria and post-lunch fatigue for 3 weeks; irregular dietary timing.', obj: 'BMI 27.4, no pedal neuropathy, chest clear.', assess: 'Newly detected/suboptimally controlled type 2 diabetes mellitus.', plan: 'Start metformin 500mg BD with meals, HbA1c test, nutritionist referral.', drug: 'Metformin', generic: 'Metformin Hydrochloride', dose: 500, unit: 'mg', freq: 'BD', days: 30, sys: 128, dia: 82, hr: 76, spo2: 99, temp: 36.8, glucose: 168 },
      { deptCode: 'ORTH', complaint: 'Bilateral knee stiffness climbing stairs since 3 months', icd10: 'M17.0', diag: 'Bilateral primary osteoarthritis of knee', subj: 'Morning stiffness lasting 15 minutes, pain worse descending stairs.', obj: 'Mild medial joint line tenderness, crepitus on flexion, no gross effusion.', assess: 'Early bilateral knee osteoarthritis.', plan: 'Quadriceps isometric physiotherapy, short course topical NSAID gel, X-ray knee.', drug: 'Etoricoxib', generic: 'Etoricoxib', dose: 60, unit: 'mg', freq: 'OD', days: 7, sys: 132, dia: 84, hr: 74, spo2: 98, temp: 36.6 },
      { deptCode: 'GAST', complaint: 'Burning epigastric discomfort & post-meal reflux for 10 days', icd10: 'K21.9', diag: 'Gastro-oesophageal reflux disease without oesophagitis', subj: 'Sour regurgitation after late dinners; relieved partially by antacids.', obj: 'Abdomen soft, mild epigastric tenderness, bowel sounds normal.', assess: 'Uncomplicated symptomatic GERD.', plan: 'Pantoprazole 40mg AC morning for 4 weeks, avoid late meals & caffeine, USG abdomen if refractory.', drug: 'Pantoprazole', generic: 'Pantoprazole Sodium', dose: 40, unit: 'mg', freq: 'OD AC', days: 28, sys: 120, dia: 78, hr: 72, spo2: 99, temp: 36.7 },
      { deptCode: 'NEUR', complaint: 'Throbbing unilateral headache with photophobia twice weekly', icd10: 'G43.909', diag: 'Migraine, unspecified, not intractable', subj: '4-hour episodes preceded by visual shimmering; relieved by rest in dark room.', obj: 'Cranial nerves intact, fundi normal, gait steady, no focal deficit.', assess: 'Episodic migraine without aura.', plan: 'Sumatriptan 50mg SOS at onset, trigger diary, sleep hygiene counselling.', drug: 'Sumatriptan', generic: 'Sumatriptan Succinate', dose: 50, unit: 'mg', freq: 'SOS', days: 15, sys: 118, dia: 76, hr: 70, spo2: 99, temp: 36.6 },
      { deptCode: 'PAED', complaint: 'Mild fever and dry cough for 2 days', icd10: 'J06.9', diag: 'Acute upper respiratory infection, unspecified', subj: 'Parent reports low-grade evening fever 100.4 F and nasal congestion; eating well.', obj: 'Throat mildly congested, tympanic membranes clear, bilateral air entry equal.', assess: 'Viral upper respiratory tract infection.', plan: 'Saline nasal drops, weight-adjusted paracetamol SOS, oral hydration.', drug: 'Paracetamol Syrup', generic: 'Acetaminophen', dose: 250, unit: 'mg', freq: 'SOS', days: 5, sys: 102, dia: 66, hr: 96, spo2: 99, temp: 37.6 },
      { deptCode: 'PULM', complaint: 'Nocturnal wheeze and dry cough after dust exposure', icd10: 'J45.909', diag: 'Unspecified asthma, uncomplicated', subj: 'Uses rescue inhaler twice weekly over the last month, especially early mornings.', obj: 'End-expiratory bilateral rhonchi, speaking full sentences comfortably.', assess: 'Mild persistent bronchial asthma.', plan: 'Budesonide-Formoterol inhaler BD, spacer technique verified, trigger avoidance.', drug: 'Budesonide Inhaler', generic: 'Budesonide + Formoterol', dose: 200, unit: 'mcg', freq: 'BD', days: 30, sys: 122, dia: 78, hr: 82, spo2: 97, temp: 36.8 },
      { deptCode: 'UROL', complaint: 'Intermittent right flank ache radiating to groin', icd10: 'N20.0', diag: 'Calculus of kidney', subj: 'Colicky pain waves lasting 20 minutes; mild dysuria without high fever.', obj: 'Mild right renal angle tenderness, abdomen otherwise soft.', assess: 'Suspected small non-obstructive right renal calculus.', plan: 'Oral hydration >2.5L/day, tamsulosin 0.4mg HS, KFT + USG KUB.', drug: 'Tamsulosin', generic: 'Tamsulosin Hydrochloride', dose: 0.4, unit: 'mg', freq: 'HS', days: 14, sys: 134, dia: 84, hr: 84, spo2: 99, temp: 36.9 },
      { deptCode: 'DERM', complaint: 'Itchy dry erythematous plaques over flexures', icd10: 'L20.9', diag: 'Atopic dermatitis, unspecified', subj: 'Seasonal flare-up with nocturnal pruritus.', obj: 'Dry flexural eczematous patches without secondary purulence.', assess: 'Mild atopic eczema flare.', plan: 'Bland ceramide emollient twice daily, mometasone cream thin layer OD for 7 days.', drug: 'Cetirizine', generic: 'Cetirizine Hydrochloride', dose: 10, unit: 'mg', freq: 'HS', days: 10, sys: 116, dia: 74, hr: 72, spo2: 99, temp: 36.6 },
      { deptCode: 'ENT', complaint: 'Nasal blockage, facial pressure & post-nasal drip for 5 days', icd10: 'J01.90', diag: 'Acute sinusitis, unspecified', subj: 'Frontal heaviness worse on bending forward.', obj: 'Turbinate oedema bilaterally, maxillary sinus tenderness.', assess: 'Acute rhinosinusitis.', plan: 'Fluticasone nasal spray, saline irrigation, steam inhalation.', drug: 'Fluticasone Nasal Spray', generic: 'Fluticasone Furoate', dose: 55, unit: 'mcg', freq: 'OD', days: 14, sys: 120, dia: 78, hr: 75, spo2: 99, temp: 37.0 },
      { deptCode: 'OPHT', complaint: 'Gradual glare while night driving over 6 months', icd10: 'H25.9', diag: 'Unspecified age-related cataract', subj: 'Blurring around oncoming headlights; reading vision preserved with glasses.', obj: 'Early nuclear sclerosis lens changes; IOP normal.', assess: 'Early senile cataract, conservative observation.', plan: 'Anti-glare lens tint, annual dilated fundus & refraction review.', drug: 'Carboxymethylcellulose Drops', generic: 'CMC 0.5%', dose: 1, unit: 'drop', freq: 'TDS', days: 30, sys: 126, dia: 80, hr: 74, spo2: 99, temp: 36.6 },
      { deptCode: 'OBGY', complaint: 'Routine second-trimester antenatal checkup', icd10: 'Z34.80', diag: 'Encounter for supervision of normal pregnancy', subj: 'Fetal movements perceived well; tolerating iron-folate supplement.', obj: 'BP 114/72 mmHg, fundal height consistent with gestation, no oedema.', assess: 'Normal progressing pregnancy.', plan: 'Continue iron, calcium, anomaly scan review next visit.', drug: 'Ferrous Ascorbate + Folic Acid', generic: 'Iron + Folic Acid', dose: 100, unit: 'mg', freq: 'OD', days: 30, sys: 114, dia: 72, hr: 80, spo2: 99, temp: 36.7 },
    ];

    const docByDeptCode = new Map();
    for (const d of allDoctorUsers) {
      if (d.dept_code && !docByDeptCode.has(d.dept_code)) {
        docByDeptCode.set(d.dept_code, d);
      }
    }

    const [[emrCntRow]] = await conn.query(
      `SELECT COUNT(*) AS cnt FROM ${DB}.encounters WHERE tenant_id = ?`,
      [String(tenantId)],
    );
    const seededEncounters = [];
    if (Number(emrCntRow.cnt) === 0) {
      for (let i = 1; i <= 40; i++) {
        const pt = allDemoPatients[(i - 1) % allDemoPatients.length];
        const caze = CLINICAL_CASES[(i - 1) % CLINICAL_CASES.length];
        const doc = docByDeptCode.get(caze.deptCode) || allDoctorUsers[0];
        const encUuid = uuidFromTag(`aarogya-enc-${i}`);
        const encBin = uuidToBin(encUuid);
        const ptBin = uuidToBin(pt.id);
        const docBin = longToUuidBuf(doc.id);
        const daysAgo = -Math.floor(((i - 1) * 29) / 39);
        const openedAt = istDateTimeOffset(daysAgo, 9 + (i % 8), (i * 7) % 55);
        const closedAt = i <= 36 ? istDateTimeOffset(daysAgo, 9 + (i % 8), ((i * 7) % 55) + 15 > 59 ? 58 : ((i * 7) % 55) + 15) : null;
        const encStatus = i <= 36 ? 'CLOSED' : 'IN_PROGRESS';
        const encType = i % 10 === 0 ? 'IPD' : 'OPD';
        const branchNum = Number(pt.branch_id) || mainBranch.id;

        await conn.query(
          `INSERT INTO ${DB}.encounters
            (id, attending_doctor_id, branch_id, chief_complaint, closed_at, closed_by, created_at, department_id, encounter_type, opened_at, patient_id, status, tenant_id, updated_at)
           VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)`,
          [
            encBin, docBin, String(branchNum), caze.complaint,
            closedAt, closedAt ? docBin : null, openedAt,
            String(doc.department_id), encType, openedAt, ptBin, encStatus, String(tenantId), closedAt || openedAt,
          ],
        );

        const vitalsBin = uuidToBin(uuidFromTag(`aarogya-vit-${i}`));
        await conn.query(
          `INSERT INTO ${DB}.vitals
            (id, blood_glucose_mg_dl, created_at, diastolic_bp, encounter_id, heart_rate_bpm, height_cm, is_critical, pain_score, patient_id, recorded_at, recorded_by, respiratory_rate, spo2_percent, systolic_bp, temperature_c, tenant_id, weight_kg)
           VALUES (?, ?, ?, ?, ?, ?, 166.5, 0, ?, ?, ?, ?, 16, ?, ?, ?, ?, ?)`,
          [
            vitalsBin, caze.glucose ?? (96 + (i % 24)), openedAt, caze.dia, encBin, caze.hr,
            (i % 4) + 1, ptBin, openedAt, docBin, caze.spo2, caze.sys, caze.temp, String(tenantId), 62 + (i % 18),
          ],
        );

        const noteBin = uuidToBin(uuidFromTag(`aarogya-note-${i}`));
        const groupBin = uuidToBin(uuidFromTag(`aarogya-notegroup-${i}`));
        await conn.query(
          `INSERT INTO ${DB}.clinical_notes
            (id, assessment, author_id, content, created_at, encounter_id, is_current, is_signed, note_group_id, note_type, objective, plan, signed_at, signed_by, subjective, tenant_id, version)
           VALUES (?, ?, ?, ?, ?, ?, 1, 1, ?, 'CONSULTATION', ?, ?, ?, ?, ?, ?, 1)`,
          [
            noteBin, caze.assess, docBin, `${caze.subj} ${caze.assess} Plan: ${caze.plan}`,
            openedAt, encBin, groupBin, caze.obj, caze.plan, openedAt, docBin, caze.subj, String(tenantId),
          ],
        );

        const diagBin = uuidToBin(uuidFromTag(`aarogya-diag-${i}`));
        await conn.query(
          `INSERT INTO ${DB}.diagnoses
            (id, created_at, description, diagnosed_at, diagnosed_by, diagnosis_type, encounter_id, icd10_code, is_primary, notes, patient_id, tenant_id)
           VALUES (?, ?, ?, ?, ?, 'CONFIRMED', ?, ?, 1, ?, ?, ?)`,
          [diagBin, openedAt, caze.diag, openedAt, docBin, encBin, caze.icd10, caze.plan, ptBin, String(tenantId)],
        );

        const medBin = uuidToBin(uuidFromTag(`aarogya-med-${i}`));
        await conn.query(
          `INSERT INTO ${DB}.medication_orders
            (id, created_at, dose, dose_unit, drug_name, duration_days, encounter_id, frequency, generic_name, instructions, ordered_at, ordered_by, patient_id, quantity, route, start_date, status, tenant_id, updated_at)
           VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, 'Take as directed after food unless specified', ?, ?, ?, ?, 'ORAL', ?, 'ACTIVE', ?, ?)`,
          [
            medBin, openedAt, caze.dose, caze.unit, caze.drug, caze.days, encBin, caze.freq,
            caze.generic, openedAt, docBin, ptBin, caze.days, openedAt, String(tenantId), openedAt,
          ],
        );

        seededEncounters.push({ i, encUuid, encBin, pt, doc, caze, openedAt, branchNum });
      }
    }

    const shadowEncRows = allDemoPatients.slice(0, 15).map((pt, idx) => ({
      id: idx + 1,
      patient_id: toNumericId(pt.id, pt.uhid),
    }));

    // ── Section 9: 15 Lab Orders + Results ─────────────────────────────────
    console.log('\n[9/13] Seeding lab test catalog, 15 lab orders & results...');
    const LAB_TESTS = [
      { code: 'CBC', name: 'Complete Blood Count (CBC)', category: 'HAEMATOLOGY', specimen: 'Whole Blood EDTA', range: 'Hb 12.0 - 17.5 g/dL', unit: 'g/dL', tat: 4, price: 350 },
      { code: 'LFT', name: 'Liver Function Test (LFT)', category: 'BIOCHEMISTRY', specimen: 'Serum', range: 'SGPT < 45 U/L', unit: 'U/L', tat: 6, price: 650 },
      { code: 'KFT', name: 'Kidney Function Test (KFT)', category: 'BIOCHEMISTRY', specimen: 'Serum', range: 'Creatinine 0.6 - 1.2 mg/dL', unit: 'mg/dL', tat: 6, price: 600 },
      { code: 'LIPID', name: 'Fasting Lipid Profile', category: 'BIOCHEMISTRY', specimen: 'Fasting Serum', range: 'LDL < 100 mg/dL', unit: 'mg/dL', tat: 8, price: 750 },
      { code: 'HBA1C', name: 'Glycated Haemoglobin (HbA1c)', category: 'BIOCHEMISTRY', specimen: 'Whole Blood EDTA', range: '< 5.7 %', unit: '%', tat: 8, price: 550 },
      { code: 'TSH', name: 'Thyroid Stimulating Hormone (TSH)', category: 'ENDOCRINOLOGY', specimen: 'Serum', range: '0.4 - 4.5 mIU/L', unit: 'mIU/L', tat: 6, price: 420 },
      { code: 'CRP', name: 'C-Reactive Protein (Quantitative)', category: 'IMMUNOLOGY', specimen: 'Serum', range: '< 5.0 mg/L', unit: 'mg/L', tat: 4, price: 480 },
      { code: 'URINE', name: 'Urine Routine & Microscopy', category: 'PATHOLOGY', specimen: 'Midstream Urine', range: '0 - 2 WBC/hpf', unit: '/hpf', tat: 3, price: 220 },
      { code: 'TROP-I', name: 'High-Sensitivity Troponin I', category: 'CARDIOLOGY', specimen: 'Heparin Plasma', range: '< 0.04 ng/mL', unit: 'ng/mL', tat: 1, price: 1200 },
      { code: 'VITD', name: '25-Hydroxy Vitamin D', category: 'ENDOCRINOLOGY', specimen: 'Serum', range: '30 - 100 ng/mL', unit: 'ng/mL', tat: 12, price: 950 },
    ];
    for (const lt of LAB_TESTS) {
      const [exists] = await conn.query(
        `SELECT id FROM ${DB}.lab_tests_master WHERE tenant_id = ? AND code = ? LIMIT 1`,
        [tenantId, lt.code],
      );
      if (!exists.length) {
        await conn.query(
          `INSERT INTO ${DB}.lab_tests_master (tenant_id, name, code, category, specimen_type, normal_range, unit, tat_hours, price, is_active)
           VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, 1)`,
          [tenantId, lt.name, lt.code, lt.category, lt.specimen, lt.range, lt.unit, lt.tat, lt.price],
        );
      }
    }
    const [tenantLabTests] = await conn.query(
      `SELECT id, code, name, specimen_type, normal_range, unit FROM ${DB}.lab_tests_master WHERE tenant_id = ? ORDER BY id`,
      [tenantId],
    );

    const [[labOrderCntRow]] = await conn.query(
      `SELECT COUNT(*) AS cnt FROM ${DB}.lab_orders WHERE tenant_id = ?`,
      [tenantId],
    );
    if (Number(labOrderCntRow.cnt) === 0 && shadowEncRows.length > 0) {
      const labTechId = staffUserMap.get('lab_aarogya')?.id || allDoctorUsers[0].id;
      const sampleResults = [
        { param: 'Haemoglobin', val: '13.6', unit: 'g/dL', range: '12.0 - 17.5', abn: 0 },
        { param: 'ALT (SGPT)', val: '62', unit: 'U/L', range: '7 - 45', abn: 1 },
        { param: 'Serum Creatinine', val: '0.94', unit: 'mg/dL', range: '0.6 - 1.2', abn: 0 },
        { param: 'LDL Cholesterol', val: '148', unit: 'mg/dL', range: '< 100', abn: 1 },
        { param: 'HbA1c (NGSP)', val: '7.4', unit: '%', range: '< 5.7', abn: 1 },
        { param: 'TSH Ultra-sensitive', val: '2.45', unit: 'mIU/L', range: '0.4 - 4.5', abn: 0 },
        { param: 'Quantitative CRP', val: '14.2', unit: 'mg/L', range: '< 5.0', abn: 1 },
        { param: 'Pus Cells', val: '1-2', unit: '/hpf', range: '0 - 2', abn: 0 },
        { param: 'Troponin-I', val: '0.01', unit: 'ng/mL', range: '< 0.04', abn: 0 },
        { param: 'Vitamin D Total', val: '18.5', unit: 'ng/mL', range: '30 - 100', abn: 1 },
        { param: 'WBC Total Count', val: '7800', unit: '/cumm', range: '4000 - 11000', abn: 0 },
      ];

      for (let i = 0; i < 15; i++) {
        const enc = shadowEncRows[i % shadowEncRows.length];
        const test = tenantLabTests[i % tenantLabTests.length];
        const docId = allDoctorUsers[i % allDoctorUsers.length].id;
        const status = i < 11 ? 'RELEASED' : i < 13 ? 'SAMPLE_COLLECTED' : 'ORDERED';
        const priority = i % 5 === 0 ? 'URGENT' : i % 7 === 0 ? 'STAT' : 'ROUTINE';
        const daysAgo = -(i % 14);
        const orderedAt = istDateTimeOffset(daysAgo, 10 + (i % 5), 15);
        const collectedAt = status === 'ORDERED' ? null : istDateTimeOffset(daysAgo, 11 + (i % 5), 25);
        const barcode = `ARG${String(tenantId)}${String(1001 + i)}`;

        const [insOrder] = await conn.query(
          `INSERT INTO ${DB}.lab_orders
            (uuid, encounter_id, patient_id, test_id, priority, status, ordered_by, ordered_at, collection_time, barcode, specimen, clinical_info, tenant_id)
           VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)`,
          [
            uuidFromTag(`aarogya-lab-${i}`), enc.id, enc.patient_id, test.id, priority, status,
            docId, orderedAt, collectedAt, barcode, test.specimen_type || 'Serum',
            `OPD workup for ${test.code}`, tenantId,
          ],
        );

        if (status === 'RELEASED') {
          const sr = sampleResults[i % sampleResults.length];
          await conn.query(
            `INSERT INTO ${DB}.lab_results
              (order_id, parameter_name, result_value, unit, normal_range, is_abnormal, is_critical, entered_by, entered_at, verified_by, verified_at, approved_by, approved_at, is_latest, released_at, released_by, tenant_id, version)
             VALUES (?, ?, ?, ?, ?, ?, 0, ?, ?, ?, ?, ?, ?, 1, ?, ?, ?, 1)`,
            [
              insOrder.insertId, sr.param, sr.val, sr.unit, sr.range, sr.abn,
              labTechId, collectedAt, labTechId, collectedAt, docId, collectedAt, collectedAt, docId, tenantId,
            ],
          );
        }
      }
    }

    // ── Section 10: 8 Radiology Orders + Reports (scoped tenant_id) ────────
    console.log('\n[10/13] Seeding 8 radiology orders & structured reports...');
    const [[radCntRow]] = await conn.query(
      `SELECT COUNT(*) AS cnt FROM ${DB}.radiology_orders WHERE tenant_id = ?`,
      [tenantId],
    );
    if (Number(radCntRow.cnt) === 0 && shadowEncRows.length > 0) {
      const radiologistId = staffUserMap.get('radiology_aarogya')?.id || allDoctorUsers[0].id;
      const RAD_CASES = [
        { modality: 'X_RAY', study: 'Chest Radiograph PA View', ind: 'Evaluate dry cough & lung fields', prio: 'ROUTINE', status: 'RELEASED', findings: 'Clear bilateral lung fields, sharp costophrenic angles, normal cardiothoracic ratio.', imp: 'Normal chest PA study.', rec: 'Correlate clinically.' },
        { modality: 'ECHO', study: '2D Transthoracic Echocardiogram', ind: 'Hypertension workup & LV function', prio: 'ROUTINE', status: 'RELEASED', findings: 'Normal LV chamber dimensions, LVEF 62%, no regional wall motion abnormality, trivial MR.', imp: 'Preserved biventricular systolic function.', rec: 'Continue antihypertensive follow-up.' },
        { modality: 'X_RAY', study: 'Both Knees AP Weight-Bearing & Lateral', ind: 'Chronic medial knee pain', prio: 'ROUTINE', status: 'SIGNED', findings: 'Mild medial tibiofemoral joint space narrowing bilaterally with tiny osteophytes.', imp: 'Early Kellgren-Lawrence Grade II bilateral knee osteoarthritis.', rec: 'Physiotherapy and weight-offloading advised.' },
        { modality: 'USG', study: 'Ultrasound Whole Abdomen & Pelvis', ind: 'Dyspepsia & RUQ fullness', prio: 'ROUTINE', status: 'RELEASED', findings: 'Liver mildly echogenic suggestive of Grade I fatty infiltration; gallbladder clear; kidneys normal.', imp: 'Grade I hepatic steatosis.', rec: 'Lifestyle & lipid panel correlation.' },
        { modality: 'MRI', study: 'MRI Brain Plain', ind: 'Episodic severe migraine', prio: 'URGENT', status: 'REPORTED', findings: 'Normal cortical sulci and ventricles; no acute infarct, bleed, or space-occupying lesion.', imp: 'Unremarkable plain MRI brain.', rec: 'Neurology outpatient correlation.' },
        { modality: 'USG', study: 'Ultrasound KUB', ind: 'Right flank colicky pain', prio: 'URGENT', status: 'ACQUIRED', findings: null, imp: null, rec: null },
        { modality: 'CT', study: 'CT KUB Low-Dose Non-Contrast', ind: 'Confirm renal calculus size', prio: 'STAT', status: 'SCHEDULED', findings: null, imp: null, rec: null },
        { modality: 'CT', study: 'HRCT Thorax', ind: 'Persistent nocturnal wheeze assessment', prio: 'ROUTINE', status: 'ORDERED', findings: null, imp: null, rec: null },
      ];
      for (let i = 0; i < RAD_CASES.length; i++) {
        const rc = RAD_CASES[i];
        const enc = shadowEncRows[(i * 2) % shadowEncRows.length];
        const orderedBy = allDoctorUsers[i % allDoctorUsers.length].id;
        const daysAgo = -(i % 10);
        const orderedAt = istDateTimeOffset(daysAgo, 10 + (i % 4), 20);
        const scheduledAt = rc.status === 'ORDERED' ? null : istDateTimeOffset(daysAgo, 12 + (i % 4), 0);
        const acquiredAt = ['ACQUIRED', 'REPORTED', 'SIGNED', 'RELEASED'].includes(rc.status) ? istDateTimeOffset(daysAgo, 12 + (i % 4), 30) : null;
        const acc = `RAD-ARG-${String(101 + i)}`;

        const [insRad] = await conn.query(
          `INSERT INTO ${DB}.radiology_orders
            (uuid, encounter_id, patient_id, modality, study_description, indication, priority, status, accession_number, scheduled_at, acquired_at, ordered_by, ordered_at, radiologist_id, tenant_id)
           VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)`,
          [
            uuidFromTag(`aarogya-rad-${i}`), enc.id, enc.patient_id, rc.modality, rc.study, rc.ind,
            rc.prio, rc.status, acc, scheduledAt, acquiredAt, orderedBy, orderedAt, radiologistId, tenantId,
          ],
        );

        if (rc.findings) {
          await conn.query(
            `INSERT INTO ${DB}.radiology_reports
              (order_id, findings, impression, recommendations, version, is_current, reported_by, reported_at, signed_by, signed_at)
             VALUES (?, ?, ?, ?, 1, 1, ?, ?, ?, ?)`,
            [
              insRad.insertId, rc.findings, rc.imp, rc.rec, radiologistId, acquiredAt,
              ['SIGNED', 'RELEASED'].includes(rc.status) ? radiologistId : null,
              ['SIGNED', 'RELEASED'].includes(rc.status) ? acquiredAt : null,
            ],
          );
        }
      }
    }

    // ── Section 11: 20 IPD Beds across Wards + 6 Occupied Active Admissions ─
    console.log(`\n[11/13] Seeding 20 IPD beds & 6 occupied admissions in ${DB}...`);
    const [[bedCntRow]] = await conn.query(
      `SELECT COUNT(*) AS cnt FROM ${DB}.beds WHERE tenant_id = ?`,
      [String(tenantId)],
    );
    if (Number(bedCntRow.cnt) === 0 && allDemoPatients.length >= 10) {
      await conn.query(`DELETE FROM ${DB}.admissions WHERE tenant_id = ?`, [String(tenantId)]);
      await conn.query(`DELETE FROM ${DB}.wards WHERE tenant_id = ?`, [String(tenantId)]);
      const WARDS = [
        { code: 'SLK-GEN', name: 'Salt Lake General Medical Ward', type: 'MEDICAL', floor: '2nd Floor', capacity: 6, bedType: 'GENERAL', rate: 2500, o2: 1, mon: 0, vent: 0, prefix: 'GM', occCount: 2 },
        { code: 'SLK-SUR', name: 'Surgical Recovery Ward', type: 'SURGICAL', floor: '3rd Floor', capacity: 6, bedType: 'SEMI_PRIVATE', rate: 4200, o2: 1, mon: 1, vent: 0, prefix: 'SR', occCount: 2 },
        { code: 'SLK-CRD', name: 'Cardiac Care & Step-Down', type: 'CARDIAC', floor: '4th Floor', capacity: 4, bedType: 'CCU', rate: 6800, o2: 1, mon: 1, vent: 0, prefix: 'CC', occCount: 1 },
        { code: 'SLK-ICU', name: 'Medical & Surgical ICU', type: 'ICU', floor: '4th Floor', capacity: 4, bedType: 'ICU', rate: 9500, o2: 1, mon: 1, vent: 1, prefix: 'IC', occCount: 1 },
      ];
      let admPatientIdx = 14;
      for (const w of WARDS) {
        const wardUuid = uuidFromTag(`aarogya-ward-${w.code}`);
        const wardBin = uuidToBin(wardUuid);
        const nowStr = istDateTimeOffset(-15, 9, 0);
        await conn.query(
          `INSERT INTO ${DB}.wards
            (id, branch_id, building, created_at, department_id, floor, is_active, name, nursing_station_phone, tenant_id, total_capacity, updated_at, ward_code, ward_type)
           VALUES (?, ?, 'Main Block', ?, ?, ?, 1, ?, '03300001299', ?, ?, ?, ?, ?)`,
          [wardBin, String(mainBranch.id), nowStr, String(deptByCode.get('GMED')?.id ?? ''), w.floor, w.name, String(tenantId), w.capacity, nowStr, w.code, w.type],
        );

        for (let b = 1; b <= w.capacity; b++) {
          const bedUuid = uuidFromTag(`aarogya-bed-${w.code}-${b}`);
          const bedBin = uuidToBin(bedUuid);
          const isOcc = b <= w.occCount;
          const isClean = !isOcc && w.code === 'SLK-SUR' && b === w.capacity;
          const bedStatus = isOcc ? 'OCCUPIED' : isClean ? 'BEING_CLEANED' : 'AVAILABLE';

          await conn.query(
            `INSERT INTO ${DB}.beds
              (id, bed_number, bed_type, branch_id, created_at, current_admission_id, current_patient_id, daily_rate, has_monitor, has_oxygen, has_ventilator, is_active, is_isolation, room_number, status, tenant_id, updated_at, version, ward_id)
             VALUES (?, ?, ?, ?, ?, NULL, NULL, ?, ?, ?, ?, 1, 0, ?, ?, ?, ?, 0, ?)`,
            [
              bedBin, `${w.prefix}-${String(b).padStart(2, '0')}`, w.bedType, String(mainBranch.id), nowStr,
              w.rate, w.mon, w.o2, w.vent, `R-${w.prefix}${b}`, bedStatus, String(tenantId), nowStr, wardBin,
            ],
          );

          if (isOcc) {
            const pt = allDemoPatients[admPatientIdx % allDemoPatients.length];
            admPatientIdx += 1;
            const doc = allDoctorUsers[admPatientIdx % allDoctorUsers.length];
            const admUuid = uuidFromTag(`aarogya-adm-${w.code}-${b}`);
            const curAdmBin = uuidToBin(admUuid);
            const curPtBin = uuidToBin(pt.id);
            const admDate = istDateTimeOffset(-(2 + (b % 4)), 14, 15);
            await conn.query(
              `INSERT INTO ${DB}.admissions
                (id, admission_number, admission_type, admitted_at, admitted_by, attending_doctor_id, branch_id, chief_complaint, created_at, patient_id, patient_uhid, provisional_diagnosis, status, tenant_id, updated_at, bed_id, ward_id)
               VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'ADMITTED', ?, ?, ?, ?)`,
              [
                curAdmBin, `ADM-${w.prefix}-2026-0${b}`, w.type === 'ICU' ? 'EMERGENCY' : 'ELECTIVE',
                admDate, String(adminLogin.user.id), longToUuidBuf(doc.id), String(mainBranch.id),
                `${w.name} inpatient monitoring`, admDate, curPtBin, pt.uhid,
                w.type === 'CARDIAC' ? 'Unstable angina observation' : w.type === 'ICU' ? 'Acute respiratory distress stabilization' : 'Post-procedure inpatient recovery',
                String(tenantId), admDate, bedBin, wardBin,
              ],
            );
            await conn.query(
              `UPDATE ${DB}.beds SET current_admission_id = ?, current_patient_id = ? WHERE id = ?`,
              [curAdmBin, curPtBin, bedBin],
            );
          }
        }
      }
    }

    // ── Section 11b: Operation Theatres + Pharmacy Locations/Drugs/Stock ───
    const [[otCntRow]] = await conn.query(
      `SELECT COUNT(*) AS cnt FROM ${DB}.operation_theatres WHERE tenant_id = ?`,
      [String(tenantId)],
    );
    if (Number(otCntRow.cnt) === 0) {
      const nowOt = istDateTimeOffset(-10, 9, 0);
      const OTS = [
        { code: 'OT-SLK-01', name: 'Modular Cardiac & Ortho OT 1', floor: '3rd Floor', specialty: 'CARDIAC_ORTHO', laminar: 1 },
        { code: 'OT-SLK-02', name: 'General & Laparoscopic OT 2', floor: '3rd Floor', specialty: 'GENERAL_SURGERY', laminar: 1 },
      ];
      for (const ot of OTS) {
        await conn.query(
          `INSERT INTO ${DB}.operation_theatres
            (id, branch_id, created_at, floor, has_laminar_flow, is_active, name, specialty, tenant_id, theatre_code, updated_at)
           VALUES (?, ?, ?, ?, ?, 1, ?, ?, ?, ?, ?)`,
          [uuidToBin(uuidFromTag(`aarogya-ot-${ot.code}`)), String(mainBranch.id), nowOt, ot.floor, ot.laminar, ot.name, ot.specialty, String(tenantId), ot.code, nowOt],
        );
      }
    }

    // Stock locations per branch
    const branchList = Array.from(branchByCode.values());
    for (const br of branchList) {
      const [[locCnt]] = await conn.query(
        `SELECT COUNT(*) AS cnt FROM ${DB}.stock_locations WHERE branch_id = ?`,
        [br.id],
      );
      if (Number(locCnt.cnt) === 0) {
        await conn.query(
          `INSERT INTO ${DB}.stock_locations (branch_id, name, type, is_active) VALUES (?, ?, ?, 1)`,
          [br.id, `${br.name} — Main Pharmacy`, br.id === mainBranch.id ? 'MAIN_PHARMACY' : 'WARD_PHARMACY'],
        );
      }
    }
    const [[mainPharmLoc]] = await conn.query(
      `SELECT id FROM ${DB}.stock_locations WHERE branch_id = ? AND is_active = 1 ORDER BY id ASC LIMIT 1`,
      [mainBranch.id],
    );

    const DEMO_DRUGS = [
      { code: 'AML-5', name: 'Amlodipine 5mg Tablet', generic: 'Amlodipine Besylate', brand: 'Amlovas 5', cat: 'Cardiovascular', form: 'Tablet', strength: '5mg', unit: 'Tab', sched: 'H', narcotic: 0, reorder: 50, qty: 240, expDays: 365, mrp: 4.5, cost: 2.1, batch: 'BATCH-AML-2601' },
      { code: 'MET-500', name: 'Metformin 500mg Tablet', generic: 'Metformin Hydrochloride', brand: 'Glycomet 500', cat: 'Endocrinology', form: 'Tablet', strength: '500mg', unit: 'Tab', sched: 'H', narcotic: 0, reorder: 60, qty: 300, expDays: 420, mrp: 3.2, cost: 1.4, batch: 'BATCH-MET-2602' },
      { code: 'PCM-500', name: 'Paracetamol 500mg Tablet', generic: 'Acetaminophen', brand: 'Dolo 500', cat: 'Analgesic', form: 'Tablet', strength: '500mg', unit: 'Tab', sched: 'OTC', narcotic: 0, reorder: 100, qty: 450, expDays: 540, mrp: 2.0, cost: 0.85, batch: 'BATCH-PCM-2603' },
      { code: 'PAN-40', name: 'Pantoprazole 40mg Tablet', generic: 'Pantoprazole Sodium', brand: 'Pan 40', cat: 'Gastroenterology', form: 'Tablet', strength: '40mg', unit: 'Tab', sched: 'H', narcotic: 0, reorder: 40, qty: 180, expDays: 300, mrp: 9.5, cost: 4.2, batch: 'BATCH-PAN-2604' },
      { code: 'ETO-60', name: 'Etoricoxib 60mg Tablet', generic: 'Etoricoxib', brand: 'Nucoxia 60', cat: 'Orthopaedics', form: 'Tablet', strength: '60mg', unit: 'Tab', sched: 'H', narcotic: 0, reorder: 30, qty: 15, expDays: 240, mrp: 14.0, cost: 6.5, batch: 'BATCH-ETO-2605' },
      { code: 'CET-10', name: 'Cetirizine 10mg Tablet', generic: 'Cetirizine Hydrochloride', brand: 'Cetzine', cat: 'Dermatology', form: 'Tablet', strength: '10mg', unit: 'Tab', sched: 'OTC', narcotic: 0, reorder: 40, qty: 140, expDays: 20, mrp: 2.8, cost: 1.1, batch: 'BATCH-CET-2606' },
      { code: 'BUD-200', name: 'Budesonide 200mcg Inhaler', generic: 'Budesonide + Formoterol', brand: 'Foracort 200', cat: 'Pulmonology', form: 'Inhaler', strength: '200mcg', unit: 'MDI', sched: 'H', narcotic: 0, reorder: 15, qty: 45, expDays: 320, mrp: 365.0, cost: 210.0, batch: 'BATCH-BUD-2607' },
      { code: 'TAM-04', name: 'Tamsulosin 0.4mg Capsule', generic: 'Tamsulosin Hydrochloride', brand: 'Urimax 0.4', cat: 'Urology', form: 'Capsule', strength: '0.4mg', unit: 'Cap', sched: 'H', narcotic: 0, reorder: 25, qty: 90, expDays: 280, mrp: 18.5, cost: 8.8, batch: 'BATCH-TAM-2608' },
    ];
    for (const d of DEMO_DRUGS) {
      await conn.query(
        `INSERT IGNORE INTO ${DB}.drug_master
          (tenant_id, name, generic_name, brand_name, drug_code, category, form, strength, unit, schedule, is_narcotic, reorder_level, is_active)
         VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 1)`,
        [tenantId, d.name, d.generic, d.brand, d.code, d.cat, d.form, d.strength, d.unit, d.sched, d.narcotic, d.reorder],
      );
      if (mainPharmLoc?.id) {
        const [[drugRow]] = await conn.query(
          `SELECT id FROM ${DB}.drug_master WHERE tenant_id = ? AND drug_code = ?`,
          [tenantId, d.code],
        );
        if (drugRow?.id) {
          const [[batchRow]] = await conn.query(
            `SELECT id FROM ${DB}.stock_items WHERE location_id = ? AND drug_id = ? AND batch_number = ?`,
            [mainPharmLoc.id, drugRow.id, d.batch],
          );
          if (!batchRow) {
            const expDate = istDateOffset(d.expDays);
            const recAt = istDateTimeOffset(-12, 11, 0);
            await conn.query(
              `INSERT INTO ${DB}.stock_items
                (location_id, drug_id, item_name, item_code, batch_number, expiry_date, quantity, mrp, cost_price, manufacturer, received_at)
               VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, 'Sun Pharma India', ?)`,
              [mainPharmLoc.id, drugRow.id, d.name, d.code, d.batch, expDate, d.qty, d.mrp, d.cost, recAt],
            );
          }
        }
      }
    }

    // ── Section 12: 14 Days HR Attendance Logs for 10 Staff ────────────────
    console.log('\n[12/13] Seeding 14 days attendance logs for 10 staff...');
    const [tenStaff] = await conn.query(
      `SELECT id, employee_code FROM ${DB}.staff_profiles WHERE tenant_id = ? AND is_active = 1 ORDER BY id LIMIT 10`,
      [tenantId],
    );
    const [[attCntRow]] = await conn.query(
      `SELECT COUNT(*) AS cnt FROM ${DB}.attendance_logs WHERE tenant_id = ?`,
      [tenantId],
    );
    if (Number(attCntRow.cnt) === 0 && tenStaff.length > 0) {
      for (let sIdx = 0; sIdx < tenStaff.length; sIdx++) {
        const sp = tenStaff[sIdx];
        const bioToken = `DEMO-FP-${tenantId}-${sp.id}`;
        await conn.query(
          `INSERT INTO ${DB}.staff_biometrics
            (tenant_id, staff_id, finger_index, biometric_token, template_hash, device_id, enrolled_by, enrolled_at, is_active)
           VALUES (?, ?, 'RIGHT_INDEX', ?, ?, 'GATE-SLK-01', ?, NOW(), 1)
           ON DUPLICATE KEY UPDATE is_active = 1`,
          [tenantId, sp.id, bioToken, crypto.createHash('sha256').update(bioToken).digest('hex'), adminLogin.user.id],
        );
        const [[bioRow]] = await conn.query(
          `SELECT id FROM ${DB}.staff_biometrics WHERE tenant_id = ? AND staff_id = ? LIMIT 1`,
          [tenantId, sp.id],
        );

        for (let d = -13; d <= 0; d++) {
          const attDate = istDateOffset(d);
          const checkInAt = `${attDate} 08:${String(48 + ((sIdx + Math.abs(d)) % 10)).padStart(2, '0')}:12`;
          await conn.query(
            `INSERT INTO ${DB}.attendance_logs
              (uuid, tenant_id, staff_id, biometric_id, employee_code, attendance_date, punch_type, punched_at, verification_method, finger_index, device_id, match_score, remarks)
             VALUES (?, ?, ?, ?, ?, ?, 'CHECK_IN', ?, 'FINGERPRINT_SCANNER', 'RIGHT_INDEX', 'GATE-SLK-01', 98.40, 'Demo morning shift check-in')`,
            [uuidFromTag(`aarogya-att-in-${sp.id}-${attDate}`), tenantId, sp.id, bioRow.id, sp.employee_code, attDate, checkInAt],
          );
          if (d < 0) {
            const checkOutAt = `${attDate} 17:${String(10 + ((sIdx * 3 + Math.abs(d)) % 35)).padStart(2, '0')}:40`;
            await conn.query(
              `INSERT INTO ${DB}.attendance_logs
                (uuid, tenant_id, staff_id, biometric_id, employee_code, attendance_date, punch_type, punched_at, verification_method, finger_index, device_id, match_score, remarks)
               VALUES (?, ?, ?, ?, ?, ?, 'CHECK_OUT', ?, 'FINGERPRINT_SCANNER', 'RIGHT_INDEX', 'GATE-SLK-01', 98.10, 'Demo evening shift check-out')`,
              [uuidFromTag(`aarogya-att-out-${sp.id}-${attDate}`), tenantId, sp.id, bioRow.id, sp.employee_code, attDate, checkOutAt],
            );
          }
        }
      }
    }

    // ── Section 13: 30-Day Billing & Historical OPD Queue Data ─────────────
    console.log('\n[13/13] Seeding 30-day billing invoices, payments & historical OPD queue metrics...');
    const tenantBin = longToUuidBuf(tenantId);
    const [[histTokenRow]] = await conn.query(
      `SELECT COUNT(*) AS cnt FROM ${DB}.queue_tokens WHERE tenant_id = ? AND queue_date < ?`,
      [String(tenantId), todayKolkata],
    );
    if (Number(histTokenRow.cnt) === 0 && allDemoPatients.length > 0 && allDoctorUsers.length > 0) {
      for (let d = 1; d <= 20; d++) {
        const qDate = istDateOffset(-d);
        const doc = allDoctorUsers[d % allDoctorUsers.length];
        const ptA = allDemoPatients[d % allDemoPatients.length];
        const ptB = allDemoPatients[(d + 5) % allDemoPatients.length];

        const [sessIns] = await conn.query(
          `INSERT INTO ${DB}.doctor_queue_sessions
            (tenant_id, doctor_id, queue_date, timing_id, label, start_time, end_time, max_tokens, avg_minutes, status, started_at, closed_at)
           VALUES (?, ?, ?, NULL, 'Morning OPD', '10:00:00', '14:00:00', 25, 10, 'CLOSED', ?, ?)`,
          [String(tenantId), doc.id, qDate, `${qDate} 10:00:00`, `${qDate} 14:00:00`],
        );

        const histStatuses = [
          { num: 1, pt: ptA, status: 'COMPLETED' },
          { num: 2, pt: ptB, status: d % 4 === 0 ? 'SKIPPED' : d % 5 === 0 ? 'CANCELLED' : 'COMPLETED' },
        ];
        for (const hs of histStatuses) {
          await conn.query(
            `INSERT INTO ${DB}.queue_tokens
              (tenant_id, branch_id, doctor_id, doctor_name, department_id, session_id, patient_id, patient_uhid, patient_name, queue_date, token_number, status, source, chief_complaint, issued_at, called_at, completed_at, issued_by, updated_by)
             VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'RECEPTION', 'OPD consultation', ?, ?, ?, 'reception_aarogya', 'reception_aarogya')`,
            [
              String(tenantId), String(doc.branch_id || mainBranch.id), doc.id, doc.full_name, doc.department_id,
              sessIns.insertId, hs.pt.id, hs.pt.uhid, `${hs.pt.first_name} ${hs.pt.last_name}`, qDate, hs.num,
              hs.status, `${qDate} 10:05:00`,
              hs.status === 'COMPLETED' ? `${qDate} 10:15:00` : null,
              hs.status === 'COMPLETED' ? `${qDate} 10:25:00` : null,
            ],
          );
        }
      }
    }

    const [[invCntRow]] = await conn.query(
      `SELECT COUNT(*) AS cnt FROM ${DB}.invoices WHERE tenant_id = ?`,
      [tenantBin],
    );
    if (Number(invCntRow.cnt) === 0) {
      const [emrRowsForBill] = await conn.query(
        `SELECT id, patient_id, branch_id, opened_at FROM ${DB}.encounters WHERE tenant_id = ? ORDER BY opened_at DESC LIMIT 35`,
        [String(tenantId)],
      );
      const adminUserBin = longToUuidBuf(adminLogin.user.id);
      const DEMO_TARIFFS = [
        { tag: 'opd', code: 'CONS-OPD', name: 'Specialist OPD Consultation', cat: 'CONSULTATION', price: 800.00 },
        { tag: 'diag', code: 'DIAG-PANEL', name: 'Diagnostic Lab & Imaging Panel', cat: 'LAB', price: 1850.00 },
        { tag: 'ipd', code: 'IPD-STAY', name: 'Inpatient Ward Package', cat: 'BED', price: 14500.00 },
      ];
      for (const tf of DEMO_TARIFFS) {
        const tfId = uuidToBin(uuidFromTag(`aarogya-tariff-${tf.tag}`));
        await conn.query(
          `INSERT IGNORE INTO ${DB}.tariffs
            (id, active, base_price, branch_id, category, created_at, currency, effective_from, payer_type, service_code, service_name, tax_percent, tenant_id, updated_at)
           VALUES (?, 1, ?, ?, ?, NOW(), 'INR', '2026-01-01', 'SELF_PAY', ?, ?, 0.00, ?, NOW())`,
          [tfId, tf.price, longToUuidBuf(mainBranch.id), tf.cat, tf.code, tf.name, tenantBin],
        );
      }

      const payMethods = ['UPI', 'CARD', 'CASH', 'INSURANCE_SETTLEMENT'];
      const invTypes = ['OPD', 'OPD', 'DIAGNOSTIC', 'OPD', 'IPD'];
      for (let i = 0; i < emrRowsForBill.length; i++) {
        const er = emrRowsForBill[i];
        const invUuid = uuidFromTag(`aarogya-inv-${i + 1}`);
        const invBin = uuidToBin(invUuid);
        const branchUuidBin = longToUuidBuf(Number(er.branch_id) || mainBranch.id);
        const gross = i % 5 === 4 ? 14500.00 : i % 5 === 2 ? 1850.00 : 800.00;
        const paid = i < 28 ? gross : i < 32 ? Math.round(gross * 0.5) : 0.00;
        const due = gross - paid;
        const status = due === 0 ? 'PAID' : paid > 0 ? 'PARTIALLY_PAID' : 'ISSUED';
        const payerType = i % 6 === 0 ? 'INSURANCE' : 'SELF_PAY';
        const invType = invTypes[i % invTypes.length];

        const chgBin = uuidToBin(uuidFromTag(`aarogya-chg-${i + 1}`));
        await conn.query(
          `INSERT INTO ${DB}.encounter_charges
            (id, billed, branch_id, category, created_at, discount_amount, discount_percent, encounter_id, invoice_id, net_amount, patient_id, posted_by, quantity, service_code, service_name, tax_amount, tenant_id, unit_price, updated_at)
           VALUES (?, 1, ?, ?, ?, 0.00, 0.00, ?, ?, ?, ?, ?, 1, ?, ?, 0.00, ?, ?, ?)`,
          [
            chgBin, branchUuidBin, invType === 'DIAGNOSTIC' ? 'LAB' : invType === 'IPD' ? 'BED' : 'CONSULTATION',
            er.opened_at, er.id, invBin, gross, er.patient_id, adminUserBin,
            invType === 'DIAGNOSTIC' ? 'DIAG-PANEL' : invType === 'IPD' ? 'IPD-STAY' : 'CONS-OPD',
            invType === 'DIAGNOSTIC' ? 'Diagnostic Lab & Imaging Panel' : invType === 'IPD' ? 'Inpatient Ward Package' : 'Specialist OPD Consultation',
            tenantBin, gross, er.opened_at,
          ],
        );

        await conn.query(
          `INSERT INTO ${DB}.invoices
            (id, balance_due, branch_id, clinical_closed, created_at, created_by, currency, discount_amount, encounter_id, financial_closed, gross_amount, invoice_number, invoice_type, issued_at, net_amount, paid_amount, patient_id, payer_type, status, tax_amount, tenant_id, updated_at)
           VALUES (?, ?, ?, 1, ?, ?, 'INR', 0.00, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 0.00, ?, ?)`,
          [
            invBin, due, branchUuidBin, er.opened_at, adminUserBin, er.id, due === 0 ? 1 : 0, gross,
            `ARG-INV-2026-${String(i + 1).padStart(4, '0')}`, invType, er.opened_at, gross, paid,
            er.patient_id, payerType, status, tenantBin, er.opened_at,
          ],
        );

        if (paid > 0) {
          const payBin = uuidToBin(uuidFromTag(`aarogya-pay-${i + 1}`));
          await conn.query(
            `INSERT INTO ${DB}.payments
              (id, amount, branch_id, created_at, idempotency_key, invoice_id, notes, patient_id, payment_method, reference_number, is_refund, received_by, status, tenant_id)
             VALUES (?, ?, ?, ?, ?, ?, 'Demo counter settlement', ?, ?, ?, 0, ?, 'COMPLETED', ?)`,
            [
              payBin, paid, branchUuidBin, er.opened_at, `seed-pay-${tenantId}-${i + 1}`, invBin,
              er.patient_id, payMethods[i % payMethods.length], `REF-${tenantId}-${202600 + i + 1}`,
              adminUserBin, tenantBin,
            ],
          );
        }
      }
    }

    const [[counts]] = await conn.query(
      `SELECT
        (SELECT COUNT(*) FROM ${DB}.branches WHERE tenant_id = ? AND is_active = 1) AS branches,
        (SELECT COUNT(*) FROM ${DB}.departments d JOIN ${DB}.branches b ON b.id = d.branch_id WHERE b.tenant_id = ? AND d.is_active = 1) AS departments,
        (SELECT COUNT(*) FROM ${DB}.users WHERE tenant_id = ? AND deleted_at IS NULL) AS totalUsers,
        (SELECT COUNT(*) FROM ${DB}.staff_profiles WHERE tenant_id = ? AND is_active = 1) AS staffProfiles,
        (SELECT COUNT(*) FROM ${DB}.doctor_opd_timings WHERE tenant_id = ? AND active = 1) AS opdTimings,
        (SELECT COUNT(*) FROM ${DB}.patients WHERE tenant_id = ?) AS patients,
        (SELECT COUNT(*) FROM ${DB}.doctor_queue_sessions WHERE tenant_id = ? AND queue_date = ?) AS todaySessions,
        (SELECT COUNT(*) FROM ${DB}.queue_tokens WHERE tenant_id = ? AND queue_date = ?) AS todayTokens,
        (SELECT COUNT(*) FROM ${DB}.encounters WHERE tenant_id = ?) AS encounters,
        (SELECT COUNT(*) FROM ${DB}.lab_orders WHERE tenant_id = ?) AS labOrders,
        (SELECT COUNT(*) FROM ${DB}.radiology_orders WHERE tenant_id = ?) AS radOrders,
        (SELECT COUNT(*) FROM ${DB}.beds WHERE tenant_id = ? AND is_active = 1) AS ipdBeds,
        (SELECT COUNT(*) FROM ${DB}.admissions WHERE tenant_id = ? AND status = 'ADMITTED') AS activeAdmissions,
        (SELECT COUNT(*) FROM ${DB}.attendance_logs WHERE tenant_id = ?) AS attendanceLogs,
        (SELECT COUNT(*) FROM ${DB}.invoices WHERE tenant_id = ?) AS invoices`,
      [
        tenantId, tenantId, tenantId, tenantId,
        String(tenantId), String(tenantId),
        String(tenantId), todayKolkata,
        String(tenantId), todayKolkata,
        String(tenantId), tenantId, tenantId,
        String(tenantId), String(tenantId),
        tenantId, tenantBin,
      ],
    );

    console.log('\n=== Demo Seed Complete (Steps 1–5) ===');
    console.log(`Tenant:      ${DEMO_HOSPITAL_NAME} (id=${tenantId}, slug=${DEMO_HOSPITAL_SLUG})`);
    console.log(`Branches:    ${counts.branches}`);
    console.log(`Departments: ${counts.departments}`);
    console.log(`Staff Users: ${counts.totalUsers} total (${counts.staffProfiles} profiles; doctors: +${createdDoctors}/${updatedDoctors}, role logins: +${createdStaff}/${updatedStaff})`);
    console.log(`OPD Timings: ${counts.opdTimings} rows (added this run=${timingsSaved})`);
    console.log(`Patients:    ${counts.patients} total (created this run=${createdPatients})`);
    console.log(`Today Queue: ${counts.todaySessions} sessions, ${counts.todayTokens} tokens (${queueSeedNote})`);
    console.log(`Clinical:    ${counts.encounters} encounters | ${counts.labOrders} lab orders | ${counts.radOrders} radiology orders`);
    console.log(`IPD & HR:    ${counts.ipdBeds} beds (${counts.activeAdmissions} occupied) | ${counts.attendanceLogs} attendance punches`);
    console.log(`Billing:     ${counts.invoices} invoices (last 30d)`);
    console.log(`Sample Patients (UHID / last-4): ${sampleUhids.slice(0, 5).map((p) => `${p.uhid}/${p.last4} (${p.name})`).join(', ')}`);
  } finally {
    await conn.end();
  }
}

main().catch((err) => {
  console.error('\n[seed:demo ERROR]', err.message || err);
  process.exit(1);
});
