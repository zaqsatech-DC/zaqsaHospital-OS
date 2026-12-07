import { useCallback } from 'react';
import { useLocation } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { publicApi } from '../lib/api';
import { getHospitalSlugFromSearch, withHospitalParam } from './publicUrl';

export interface PublicHospitalInfo {
  name: string;
  slug: string | null;
  contactEmail: string | null;
  contactPhone: string | null;
  address: string | null;
  queueMode?: boolean;
  queueOpeningMinutesBefore?: number;
  timezone?: string;
  isDemo?: boolean;
  demoIgnoreSessionHours?: boolean;
  tagline?: string | null;
  aboutText?: string | null;
  heroHeadline?: string | null;
  heroSubline?: string | null;
  heroImageUrl?: string | null;
  campusImageUrl?: string | null;
  logoUrl?: string | null;
  establishedYear?: number | null;
  facilities?: string[];
  emergencyPhone?: string | null;
  bookingPhone?: string | null;
  admissionPhone?: string | null;
}

export type PublicQueueSessionState = 'NOT_STARTED' | 'RUNNING' | 'PAUSED' | 'CLOSED';
export type PublicQueueTokenState = 'WAITING' | 'IN_CONSULTATION' | 'SKIPPED' | 'COMPLETED' | 'CANCELLED';

export interface PublicTimingEntry {
  id: number;
  departmentId: number | null;
  branchId: string | null;
  weekday: number;
  startTime: string;
  endTime: string;
  label: string | null;
  maxTokens: number | null;
  avgMinutes: number;
  active: boolean;
}

export interface PublicSessionStatus {
  id: number;
  timingId: number;
  label: string | null;
  startTime: string;
  endTime: string;
  maxTokens: number | null;
  status: PublicQueueSessionState;
  estimatedAvgMinutes: number;
  nowInChamberToken: string | null;
  nextToken: string | null;
  getReadyToken: string | null;
  waitingCount: number;
  completedCount: number;
  sessionEndedWithWaitingCount: number;
  canIssueToken: boolean;
  issueBlockedReason: string | null;
}

export interface PublicDoctorQueueStatusResponse {
  doctor: PublicDoctor;
  openingMinutesBefore: number;
  doctorId: number;
  date: string;
  timezone: string;
  weeklyTimings: PublicTimingEntry[];
  sessions: PublicSessionStatus[];
}

export interface PublicDisplayResponse {
  hospital: {
    name: string;
    slug: string | null;
  };
  doctor: {
    id: number;
    fullName: string;
    departmentName: string | null;
    branchName: string | null;
    designation: string | null;
  };
  date: string;
  timezone: string;
  sessions: PublicSessionStatus[];
}

export interface PublicIssuedTokenReceipt {
  isNewPatient: boolean;
  patient: {
    uhid: string;
    firstName: string;
  };
  token: {
    id: number;
    formattedToken: string;
    tokenNumber: number;
    doctorId: number;
    doctorName: string;
    departmentName?: string | null;
    branchName?: string | null;
    sessionId: number;
    sessionLabel?: string | null;
    sessionStartTime?: string | null;
    sessionEndTime?: string | null;
    queueDate: string;
    status: PublicQueueTokenState;
  };
}

export interface PublicTrackedToken {
  tokenId: number;
  tokenNumber: number;
  formattedToken: string;
  doctorId: number;
  doctorName: string;
  departmentId: number | null;
  departmentName?: string | null;
  branchName?: string | null;
  sessionId: number;
  sessionLabel: string | null;
  sessionStartTime: string | null;
  sessionEndTime: string | null;
  queueDate: string;
  status: PublicQueueTokenState;
  sessionStatus: PublicQueueSessionState | null;
  nowInChamberToken: string | null;
  nextToken: string | null;
  getReadyToken: string | null;
  patientsAhead: number;
  estimatedWaitMinutes: number;
  estimatedAvgMinutes: number;
  canCancel: boolean;
}

export interface PublicTrackResponse {
  uhid: string;
  timezone: string;
  tokens: PublicTrackedToken[];
}

export interface PublicBranch {
  id: number;
  name: string;
  code: string;
  address: string | null;
  city: string | null;
  state: string | null;
  pincode: string | null;
  phone: string | null;
  email: string | null;
  area?: string | null;
  imageUrl?: string | null;
  bedCapacity: number | null;
}

export interface PublicHospitalStats {
  totalBeds: number | null;
  branchCount: number | null;
  departmentCount: number | null;
  doctorCount: number | null;
}

export interface PublicHospitalResponse {
  hospital: PublicHospitalInfo;
  branches: PublicBranch[];
  stats: PublicHospitalStats;
}

export interface PublicDepartment {
  id: number;
  branchId: number;
  branchName: string | null;
  name: string;
  code: string;
  type: string;
  summary?: string | null;
  description?: string | null;
  iconKey?: string | null;
  doctorCount?: number;
}

export interface PublicDoctor {
  id: number;
  fullName: string;
  branchId: number | null;
  branchName: string | null;
  departmentId: number;
  departmentName: string | null;
  departmentCode: string | null;
  departmentType: string | null;
  designation: string | null;
  specialization: string | null;
  qualification: string | null;
  experienceYears?: number | null;
  clinicalFocus?: string | null;
  languagesSpoken?: string | null;
  photoUrl?: string | null;
  branch?: PublicBranch | null;
}

export interface PublicSlot {
  id: number;
  doctorId: number;
  departmentId: number;
  slotDate: string;
  startTime: string;
  endTime: string;
  availableCapacity: number;
  maxCapacity: number;
  slotType: string;
}

export function useHospitalSlug(): string | null {
  const location = useLocation();
  return getHospitalSlugFromSearch(location.search);
}

export function usePublicHref(): (to: string) => string {
  const slug = useHospitalSlug();
  return useCallback((to: string) => withHospitalParam(to, slug), [slug]);
}

export function usePublicHospital() {
  const slug = useHospitalSlug() ?? 'default';
  return useQuery<PublicHospitalResponse>({
    queryKey: ['public-hospital', slug],
    queryFn: () => publicApi.getHospital(),
  });
}

export function usePublicDepartments(branchId?: number) {
  const slug = useHospitalSlug() ?? 'default';
  return useQuery<PublicDepartment[]>({
    queryKey: ['public-departments', slug, branchId ?? 'all'],
    queryFn: () => publicApi.getDepartments(branchId),
  });
}

export function usePublicDoctors(params?: { branchId?: number; departmentId?: number; q?: string }) {
  const slug = useHospitalSlug() ?? 'default';
  return useQuery<PublicDoctor[]>({
    queryKey: ['public-doctors', slug, params ?? {}],
    queryFn: () => publicApi.getDoctors(params),
  });
}

export function usePublicDoctor(id?: number) {
  const slug = useHospitalSlug() ?? 'default';
  return useQuery<PublicDoctor>({
    queryKey: ['public-doctor', slug, id],
    queryFn: () => publicApi.getDoctor(id!),
    enabled: Boolean(id && id > 0),
  });
}

export function usePublicDoctorQueueStatus(doctorId?: number, enabled = true) {
  const slug = useHospitalSlug() ?? 'default';
  return useQuery<PublicDoctorQueueStatusResponse>({
    queryKey: ['public-doctor-queue-status', slug, doctorId],
    queryFn: () => publicApi.getDoctorQueueStatus(doctorId!),
    enabled: Boolean(enabled && doctorId && doctorId > 0),
    refetchInterval: 5000,
  });
}

export function usePublicDoctorDisplay(doctorId?: number) {
  const slug = useHospitalSlug() ?? 'default';
  return useQuery<PublicDisplayResponse>({
    queryKey: ['public-doctor-display', slug, doctorId],
    queryFn: () => publicApi.getDoctorDisplay(doctorId!),
    enabled: Boolean(doctorId && doctorId > 0),
    refetchInterval: 5000,
  });
}
