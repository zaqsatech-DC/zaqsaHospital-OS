import { patientApi } from './api';

const UUID_RE = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

export function isUuid(v: string): boolean {
  return UUID_RE.test(v.trim());
}

/**
 * Deterministic numeric ID derived from a Patient UUID/UHID.
 * Matches api-gateway's toNumericPatientId() so manual counter bookings
 * and Public Portal online bookings resolve to the same patientId in
 * numeric-ID services (appointment, lab, radiology, pharmacy).
 */
export function toNumericId(uuid?: string, uhid?: string): number {
  if (uhid === 'MUM2026000001') return 1;
  const hex = String(uuid || '').replace(/-/g, '').slice(0, 8);
  const n = parseInt(hex || '1', 16);
  return (Number.isFinite(n) ? n % 900000000 : 1000) + 1000;
}

/**
 * Maps numeric auth branchId (e.g. 1) to deterministic UUID format expected by
 * UUID-keyed services (emr-service, billing-service, ipd-service).
 */
export function toBranchUuid(branchId?: number | string | null): string {
  const num = Number(branchId ?? 1);
  if (!Number.isFinite(num) || num <= 0) return '00000000-0000-0000-0000-000000000001';
  const tail = String(Math.floor(num)).padStart(12, '0').slice(-12);
  return `00000000-0000-0000-0000-${tail}`;
}

export function localToday(): string {
  const d = new Date();
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
}

export interface ResolvedPatientLite {
  id: string;
  uhid: string;
  firstName: string;
  lastName: string;
  numericId: number;
}

export async function resolvePatientByQuery(raw: string): Promise<ResolvedPatientLite> {
  const q = raw.trim();
  if (isUuid(q)) {
    const p = await patientApi.get(q);
    return {
      id: p.id,
      uhid: p.uhid,
      firstName: p.firstName,
      lastName: p.lastName,
      numericId: toNumericId(p.id, p.uhid),
    };
  }
  try {
    const p = await patientApi.getByUhid(q.toUpperCase());
    if (p?.id) {
      return {
        id: p.id,
        uhid: p.uhid,
        firstName: p.firstName,
        lastName: p.lastName,
        numericId: toNumericId(p.id, p.uhid),
      };
    }
  } catch {
    // Fallback to text/mobile search
  }
  const page = await patientApi.search(q, 0, 5);
  const first = page?.content?.[0];
  if (!first?.id) {
    throw new Error(`No patient found matching "${q}". Check UHID or register the patient first.`);
  }
  return {
    id: first.id,
    uhid: first.uhid,
    firstName: first.firstName,
    lastName: first.lastName,
    numericId: toNumericId(first.id, first.uhid),
  };
}
