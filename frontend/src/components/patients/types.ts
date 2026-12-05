export type AgeUnit = 'YEARS' | 'MONTHS' | 'WEEKS' | 'DAYS';
export type AllergyStatus = 'UNKNOWN' | 'NONE_KNOWN' | 'KNOWN';
export type AddressMode = 'OPTIONAL' | 'CITY_ONLY' | 'REQUIRED';

export interface AllergyRow {
  id: string;
  patientId?: string;
  allergenType: string;
  allergenName: string;
  severity: string;
  reaction?: string;
  verificationStatus?: string;
  active?: boolean;
}

export interface ConsentRow {
  id: string;
  patientId?: string;
  consentType: string;
  status: 'GRANTED' | 'REVOKED' | 'EXPIRED' | 'PENDING' | string;
  purpose?: string;
  policyVersion?: string;
  grantedAt?: string;
  expiresAt?: string;
  revokedAt?: string;
  revocationReason?: string;
  signedBy?: string;
  witnessName?: string;
}

export interface DocumentRow {
  id: string;
  patientId?: string;
  documentType: string;
  title: string;
  fileName: string;
  contentType: string;
  fileSize: number;
  uploadedBy?: string;
  notes?: string;
  active: boolean;
  createdAt?: string;
}

export interface PatientRow {
  id: string;
  uhid: string;
  branchId?: string;
  temporaryEmergency?: boolean;
  temporaryIdentifier?: string;
  firstName: string;
  middleName?: string;
  lastName: string;
  dateOfBirth?: string;
  ageEstimated?: boolean;
  estimatedAge?: number;
  estimatedAgeUnit?: AgeUnit;
  gender: 'MALE' | 'FEMALE' | 'OTHER' | 'UNKNOWN' | string;
  bloodGroup?: string;
  bloodGroupVerified?: boolean;
  bloodGroupVerifiedBy?: string;
  bloodGroupVerifiedAt?: string;
  allergyStatus?: AllergyStatus;
  phone?: string;
  phoneUnavailable?: boolean;
  phoneUnavailableReason?: string;
  alternatePhone?: string;
  email?: string;
  addressLine1?: string;
  addressLine2?: string;
  city?: string;
  state?: string;
  postalCode?: string;
  country?: string;
  preferredLanguage?: string;
  nationalIdType?: string;
  nationalIdNumber?: string;
  abhaNumber?: string;
  abhaAddress?: string;
  abhaVerified?: boolean;
  guardianName?: string;
  guardianRelation?: string;
  guardianPhone?: string;
  emergencyContactName?: string;
  emergencyContactPhone?: string;
  emergencyContactRelation?: string;
  insuranceProvider?: string;
  insurancePolicyNumber?: string;
  insuranceGroupNumber?: string;
  insuranceValidUntil?: string;
  photoUrl?: string;
  vip?: boolean;
  status: string;
  mergedIntoPatientId?: string;
  allergies?: AllergyRow[];
  consents?: ConsentRow[];
  documents?: DocumentRow[];
}

export interface RegistrationConfig {
  allowEstimatedAge: boolean;
  defaultAgeUnit: AgeUnit;
  addressMode: AddressMode;
  defaultCountry: string;
  supportedLanguages: string[];
  defaultLanguage: string;
  requirePhotoConsent: boolean;
}

export interface DuplicateGroup {
  matchReason: string;
  candidates: PatientRow[];
}

export interface MergeResponse {
  auditId: string;
  sourcePatientId: string;
  sourceUhid: string;
  targetPatientId: string;
  targetUhid: string;
  transferredAllergies: number;
  transferredConsents: number;
  transferredDocuments: number;
  mergedAt: string;
  targetPatient: PatientRow;
}

export interface EncounterRow {
  id: string;
  encounterType: string;
  status: string;
  chiefComplaint?: string;
  createdAt?: string;
}

export function formatPatientName(p: Pick<PatientRow, 'firstName' | 'middleName' | 'lastName' | 'temporaryEmergency' | 'temporaryIdentifier'>): string {
  const full = [p.firstName, p.middleName, p.lastName].filter(Boolean).join(' ').trim();
  if (full) return full;
  return p.temporaryIdentifier ? `Emergency (${p.temporaryIdentifier})` : 'Unknown Patient';
}

export function formatDobOrAge(p: Pick<PatientRow, 'dateOfBirth' | 'ageEstimated' | 'estimatedAge' | 'estimatedAgeUnit'>): string {
  if (p.dateOfBirth && !p.ageEstimated) {
    return `DOB ${p.dateOfBirth}`;
  }
  if (p.estimatedAge != null) {
    return `~${p.estimatedAge} ${(p.estimatedAgeUnit || 'YEARS').toLowerCase()} (Est.)`;
  }
  if (p.dateOfBirth) {
    return `DOB ${p.dateOfBirth} (Est.)`;
  }
  return 'Age unknown';
}

export function formatBytes(bytes?: number): string {
  if (!bytes || bytes <= 0) return '0 B';
  if (bytes < 1024) return `${bytes} B`;
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`;
  return `${(bytes / (1024 * 1024)).toFixed(1)} MB`;
}

export function formatAllergyStatusLabel(status?: AllergyStatus): string {
  if (status === 'KNOWN') return 'Known allergies';
  if (status === 'NONE_KNOWN') return 'None known (NKDA)';
  return 'Unknown / Not assessed';
}
