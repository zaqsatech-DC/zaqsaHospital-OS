export type QueueSessionStatus = 'NOT_STARTED' | 'RUNNING' | 'PAUSED' | 'CLOSED';
export type QueueTokenStatus = 'WAITING' | 'IN_CONSULTATION' | 'COMPLETED' | 'SKIPPED' | 'CANCELLED';
export type QueueTokenSource = 'RECEPTION' | 'SELF';

export interface TimingEntry {
  id?: number;
  departmentId?: number | null;
  branchId?: string | null;
  weekday: number;
  startTime: string;
  endTime: string;
  label?: string | null;
  maxTokens?: number | null;
  avgMinutes: number;
  active: boolean;
}

export interface SaveTimingsResponse {
  doctorId: number;
  timings: TimingEntry[];
  warnings: string[];
}

export interface QueueTokenItem {
  id: number;
  tenantId: string;
  branchId: string;
  doctorId: number;
  doctorName?: string | null;
  departmentId?: number | null;
  sessionId: number;
  sessionLabel?: string | null;
  sessionStartTime?: string | null;
  sessionEndTime?: string | null;
  patientId: string;
  patientUhid: string;
  patientName?: string | null;
  queueDate: string;
  tokenNumber: number;
  formattedToken: string;
  status: QueueTokenStatus;
  source: QueueTokenSource;
  chiefComplaint?: string | null;
  issuedAt?: string | null;
  calledAt?: string | null;
  completedAt?: string | null;
  waitMinutes?: number | null;
}

export interface SessionQueueView {
  id: number;
  timingId?: number | null;
  label?: string | null;
  startTime: string;
  endTime: string;
  maxTokens?: number | null;
  avgMinutes: number;
  status: QueueSessionStatus;
  startedAt?: string | null;
  closedAt?: string | null;
  estimatedAvgMinutes: number;
  sessionEndedWithWaitingCount: number;
  nowInChamber?: QueueTokenItem | null;
  next?: QueueTokenItem | null;
  getReady?: QueueTokenItem | null;
  waiting: QueueTokenItem[];
  skipped: QueueTokenItem[];
  completedCount: number;
  cancelledCount: number;
}

export interface DoctorTodayQueueResponse {
  doctorId: number;
  date: string;
  timezone: string;
  sessions: SessionQueueView[];
}

export interface TodayQueueSummary {
  date: string;
  timezone: string;
  total: number;
  waiting: number;
  inConsultation: number;
  completed: number;
  skipped: number;
  cancelled: number;
}

export function extractApiError(e: unknown, fallback: string): string {
  const ex = e as {
    message?: string;
    response?: { data?: { detail?: string; error?: string; message?: string } };
  };
  return (
    ex?.response?.data?.detail ??
    ex?.response?.data?.error ??
    ex?.response?.data?.message ??
    ex?.message ??
    fallback
  );
}
