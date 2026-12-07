import React, { useEffect, useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { hrApi } from '../lib/api';
import { useAuth } from '../contexts/AuthContext';
import { canManageBiometrics } from '../lib/roles';
import { ServiceOfflineBanner } from '../components/ServiceOfflineBanner';
import { Fingerprint, Clock, ShieldCheck, Plus, Trash2 } from 'lucide-react';

type HrTab = 'staff' | 'attendance' | 'payroll';

interface StaffRow {
  id: number;
  employeeCode?: string;
  designation?: string;
  employmentType?: string;
  departmentId?: number;
  active?: boolean;
  isActive?: boolean;
  credentialVerified?: boolean;
}

interface PayrollRow {
  id: number;
  periodMonth: number;
  periodYear: number;
  status: string;
  totalGross?: number;
  totalNet?: number;
}

interface AttendanceSummaryRow {
  staffId: number;
  userId: number;
  employeeCode: string;
  designation?: string;
  employmentType?: string;
  fingerprintEnrolled: boolean;
  enrolledFingers: string[];
  primaryBiometricToken?: string;
  attendanceStatus: 'PRESENT' | 'CHECKED_OUT' | 'ON_BREAK' | 'NOT_PUNCHED' | string;
  firstCheckIn?: string;
  lastCheckOut?: string;
  lastPunchAt?: string;
  lastPunchType?: string;
  totalPunches: number;
  workedMinutes: number;
}

interface AttendanceLogRow {
  id: number;
  uuid: string;
  staffId: number;
  employeeCode: string;
  designation?: string;
  attendanceDate: string;
  punchType: 'CHECK_IN' | 'CHECK_OUT' | 'BREAK_OUT' | 'BREAK_IN' | string;
  punchedAt: string;
  verificationMethod: string;
  fingerIndex?: string;
  deviceId?: string;
  matchScore?: number;
  remarks?: string;
}

interface BiometricTemplateRow {
  id: number;
  staffId: number;
  employeeCode?: string;
  designation?: string;
  fingerIndex: string;
  biometricToken: string;
  deviceId?: string;
  enrolledAt: string;
  isActive: boolean;
}

const FINGERS = [
  'RIGHT_INDEX',
  'RIGHT_THUMB',
  'RIGHT_MIDDLE',
  'LEFT_INDEX',
  'LEFT_THUMB',
  'LEFT_MIDDLE',
  'OTHER',
] as const;

function localDateIso(): string {
  const d = new Date();
  const y = d.getFullYear();
  const m = String(d.getMonth() + 1).padStart(2, '0');
  const day = String(d.getDate()).padStart(2, '0');
  return `${y}-${m}-${day}`;
}

function formatTime(iso?: string): string {
  if (!iso) return '—';
  const d = new Date(iso);
  if (Number.isNaN(d.getTime())) return iso;
  return d.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit', second: '2-digit', hour12: false });
}

function formatDuration(mins?: number): string {
  if (!mins || mins <= 0) return '0m';
  const h = Math.floor(mins / 60);
  const m = mins % 60;
  return h > 0 ? `${h}h ${String(m).padStart(2, '0')}m` : `${m}m`;
}

function bufferToBase64Url(buf: ArrayBuffer): string {
  const bytes = new Uint8Array(buf);
  let str = '';
  for (let i = 0; i < bytes.length; i++) str += String.fromCharCode(bytes[i]);
  return btoa(str).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
}

export default function HrPage({ initialTab = 'staff' }: { initialTab?: HrTab }) {
  const { user } = useAuth();
  const canManageHr = canManageBiometrics(user?.roles);
  const qc = useQueryClient();
  const [tab, setTab] = useState<HrTab>(canManageHr ? initialTab : 'attendance');
  const [msg, setMsg] = useState('');
  const [err, setErr] = useState('');
  const [clock, setClock] = useState(() => new Date());
  const todayIso = localDateIso();
  const [attDate, setAttDate] = useState(() => localDateIso());

  useEffect(() => {
    setTab(canManageHr ? initialTab : 'attendance');
  }, [initialTab, canManageHr]);

  useEffect(() => {
    if (tab !== 'attendance') return;
    const timer = setInterval(() => setClock(new Date()), 1000);
    return () => clearInterval(timer);
  }, [tab]);

  const [staffForm, setStaffForm] = useState({
    userId: '1',
    employeeCode: '',
    designation: '',
    departmentId: '1',
    employmentType: 'FULL_TIME',
    joinDate: localDateIso(),
    specialization: '',
  });

  const [enrollForm, setEnrollForm] = useState({
    staffId: '',
    fingerIndex: 'RIGHT_INDEX',
    deviceId: 'KIOSK-MAIN-01',
  });

  const [punchForm, setPunchForm] = useState({
    staffId: '',
    biometricToken: '',
    punchType: 'AUTO',
    deviceId: 'KIOSK-MAIN-01',
    remarks: '',
  });

  const { data: staff = [], isLoading: loadingStaff, error: staffErr } = useQuery<StaffRow[]>({
    queryKey: ['hr-staff'],
    queryFn: () => hrApi.listStaff(false),
    enabled: canManageHr,
    retry: false,
  });

  const { data: runs = [], isLoading: loadingRuns, error: runsErr } = useQuery<PayrollRow[]>({
    queryKey: ['hr-payroll-runs'],
    queryFn: () => hrApi.listPayrollRuns(),
    enabled: tab === 'payroll',
    retry: false,
  });

  const { data: summary = [], isLoading: loadingSummary, error: summaryErr } = useQuery<AttendanceSummaryRow[]>({
    queryKey: ['hr-att-summary', attDate],
    queryFn: () => hrApi.listAttendanceSummary(attDate),
    enabled: tab === 'attendance',
    retry: false,
  });

  const { data: logs = [], isLoading: loadingLogs } = useQuery<AttendanceLogRow[]>({
    queryKey: ['hr-att-logs', attDate],
    queryFn: () => hrApi.listAttendanceLogs(attDate),
    enabled: tab === 'attendance',
    retry: false,
  });

  const { data: templates = [] } = useQuery<BiometricTemplateRow[]>({
    queryKey: ['hr-att-templates'],
    queryFn: () => hrApi.listBiometrics(),
    enabled: tab === 'attendance',
    retry: false,
  });

  useEffect(() => {
    if (summary.length > 0) {
      if (!enrollForm.staffId) {
        const unenrolled = summary.find((s) => !s.fingerprintEnrolled) ?? summary[0];
        setEnrollForm((prev) => ({ ...prev, staffId: String(unenrolled.staffId) }));
      }
      if (!punchForm.staffId) {
        const enrolled = summary.find((s) => s.fingerprintEnrolled) ?? summary[0];
        setPunchForm((prev) => ({ ...prev, staffId: String(enrolled.staffId) }));
      }
    }
  }, [summary]);

  const onboardMut = useMutation({
    mutationFn: (e: React.FormEvent) => {
      e.preventDefault();
      return hrApi.onboardStaff({
        userId: Number(staffForm.userId),
        employeeCode: staffForm.employeeCode.trim().toUpperCase(),
        designation: staffForm.designation || undefined,
        departmentId: Number(staffForm.departmentId) || undefined,
        employmentType: staffForm.employmentType,
        joinDate: staffForm.joinDate,
        specialization: staffForm.specialization || undefined,
      });
    },
    onSuccess: (created: StaffRow) => {
      setErr('');
      setMsg(`Onboarded staff ${created.employeeCode ?? 'OK'}.`);
      setStaffForm({ ...staffForm, employeeCode: '', designation: '', specialization: '' });
      qc.invalidateQueries({ queryKey: ['hr-staff'] });
      qc.invalidateQueries({ queryKey: ['hr-att-summary'] });
    },
    onError: (e: unknown) => {
      const ex = e as { response?: { data?: { message?: string; detail?: string; error?: string } } };
      setErr(ex?.response?.data?.message ?? ex?.response?.data?.detail ?? ex?.response?.data?.error ?? 'Staff onboarding failed');
      setMsg('');
    },
  });

  const enrollMut = useMutation({
    mutationFn: async (opts: { useWebAuthn?: boolean }) => {
      const staffIdNum = Number(enrollForm.staffId);
      const staffRow = summary.find((s) => s.staffId === staffIdNum) ?? staff.find((s) => s.id === staffIdNum);
      let biometricToken: string | undefined;
      if (opts.useWebAuthn) {
        if (!window.PublicKeyCredential || !navigator.credentials?.create) {
          throw new Error('Platform WebAuthn biometric sensor is not supported on this browser/context');
        }
        const challenge = crypto.getRandomValues(new Uint8Array(32));
        const userBytes = new TextEncoder().encode(String(staffIdNum));
        const cred = (await navigator.credentials.create({
          publicKey: {
            challenge,
            rp: { name: 'ZAQSA Hospital OS Biometric' },
            user: {
              id: userBytes,
              name: staffRow?.employeeCode ?? `EMP-${staffIdNum}`,
              displayName: staffRow?.designation ?? staffRow?.employeeCode ?? `Employee #${staffIdNum}`,
            },
            pubKeyCredParams: [
              { alg: -7, type: 'public-key' },
              { alg: -257, type: 'public-key' },
            ],
            authenticatorSelection: { authenticatorAttachment: 'platform', userVerification: 'required' },
            timeout: 30_000,
          },
        })) as PublicKeyCredential | null;
        if (!cred) throw new Error('Biometric enrollment cancelled');
        biometricToken = `WA-${bufferToBase64Url(cred.rawId).slice(0, 64)}`;
      }
      return hrApi.enrollBiometric({
        staffId: staffIdNum,
        fingerIndex: enrollForm.fingerIndex,
        biometricToken,
        deviceId: enrollForm.deviceId.trim() || 'KIOSK-MAIN-01',
      });
    },
    onSuccess: (created: BiometricTemplateRow) => {
      setErr('');
      setMsg(`Enrolled ${created.fingerIndex} fingerprint for ${created.employeeCode} (Token: ${created.biometricToken}).`);
      setPunchForm((prev) => ({ ...prev, staffId: String(created.staffId) }));
      qc.invalidateQueries({ queryKey: ['hr-att-summary'] });
      qc.invalidateQueries({ queryKey: ['hr-att-templates'] });
    },
    onError: (e: unknown) => {
      const ex = e as { message?: string; response?: { data?: { message?: string; detail?: string; error?: string } } };
      setErr(ex?.response?.data?.detail ?? ex?.response?.data?.message ?? ex?.response?.data?.error ?? ex?.message ?? 'Fingerprint enrollment failed');
      setMsg('');
    },
  });

  const revokeMut = useMutation({
    mutationFn: (id: number) => hrApi.revokeBiometric(id),
    onSuccess: () => {
      setErr('');
      setMsg('Revoked biometric fingerprint template.');
      qc.invalidateQueries({ queryKey: ['hr-att-summary'] });
      qc.invalidateQueries({ queryKey: ['hr-att-templates'] });
    },
  });

  const punchMut = useMutation({
    mutationFn: (override?: { staffId?: number; biometricToken?: string; punchType?: string; method?: string }) => {
      const token = (override?.biometricToken ?? punchForm.biometricToken).trim();
      const targetStaffId = override?.staffId ?? (punchForm.staffId ? Number(punchForm.staffId) : undefined);
      const chosenPunch = override?.punchType ?? punchForm.punchType;
      return hrApi.recordFingerprintPunch({
        ...(token ? { biometricToken: token } : {}),
        ...(!token && targetStaffId ? { staffId: targetStaffId } : {}),
        ...(chosenPunch && chosenPunch !== 'AUTO' ? { punchType: chosenPunch } : {}),
        verificationMethod: override?.method ?? 'FINGERPRINT_SCANNER',
        deviceId: punchForm.deviceId.trim() || 'KIOSK-MAIN-01',
        remarks: punchForm.remarks.trim() || undefined,
      });
    },
    onSuccess: (recorded: AttendanceLogRow) => {
      setErr('');
      setMsg(
        `Fingerprint verified (${recorded.fingerIndex}) — ${recorded.employeeCode} ${recorded.punchType} recorded at ${formatTime(recorded.punchedAt)} (${recorded.attendanceDate})`,
      );
      setPunchForm((prev) => ({ ...prev, biometricToken: '', remarks: '' }));
      qc.invalidateQueries({ queryKey: ['hr-att-summary'] });
      qc.invalidateQueries({ queryKey: ['hr-att-logs'] });
    },
    onError: (e: unknown) => {
      const ex = e as { response?: { data?: { message?: string; detail?: string; error?: string } } };
      setErr(ex?.response?.data?.detail ?? ex?.response?.data?.message ?? ex?.response?.data?.error ?? 'Fingerprint verification failed');
      setMsg('');
    },
  });

  const activeError = tab === 'payroll' ? runsErr : tab === 'attendance' ? summaryErr : staffErr;

  const enrolledCount = summary.filter((s) => s.fingerprintEnrolled).length;
  const presentCount = summary.filter((s) => s.attendanceStatus === 'PRESENT').length;
  const checkedOutCount = summary.filter((s) => s.attendanceStatus === 'CHECKED_OUT').length;

  const visibleTabs = [
    ...(canManageHr ? [{ id: 'staff' as HrTab, label: 'Staff Directory' }] : []),
    { id: 'attendance' as HrTab, label: 'Biometric Attendance' },
    ...(canManageHr ? [{ id: 'payroll' as HrTab, label: 'Payroll Runs' }] : []),
  ];

  return (
    <>
      <section className="hero">
        <div className="hero-inner flex flex-wrap items-end justify-between gap-4">
          <div className="min-w-0">
            <div className="crumb">{tab === 'attendance' ? 'Home / Attendance' : 'Home / HR & Payroll'}</div>
            <div className="eyebrow">Workforce &amp; Biometrics</div>
            <h1>HR, Biometric Attendance &amp; Payroll</h1>
            <p>Staff directory, fingerprint attendance timestamps for every employee and monthly payroll runs.</p>
          </div>

          {tab === 'attendance' && (
            <div className="card flex items-center gap-3" style={{ padding: '12px 16px' }}>
              <Clock size={18} strokeWidth={1.75} style={{ color: 'var(--green-700)' }} />
              <div className="text-right">
                <div className="text-[20px] font-light tabular-nums leading-tight" style={{ color: 'var(--ink)' }}>
                  {clock.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit', second: '2-digit', hour12: false })}
                </div>
                <div className="text-xs" style={{ color: 'var(--muted)' }}>
                  {clock.toLocaleDateString([], { weekday: 'short', day: '2-digit', month: 'short', year: 'numeric' })}
                </div>
              </div>
            </div>
          )}
        </div>
      </section>

      <div className="page space-y-6">
        <ServiceOfflineBanner error={activeError} serviceName="HR Service" profileHint="erp" />

        {err && (
          <div
            role="alert"
            className="px-4 py-3 text-sm"
            style={{
              borderRadius: 'var(--radius)',
              border: '1px solid var(--alert)',
              background: 'var(--alert-bg)',
              color: 'var(--alert)',
            }}
          >
            {err}
          </div>
        )}
        {msg && (
          <div
            role="status"
            className="px-4 py-3 text-sm"
            style={{
              borderRadius: 'var(--radius)',
              border: '1px solid var(--green-700)',
              background: 'var(--mint-100)',
              color: 'var(--ink)',
            }}
          >
            {msg}
          </div>
        )}

        {/* Segmented Tabs */}
        <div>
          <div
            className="inline-flex max-w-full overflow-x-auto"
            style={{
              border: '1px solid var(--line)',
              borderRadius: 'var(--radius)',
              background: '#ffffff',
            }}
            role="tablist"
            aria-label="HR sections"
          >
            {visibleTabs.map((t, idx) => {
              const active = tab === t.id;
              return (
                <button
                  key={t.id}
                  type="button"
                  role="tab"
                  aria-selected={active}
                  onClick={() => setTab(t.id)}
                  className="min-h-[36px] px-4 inline-flex items-center gap-2 text-[14px] cursor-pointer whitespace-nowrap"
                  style={{
                    borderLeft: idx > 0 ? '1px solid var(--line)' : undefined,
                    background: active ? 'var(--green-700)' : 'var(--mint-50)',
                    color: active ? '#ffffff' : 'var(--ink)',
                    fontWeight: active ? 600 : 500,
                  }}
                >
                  {t.id === 'attendance' && <Fingerprint size={15} strokeWidth={1.75} />}
                  {t.label}
                </button>
              );
            })}
          </div>
        </div>

        {!activeError && tab === 'staff' && (
          <div className="harbor-split items-start">
            <section className="card space-y-4 min-w-0">
              <div
                className="flex flex-wrap items-center justify-between gap-2 pb-3"
                style={{ borderBottom: '1px solid var(--line)' }}
              >
                <h2 className="text-[17px] font-medium m-0">Staff profiles ({staff.length})</h2>
                <span className="tag">Directory</span>
              </div>

              {loadingStaff ? (
                <div className="space-y-2" aria-label="Loading staff">
                  {[0, 1, 2].map((i) => (
                    <div key={i} className="skeleton-mint h-[48px] w-full" />
                  ))}
                </div>
              ) : staff.length === 0 ? (
                <div className="empty-mint space-y-3">
                  <p className="text-sm m-0" style={{ color: 'var(--muted)' }}>
                    No staff profiles onboarded yet.
                  </p>
                  <button
                    type="button"
                    className="btn ghost"
                    onClick={() => qc.invalidateQueries({ queryKey: ['hr-staff'] })}
                  >
                    Refresh staff
                  </button>
                </div>
              ) : (
                <div className="t-wrap">
                  <table className="t">
                    <thead>
                      <tr>
                        <th>Code</th>
                        <th>Designation</th>
                        <th>Type</th>
                        <th className="text-right">Status</th>
                      </tr>
                    </thead>
                    <tbody>
                      {staff.map((s) => {
                        const active = s.isActive ?? s.active ?? true;
                        return (
                          <tr key={s.id}>
                            <td className="font-mono whitespace-nowrap">{s.employeeCode ?? `#${s.id}`}</td>
                            <td className="whitespace-nowrap">{s.designation ?? '—'}</td>
                            <td className="whitespace-nowrap" style={{ color: 'var(--muted)' }}>
                              {s.employmentType ?? '—'}
                            </td>
                            <td className="text-right whitespace-nowrap">
                              <span className={active ? 'chip ok' : 'chip bad'}>
                                {active ? 'Active' : 'Inactive'}
                              </span>
                            </td>
                          </tr>
                        );
                      })}
                    </tbody>
                  </table>
                </div>
              )}
            </section>

            <form className="card space-y-3" onSubmit={(e) => onboardMut.mutate(e)}>
              <div
                className="flex items-center justify-between gap-2 pb-3"
                style={{ borderBottom: '1px solid var(--line)' }}
              >
                <h2 className="text-[17px] font-medium m-0 flex items-center gap-2">
                  <Plus size={16} strokeWidth={1.75} style={{ color: 'var(--green-700)' }} />
                  Onboard staff
                </h2>
                <span className="tag">Onboarding</span>
              </div>

              <div className="grid grid-cols-2 gap-3">
                <div className="field">
                  <label htmlFor="hr-user-id">User ID *</label>
                  <input
                    id="hr-user-id"
                    type="number"
                    min={1}
                    placeholder="User ID *"
                    value={staffForm.userId}
                    onChange={(e) => setStaffForm({ ...staffForm, userId: e.target.value })}
                    required
                  />
                </div>
                <div className="field">
                  <label htmlFor="hr-emp-code">Emp code *</label>
                  <input
                    id="hr-emp-code"
                    placeholder="Emp Code *"
                    value={staffForm.employeeCode}
                    onChange={(e) => setStaffForm({ ...staffForm, employeeCode: e.target.value.toUpperCase() })}
                    required
                  />
                </div>
              </div>

              <div className="field">
                <label htmlFor="hr-designation">Designation</label>
                <input
                  id="hr-designation"
                  placeholder="Designation (e.g. Senior Physician)"
                  value={staffForm.designation}
                  onChange={(e) => setStaffForm({ ...staffForm, designation: e.target.value })}
                />
              </div>

              <div className="grid grid-cols-2 gap-3">
                <div className="field">
                  <label htmlFor="hr-emp-type">Type</label>
                  <select
                    id="hr-emp-type"
                    value={staffForm.employmentType}
                    onChange={(e) => setStaffForm({ ...staffForm, employmentType: e.target.value })}
                  >
                    {['FULL_TIME', 'PART_TIME', 'CONSULTANT', 'CONTRACT', 'INTERN'].map((t) => (
                      <option key={t} value={t}>
                        {t}
                      </option>
                    ))}
                  </select>
                </div>
                <div className="field">
                  <label htmlFor="hr-join-date">Join date</label>
                  <input
                    id="hr-join-date"
                    type="date"
                    value={staffForm.joinDate}
                    onChange={(e) => setStaffForm({ ...staffForm, joinDate: e.target.value })}
                    required
                  />
                </div>
              </div>

              <div className="field">
                <label htmlFor="hr-specialization">Specialization</label>
                <input
                  id="hr-specialization"
                  placeholder="Specialization"
                  value={staffForm.specialization}
                  onChange={(e) => setStaffForm({ ...staffForm, specialization: e.target.value })}
                />
              </div>

              <button type="submit" className="btn w-full" disabled={onboardMut.isPending}>
                {onboardMut.isPending ? 'Onboarding…' : 'Onboard staff'}
              </button>
            </form>
          </div>
        )}

        {!activeError && tab === 'attendance' && (
          <div className="space-y-6">
            {/* Date Filter + KPI Summary */}
            <div className="space-y-4">
              <div className="flex flex-wrap items-end justify-between gap-3">
                <div>
                  <h2 className="sec-title m-0">Attendance overview</h2>
                </div>
                <div className="field w-full sm:w-52">
                  <label htmlFor="att-date">Attendance date</label>
                  <input
                    id="att-date"
                    type="date"
                    value={attDate}
                    onChange={(e) => setAttDate(e.target.value)}
                  />
                </div>
              </div>

              <div className="harbor-grid-4">
                <div className="card stat">
                  <span className="tag">Total Employees</span>
                  <b className="tabular-nums">{summary.length}</b>
                  <span>Active roster count</span>
                </div>
                <div className="card stat">
                  <span className="tag">Enrolled</span>
                  <b className="tabular-nums">
                    {enrolledCount} <span className="text-base font-normal">/ {summary.length}</span>
                  </b>
                  <span>Biometric templates registered</span>
                </div>
                <div className="card stat">
                  <span className="tag">Present</span>
                  <b className="tabular-nums" style={{ color: 'var(--green-700)' }}>
                    {presentCount}
                  </b>
                  <span>Currently checked in</span>
                </div>
                <div className="card stat">
                  <span className="tag">Checked Out</span>
                  <b className="tabular-nums">{checkedOutCount}</b>
                  <span>Completed shifts on {attDate}</span>
                </div>
              </div>
            </div>

            <div className="harbor-split items-start">
              {/* Left 2 cols: Every Employee Attendance Matrix + Live Punch Log */}
              <div className="flex flex-col gap-5 min-w-0">
                <section className="card space-y-4">
                  <div
                    className="flex flex-wrap items-center justify-between gap-2 pb-3"
                    style={{ borderBottom: '1px solid var(--line)' }}
                  >
                    <h2 className="text-[17px] font-medium m-0">
                      Daily employee fingerprint attendance ({summary.length})
                    </h2>
                    <span className="tag">Daily Matrix</span>
                  </div>

                  {loadingSummary ? (
                    <div className="space-y-2" aria-label="Loading attendance summary">
                      {[0, 1, 2].map((i) => (
                        <div key={i} className="skeleton-mint h-[48px] w-full" />
                      ))}
                    </div>
                  ) : summary.length === 0 ? (
                    <div className="empty-mint space-y-3">
                      <p className="text-sm m-0" style={{ color: 'var(--muted)' }}>
                        No active employees found for attendance tracking.
                      </p>
                      <button
                        type="button"
                        className="btn ghost"
                        onClick={() => qc.invalidateQueries({ queryKey: ['hr-att-summary', attDate] })}
                      >
                        Refresh summary
                      </button>
                    </div>
                  ) : (
                    <div className="t-wrap">
                      <table className="t">
                        <thead>
                          <tr>
                            <th>Employee</th>
                            <th>Biometric</th>
                            <th>Status</th>
                            <th>Check-in</th>
                            <th>Check-out</th>
                            <th>Worked</th>
                            <th className="text-right">Quick punch</th>
                          </tr>
                        </thead>
                        <tbody>
                          {summary.map((row) => (
                            <tr key={row.staffId}>
                              <td className="whitespace-nowrap">
                                <div className="font-mono">{row.employeeCode}</div>
                                <div className="text-xs font-normal" style={{ color: 'var(--muted)' }}>
                                  {row.designation ?? row.employmentType ?? '—'}
                                </div>
                              </td>
                              <td className="whitespace-nowrap">
                                {row.fingerprintEnrolled ? (
                                  <span className="chip ok">{row.enrolledFingers.join(', ')}</span>
                                ) : (
                                  <span className="chip warn">Not Enrolled</span>
                                )}
                              </td>
                              <td className="whitespace-nowrap">
                                <span
                                  className={
                                    row.attendanceStatus === 'PRESENT'
                                      ? 'chip ok'
                                      : row.attendanceStatus === 'CHECKED_OUT'
                                      ? 'chip duty'
                                      : 'chip warn'
                                  }
                                >
                                  {row.attendanceStatus}
                                </span>
                              </td>
                              <td className="font-mono tabular-nums whitespace-nowrap">
                                {formatTime(row.firstCheckIn)}
                              </td>
                              <td className="font-mono tabular-nums whitespace-nowrap">
                                {formatTime(row.lastCheckOut)}
                              </td>
                              <td className="font-mono whitespace-nowrap">
                                {formatDuration(row.workedMinutes)}
                              </td>
                              <td className="text-right whitespace-nowrap">
                                {row.fingerprintEnrolled ? (
                                  <button
                                    type="button"
                                    disabled={punchMut.isPending}
                                    onClick={() => punchMut.mutate({ staffId: row.staffId, punchType: 'AUTO' })}
                                    className="btn ghost text-[13px]"
                                    style={{ minHeight: '30px', padding: '0 10px' }}
                                  >
                                    <Fingerprint size={14} strokeWidth={1.75} />
                                    Give finger
                                  </button>
                                ) : canManageHr ? (
                                  <button
                                    type="button"
                                    onClick={() => setEnrollForm({ ...enrollForm, staffId: String(row.staffId) })}
                                    className="btn ghost text-[13px]"
                                    style={{ minHeight: '30px', padding: '0 10px' }}
                                  >
                                    Enroll
                                  </button>
                                ) : (
                                  <span className="text-xs" style={{ color: 'var(--muted)' }}>
                                    HR enroll needed
                                  </span>
                                )}
                              </td>
                            </tr>
                          ))}
                        </tbody>
                      </table>
                    </div>
                  )}
                </section>

                {/* Timestamped Audit Log */}
                <section className="card space-y-4">
                  <div
                    className="flex flex-wrap items-center justify-between gap-2 pb-3"
                    style={{ borderBottom: '1px solid var(--line)' }}
                  >
                    <h2 className="text-[17px] font-medium m-0">
                      Fingerprint scan timestamp log ({logs.length})
                    </h2>
                    <span className="tag">Audit Log</span>
                  </div>

                  {loadingLogs ? (
                    <div className="space-y-2" aria-label="Loading punch logs">
                      {[0, 1, 2].map((i) => (
                        <div key={i} className="skeleton-mint h-[48px] w-full" />
                      ))}
                    </div>
                  ) : logs.length === 0 ? (
                    <div className="empty-mint space-y-3">
                      <p className="text-sm m-0" style={{ color: 'var(--muted)' }}>
                        No fingerprint punches recorded on {attDate}.
                      </p>
                      {attDate !== todayIso ? (
                        <button type="button" className="btn ghost" onClick={() => setAttDate(todayIso)}>
                          Jump to today
                        </button>
                      ) : (
                        <button
                          type="button"
                          className="btn ghost"
                          onClick={() => qc.invalidateQueries({ queryKey: ['hr-att-logs', attDate] })}
                        >
                          Refresh log
                        </button>
                      )}
                    </div>
                  ) : (
                    <div className="t-wrap">
                      <table className="t">
                        <thead>
                          <tr>
                            <th>Exact time</th>
                            <th>Employee</th>
                            <th>Punch</th>
                            <th>Finger</th>
                            <th>Device</th>
                            <th className="text-right">Match</th>
                          </tr>
                        </thead>
                        <tbody>
                          {logs.map((l) => (
                            <tr key={l.id}>
                              <td className="font-mono tabular-nums whitespace-nowrap">
                                {formatTime(l.punchedAt)}
                              </td>
                              <td className="whitespace-nowrap">
                                <span className="font-mono font-semibold">{l.employeeCode}</span>
                                {l.designation && (
                                  <span className="text-xs font-normal ml-1.5" style={{ color: 'var(--muted)' }}>
                                    · {l.designation}
                                  </span>
                                )}
                              </td>
                              <td className="whitespace-nowrap">
                                <span className={l.punchType === 'CHECK_IN' || l.punchType === 'BREAK_IN' ? 'chip ok' : 'chip duty'}>
                                  {l.punchType}
                                </span>
                              </td>
                              <td className="text-xs whitespace-nowrap" style={{ color: 'var(--muted)' }}>
                                {l.fingerIndex ?? '—'}
                              </td>
                              <td className="font-mono text-xs whitespace-nowrap" style={{ color: 'var(--muted)' }}>
                                {l.deviceId ?? '—'}
                              </td>
                              <td className="text-right font-mono text-xs whitespace-nowrap" style={{ color: 'var(--green-700)', fontWeight: 600 }}>
                                {l.matchScore != null ? `${Number(l.matchScore).toFixed(1)}%` : '—'}
                              </td>
                            </tr>
                          ))}
                        </tbody>
                      </table>
                    </div>
                  )}
                </section>
              </div>

              {/* Right column: Fingerprint Kiosk Sensor + Fingerprint Enrollment */}
              <div className="flex flex-col gap-5">
                <section className="card space-y-3">
                  <div
                    className="flex items-center justify-between gap-2 pb-3"
                    style={{ borderBottom: '1px solid var(--line)' }}
                  >
                    <h2 className="text-[17px] font-medium m-0 flex items-center gap-2">
                      <Fingerprint size={16} strokeWidth={1.75} style={{ color: 'var(--green-700)' }} />
                      Biometric scanner
                    </h2>
                    <span className="tag">Kiosk</span>
                  </div>
                  <p className="text-xs m-0" style={{ color: 'var(--muted)' }}>
                    Select an employee (or scan fingerprint token) to stamp exact server check-in / check-out time.
                  </p>

                  <div className="field">
                    <label htmlFor="hr-punch-staff">Employee</label>
                    <select
                      id="hr-punch-staff"
                      aria-label="Select employee for fingerprint punch"
                      value={punchForm.staffId}
                      onChange={(e) => setPunchForm({ ...punchForm, staffId: e.target.value })}
                    >
                      <option value="">-- Select Employee --</option>
                      {summary.map((s) => (
                        <option key={s.staffId} value={s.staffId}>
                          {s.employeeCode} {s.designation ? `(${s.designation})` : ''} {s.fingerprintEnrolled ? '✓' : '[No FP]'}
                        </option>
                      ))}
                    </select>
                  </div>

                  <div className="grid grid-cols-2 gap-3">
                    <div className="field">
                      <label htmlFor="hr-punch-type">Punch type</label>
                      <select
                        id="hr-punch-type"
                        aria-label="Punch type"
                        value={punchForm.punchType}
                        onChange={(e) => setPunchForm({ ...punchForm, punchType: e.target.value })}
                      >
                        <option value="AUTO">Auto (In / Out)</option>
                        <option value="CHECK_IN">CHECK_IN</option>
                        <option value="CHECK_OUT">CHECK_OUT</option>
                        <option value="BREAK_OUT">BREAK_OUT</option>
                        <option value="BREAK_IN">BREAK_IN</option>
                      </select>
                    </div>
                    <div className="field">
                      <label htmlFor="hr-punch-device">Device ID</label>
                      <input
                        id="hr-punch-device"
                        aria-label="Device ID"
                        placeholder="Device ID"
                        value={punchForm.deviceId}
                        onChange={(e) => setPunchForm({ ...punchForm, deviceId: e.target.value })}
                      />
                    </div>
                  </div>

                  <div className="field">
                    <label htmlFor="hr-punch-token">Fingerprint token</label>
                    <input
                      id="hr-punch-token"
                      aria-label="Optional fingerprint token"
                      className="font-mono text-xs"
                      placeholder="Optional Fingerprint Token"
                      value={punchForm.biometricToken}
                      onChange={(e) => setPunchForm({ ...punchForm, biometricToken: e.target.value })}
                    />
                  </div>

                  <div className="field">
                    <label htmlFor="hr-punch-remarks">Remarks</label>
                    <input
                      id="hr-punch-remarks"
                      aria-label="Remarks"
                      placeholder="Remarks (optional)"
                      value={punchForm.remarks}
                      onChange={(e) => setPunchForm({ ...punchForm, remarks: e.target.value })}
                    />
                  </div>

                  <button
                    type="button"
                    disabled={punchMut.isPending || (!punchForm.staffId && !punchForm.biometricToken.trim())}
                    onClick={() => punchMut.mutate(undefined)}
                    className="btn w-full flex-col py-2.5 h-auto min-h-[60px] gap-0.5"
                  >
                    <span className="inline-flex items-center gap-2 text-sm font-medium">
                      <Fingerprint size={16} strokeWidth={1.75} />
                      {punchMut.isPending ? 'Verifying fingerprint…' : 'Tap / scan fingerprint now'}
                    </span>
                    <span className="text-[11px] font-mono opacity-85">
                      Captures exact time ({clock.toLocaleTimeString([], { hour12: false })})
                    </span>
                  </button>
                </section>

                {canManageHr && (
                  <section className="card space-y-3">
                    <div
                      className="flex items-center justify-between gap-2 pb-3"
                      style={{ borderBottom: '1px solid var(--line)' }}
                    >
                      <h2 className="text-[17px] font-medium m-0 flex items-center gap-2">
                        <ShieldCheck size={16} strokeWidth={1.75} style={{ color: 'var(--green-700)' }} />
                        Enroll fingerprint
                      </h2>
                      <span className="tag">Enrollment</span>
                    </div>

                    <div className="field">
                      <label htmlFor="hr-enroll-staff">Employee to enroll</label>
                      <select
                        id="hr-enroll-staff"
                        aria-label="Employee to enroll"
                        value={enrollForm.staffId}
                        onChange={(e) => setEnrollForm({ ...enrollForm, staffId: e.target.value })}
                      >
                        <option value="">-- Select Employee --</option>
                        {summary.map((s) => (
                          <option key={s.staffId} value={s.staffId}>
                            {s.employeeCode} — {s.designation ?? 'Staff'}
                          </option>
                        ))}
                      </select>
                    </div>

                    <div className="grid grid-cols-2 gap-3">
                      <div className="field">
                        <label htmlFor="hr-finger-index">Finger index</label>
                        <select
                          id="hr-finger-index"
                          aria-label="Finger index"
                          value={enrollForm.fingerIndex}
                          onChange={(e) => setEnrollForm({ ...enrollForm, fingerIndex: e.target.value })}
                        >
                          {FINGERS.map((f) => (
                            <option key={f} value={f}>
                              {f}
                            </option>
                          ))}
                        </select>
                      </div>
                      <div className="field">
                        <label htmlFor="hr-enroll-device">Device ID</label>
                        <input
                          id="hr-enroll-device"
                          aria-label="Enrollment device ID"
                          placeholder="Device ID"
                          value={enrollForm.deviceId}
                          onChange={(e) => setEnrollForm({ ...enrollForm, deviceId: e.target.value })}
                        />
                      </div>
                    </div>

                    <button
                      type="button"
                      disabled={enrollMut.isPending || !enrollForm.staffId}
                      onClick={() => enrollMut.mutate({ useWebAuthn: false })}
                      className="btn w-full"
                    >
                      {enrollMut.isPending ? 'Enrolling…' : 'Enroll fingerprint template'}
                    </button>
                    <button
                      type="button"
                      disabled={enrollMut.isPending || !enrollForm.staffId}
                      onClick={() => enrollMut.mutate({ useWebAuthn: true })}
                      className="btn ghost w-full text-[13px]"
                    >
                      Use device biometric sensor (WebAuthn)
                    </button>

                    {templates.length > 0 && (
                      <div className="pt-3 space-y-2" style={{ borderTop: '1px solid var(--line)' }}>
                        <div className="text-xs font-medium" style={{ color: 'var(--muted)' }}>
                          Enrolled templates ({templates.length})
                        </div>
                        <div className="max-h-48 overflow-y-auto space-y-1.5">
                          {templates.map((t) => (
                            <div
                              key={t.id}
                              className="flex items-center justify-between gap-2 px-3 py-2 text-xs"
                              style={{
                                borderRadius: 'var(--radius)',
                                background: 'var(--mint-50)',
                                border: '1px solid var(--line)',
                              }}
                            >
                              <div className="min-w-0">
                                <div className="font-mono font-medium truncate">
                                  {t.employeeCode} · {t.fingerIndex}
                                </div>
                                <div className="font-mono text-[11px] truncate" style={{ color: 'var(--muted)' }}>
                                  {t.biometricToken}
                                </div>
                              </div>
                              <button
                                type="button"
                                title="Revoke fingerprint"
                                aria-label={`Revoke fingerprint for ${t.employeeCode}`}
                                onClick={() => revokeMut.mutate(t.id)}
                                className="icon-btn shrink-0"
                                style={{ color: 'var(--muted)' }}
                              >
                                <Trash2 size={15} strokeWidth={1.75} />
                              </button>
                            </div>
                          ))}
                        </div>
                      </div>
                    )}
                  </section>
                )}
              </div>
            </div>
          </div>
        )}

        {!activeError && tab === 'payroll' && (
          <section className="card space-y-4">
            <div
              className="flex flex-wrap items-center justify-between gap-2 pb-3"
              style={{ borderBottom: '1px solid var(--line)' }}
            >
              <h2 className="text-[17px] font-medium m-0">Payroll runs ({runs.length})</h2>
              <span className="tag">Payroll</span>
            </div>

            {loadingRuns ? (
              <div className="space-y-2" aria-label="Loading payroll runs">
                {[0, 1, 2].map((i) => (
                  <div key={i} className="skeleton-mint h-[48px] w-full" />
                ))}
              </div>
            ) : runs.length === 0 ? (
              <div className="empty-mint space-y-3">
                <p className="text-sm m-0" style={{ color: 'var(--muted)' }}>
                  No payroll runs generated yet.
                </p>
                <button
                  type="button"
                  className="btn ghost"
                  onClick={() => qc.invalidateQueries({ queryKey: ['hr-payroll-runs'] })}
                >
                  Refresh payroll
                </button>
              </div>
            ) : (
              <div className="t-wrap">
                <table className="t">
                  <thead>
                    <tr>
                      <th>Run ID</th>
                      <th>Period</th>
                      <th>Status</th>
                      <th className="text-right">Net total</th>
                    </tr>
                  </thead>
                  <tbody>
                    {runs.map((r) => (
                      <tr key={r.id}>
                        <td className="font-mono whitespace-nowrap" style={{ color: 'var(--muted)' }}>
                          #{r.id}
                        </td>
                        <td className="whitespace-nowrap">
                          {String(r.periodMonth).padStart(2, '0')}/{r.periodYear}
                        </td>
                        <td className="whitespace-nowrap">
                          <span className={r.status === 'COMPLETED' || r.status === 'PAID' ? 'chip ok' : 'chip duty'}>
                            {r.status}
                          </span>
                        </td>
                        <td className="text-right font-medium tabular-nums whitespace-nowrap">
                          {r.totalNet ?? r.totalGross ?? '—'}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </section>
        )}
      </div>
    </>
  );
}
