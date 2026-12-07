import type { PublicQueueSessionState, PublicQueueTokenState } from '../../public/usePublicData';

export const WEEKDAY_NAMES: Record<number, string> = {
  1: 'Monday',
  2: 'Tuesday',
  3: 'Wednesday',
  4: 'Thursday',
  5: 'Friday',
  6: 'Saturday',
  7: 'Sunday',
};

export function formatTimeShort(t?: string | null): string {
  return t ? String(t).slice(0, 5) : '—';
}

export function publicSessionStatusMeta(status?: PublicQueueSessionState | null): {
  label: string;
  chipClass: 'ok' | 'warn' | 'bad' | 'info';
} {
  switch (status) {
    case 'RUNNING':
      return { label: 'Running', chipClass: 'ok' };
    case 'PAUSED':
      return { label: 'Doctor is on a short break', chipClass: 'warn' };
    case 'CLOSED':
      return { label: 'Queue closed', chipClass: 'bad' };
    case 'NOT_STARTED':
    default:
      return { label: 'Queue not started yet', chipClass: 'info' };
  }
}

export function publicTokenStatusMeta(status?: PublicQueueTokenState | null): {
  label: string;
  chipClass: 'ok' | 'warn' | 'bad' | 'info';
} {
  switch (status) {
    case 'IN_CONSULTATION':
      return { label: 'Now in Chamber', chipClass: 'ok' };
    case 'WAITING':
      return { label: 'Waiting', chipClass: 'info' };
    case 'SKIPPED':
      return { label: 'Skipped (please check with desk)', chipClass: 'warn' };
    case 'COMPLETED':
      return { label: 'Completed', chipClass: 'ok' };
    case 'CANCELLED':
    default:
      return { label: 'Cancelled', chipClass: 'bad' };
  }
}
