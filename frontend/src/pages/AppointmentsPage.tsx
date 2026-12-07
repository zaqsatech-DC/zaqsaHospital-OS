import React, { useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { appointmentApi, orgApi, patientApi, publicApi } from '../lib/api';
import { useAuth } from '../contexts/AuthContext';
import { canAccessRoute, isDoctorRole } from '../lib/roles';
import { localToday, resolvePatientByQuery, toNumericId } from '../lib/ids';
import { Calendar, Clock, Plus, Ticket, Ban, Search, FileText } from 'lucide-react';
import OpdQueueWorkspace from '../components/queue/OpdQueueWorkspace';

interface SlotItem {
  id: number;
  doctorId: number;
  departmentId: number;
  slotDate: string;
  startTime: string;
  endTime: string;
  maxCapacity: number;
  bookedCount: number;
  availableCapacity?: number;
  isBlocked: boolean;
  slotType: string;
}

interface AppointmentItem {
  id: number;
  patientId: number;
  patientUhid: string;
  doctorId: number;
  doctorName?: string;
  departmentId: number;
  slotId: number;
  appointmentType: string;
  status: string;
  tokenNumber?: string;
  chiefComplaint?: string;
}

interface DeptItem {
  id: number;
  name: string;
  code: string;
}

interface DoctorOption {
  id: number;
  fullName: string;
  departmentId?: number;
}

interface PatientMatch {
  id: string;
  uhid: string;
  firstName: string;
  lastName: string;
  phone?: string;
}

function getStatusChipClass(status: string): string {
  switch (status) {
    case 'COMPLETED':
      return 'chip ok';
    case 'CANCELLED':
    case 'NO_SHOW':
      return 'chip bad';
    case 'PENDING':
      return 'chip warn';
    default:
      return 'chip duty';
  }
}

export default function AppointmentsPage() {
  const { user } = useAuth();
  if (user?.queueMode) {
    return <OpdQueueWorkspace />;
  }
  return <LegacySlotAppointmentsPage />;
}

function LegacySlotAppointmentsPage() {
  const { user } = useAuth();
  const [searchParams] = useSearchParams();
  const qc = useQueryClient();
  const today = localToday();
  const doctorUser = isDoctorRole(user?.roles) && Boolean(user?.id);
  const canEmr = canAccessRoute(user?.roles, '/emr');

  const [doctorId, setDoctorId] = useState(() => (doctorUser ? String(user!.id) : ''));
  const [departmentId, setDepartmentId] = useState('1');
  const [date, setDate] = useState(today);
  const [viewMode, setViewMode] = useState<'queue' | 'doctor'>(() => (doctorUser ? 'doctor' : 'queue'));
  const [err, setErr] = useState('');
  const [info, setInfo] = useState('');

  // Slot creation form
  const [slotForm, setSlotForm] = useState({ startTime: '09:00', endTime: '09:30', maxCapacity: '2' });

  // Patient picker state for booking
  const [patientQuery, setPatientQuery] = useState(() => searchParams.get('uhid') || '');
  const [patientMatches, setPatientMatches] = useState<PatientMatch[]>([]);

  // Booking form
  const [bookForm, setBookForm] = useState({
    slotId: '',
    patientId: '1',
    patientUhid: searchParams.get('uhid') || 'MUM2026000001',
    patientName: '',
    appointmentType: 'SCHEDULED',
    chiefComplaint: '',
  });

  const { data: catalog } = useQuery<{ departments?: DeptItem[]; doctors?: DoctorOption[] }>({
    queryKey: ['appt-catalog', user?.tenantId ?? 1, user?.branchId ?? 1],
    queryFn: () => publicApi.getCatalog(user?.tenantId ?? 1, user?.branchId ?? 1),
    retry: false,
  });

  const { data: orgDepts = [] } = useQuery<DeptItem[]>({
    queryKey: ['appt-departments', user?.branchId ?? 1],
    queryFn: () => orgApi.listDepartments(user?.branchId ?? 1),
    retry: false,
  });

  const departments = (orgDepts.length > 0 ? orgDepts : catalog?.departments ?? []);
  const doctors = catalog?.doctors ?? [];

  useEffect(() => {
    if (doctorUser && user?.id) {
      setDoctorId(String(user.id));
      return;
    }
    if (doctors.length > 0 && !doctorId) {
      const matching = doctors.find((d) => String(d.departmentId ?? '') === departmentId) ?? doctors[0];
      if (matching) setDoctorId(String(matching.id));
    }
  }, [doctors, doctorId, departmentId, doctorUser, user?.id]);

  useEffect(() => {
    const uhidParam = searchParams.get('uhid');
    if (!uhidParam) return;
    void resolvePatientByQuery(uhidParam)
      .then((p) => {
        setBookForm((prev) => ({
          ...prev,
          patientId: String(p.numericId),
          patientUhid: p.uhid,
          patientName: `${p.firstName} ${p.lastName}`.trim(),
        }));
      })
      .catch(() => {
        /* leave input prefilled */
      });
  }, [searchParams]);

  const { data: slots = [], isLoading: loadingSlots } = useQuery<SlotItem[]>({
    queryKey: ['slots', doctorId, date],
    queryFn: () => appointmentApi.getSlots(Number(doctorId), date),
    enabled: Number(doctorId) > 0 && !!date,
  });

  const { data: queue = [], isLoading: loadingQueue } = useQuery<AppointmentItem[]>({
    queryKey: ['dept-queue', departmentId, date],
    queryFn: () => appointmentApi.getDepartmentQueue(Number(departmentId), date),
    enabled: viewMode === 'queue' && Number(departmentId) > 0 && !!date,
    refetchInterval: 15_000,
  });

  const { data: doctorVisits = [], isLoading: loadingDoctorVisits } = useQuery<AppointmentItem[]>({
    queryKey: ['doctor-visits', doctorId, date],
    queryFn: () => appointmentApi.getDoctorAppointments(Number(doctorId), date),
    enabled: viewMode === 'doctor' && Number(doctorId) > 0 && !!date,
    refetchInterval: 15_000,
  });

  const activeRows = viewMode === 'queue' ? queue : doctorVisits;
  const loadingRows = viewMode === 'queue' ? loadingQueue : loadingDoctorVisits;
  const selectedDoctor = doctors.find((d) => String(d.id) === doctorId);
  const selectedDept = departments.find((d) => String(d.id) === departmentId);

  const invalidateAllAppointmentViews = () => {
    qc.invalidateQueries({ queryKey: ['slots', doctorId, date] });
    qc.invalidateQueries({ queryKey: ['dept-queue', departmentId, date] });
    qc.invalidateQueries({ queryKey: ['doctor-visits', doctorId, date] });
    qc.invalidateQueries({ queryKey: ['dashboard-doctor-visits'] });
    qc.invalidateQueries({ queryKey: ['dashboard-opd-queue'] });
    qc.invalidateQueries({ queryKey: ['public-slots'] });
    qc.invalidateQueries({ queryKey: ['rep-opd'] });
  };

  const handlePatientSearch = async () => {
    setErr('');
    try {
      const res = await patientApi.search(patientQuery.trim(), 0, 5);
      const list = Array.isArray(res?.content) ? (res.content as PatientMatch[]) : [];
      setPatientMatches(list);
      if (list.length === 1) {
        const p = list[0];
        setBookForm((prev) => ({
          ...prev,
          patientId: String(toNumericId(p.id, p.uhid)),
          patientUhid: p.uhid,
          patientName: `${p.firstName} ${p.lastName}`.trim(),
        }));
      }
    } catch {
      setErr('Unable to search patients.');
    }
  };

  const onErr = (e: unknown) => {
    const ex = e as { response?: { data?: { message?: string; detail?: string; error?: string } } };
    setErr(ex?.response?.data?.message ?? ex?.response?.data?.detail ?? ex?.response?.data?.error ?? 'Operation failed');
    setInfo('');
  };

  const createSlotMut = useMutation({
    mutationFn: () =>
      appointmentApi.createSlots([
        {
          branchId: String(user?.branchId ?? 1),
          doctorId: Number(doctorId),
          departmentId: Number(departmentId),
          slotDate: date,
          startTime: `${slotForm.startTime}:00`,
          endTime: `${slotForm.endTime}:00`,
          maxCapacity: Number(slotForm.maxCapacity) || 1,
          slotType: 'SCHEDULED',
        },
      ]),
    onSuccess: () => {
      setErr('');
      setInfo('Slot created.');
      invalidateAllAppointmentViews();
    },
    onError: onErr,
  });

  const blockSlotMut = useMutation({
    mutationFn: (id: number) => appointmentApi.blockSlot(id, 'Blocked via UI'),
    onSuccess: () => {
      setErr('');
      invalidateAllAppointmentViews();
    },
    onError: onErr,
  });

  const bookMut = useMutation({
    mutationFn: async (e: React.FormEvent) => {
      e.preventDefault();
      let resolvedNumId = Number(bookForm.patientId);
      let resolvedUhid = bookForm.patientUhid.trim().toUpperCase();
      if (resolvedUhid) {
        try {
          const p = await resolvePatientByQuery(resolvedUhid);
          resolvedNumId = p.numericId;
          resolvedUhid = p.uhid;
        } catch {
          /* allow explicit numeric ID if lookup unavailable */
        }
      }
      return appointmentApi.book({
        patientId: resolvedNumId,
        patientUhid: resolvedUhid,
        doctorId: Number(doctorId),
        doctorName: selectedDoctor?.fullName || undefined,
        departmentId: Number(departmentId),
        departmentName: selectedDept?.name || undefined,
        slotId: Number(bookForm.slotId),
        appointmentType: bookForm.appointmentType,
        branchId: String(user?.branchId ?? 1),
        chiefComplaint: bookForm.chiefComplaint || undefined,
      });
    },
    onSuccess: (created: AppointmentItem) => {
      setErr('');
      setInfo(`Appointment #${created.id} booked for ${created.patientUhid}`);
      setBookForm({ ...bookForm, chiefComplaint: '' });
      invalidateAllAppointmentViews();
    },
    onError: onErr,
  });

  const tokenMut = useMutation({
    mutationFn: (id: number) => appointmentApi.generateToken(id),
    onSuccess: (resp: { tokenNumber?: string; formattedToken?: string }) => {
      setErr('');
      setInfo(`Token issued: ${resp.formattedToken ?? resp.tokenNumber ?? 'OK'}`);
      invalidateAllAppointmentViews();
    },
    onError: onErr,
  });

  const statusMut = useMutation({
    mutationFn: ({ id, status }: { id: number; status: string }) =>
      appointmentApi.updateStatus(id, { status, updatedBy: user?.username }),
    onSuccess: () => {
      setErr('');
      invalidateAllAppointmentViews();
    },
    onError: onErr,
  });

  return (
    <>
      {/* Pale Mint Page Header Band */}
      <section className="hero">
        <div className="hero-inner">
          <div className="crumb">
            <Link to="/app/dashboard">Home</Link> / Appointments
          </div>
          <div className="eyebrow">Outpatient Schedule</div>
          <h1>Appointments &amp; Queue</h1>
          <p>Manage doctor slots, book visits and run the live department queue.</p>
        </div>
      </section>

      <div className="page space-y-6">
        {/* Harbor Filter Strip */}
        <div className="grid grid-cols-1 sm:grid-cols-3 gap-3 items-end">
          <div className="field">
            <label htmlFor="appt-dept">Department</label>
            <select
              id="appt-dept"
              aria-label="Department"
              value={departmentId}
              onChange={(e) => setDepartmentId(e.target.value)}
            >
              {departments.length > 0 ? (
                departments.map((d) => (
                  <option key={d.id} value={d.id}>
                    {d.name} ({d.code})
                  </option>
                ))
              ) : (
                <option value="1">Department #1</option>
              )}
            </select>
          </div>

          <div className="field">
            <label htmlFor="appt-doc-id">Doctor</label>
            {doctors.length > 0 ? (
              <select
                id="appt-doc-id"
                aria-label="Doctor"
                value={doctorId}
                onChange={(e) => setDoctorId(e.target.value)}
              >
                {doctors.map((d) => (
                  <option key={d.id} value={String(d.id)}>
                    {d.fullName} (ID #{d.id})
                  </option>
                ))}
              </select>
            ) : (
              <input
                id="appt-doc-id"
                aria-label="Doctor ID"
                type="number"
                min={1}
                value={doctorId}
                onChange={(e) => setDoctorId(e.target.value)}
                placeholder="Doctor ID"
              />
            )}
          </div>

          <div className="field">
            <label htmlFor="appt-date">Date</label>
            <input
              id="appt-date"
              aria-label="Date"
              type="date"
              value={date}
              onChange={(e) => setDate(e.target.value)}
            />
          </div>
        </div>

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
        {info && (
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
            {info}
          </div>
        )}

        <div className="harbor-split items-start">
          {/* Available Slots */}
          <section className="card space-y-5">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <h2 className="text-[17px] font-medium m-0 flex items-center gap-2">
                <Clock size={16} strokeWidth={1.75} style={{ color: 'var(--green-700)' }} />
                Available slots — Doctor #{doctorId} ({date})
              </h2>
              <span className="tag">{slots.length} slot(s)</span>
            </div>

            {loadingSlots ? (
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-3" aria-label="Loading slots">
                {[0, 1, 2, 3].map((i) => (
                  <div key={i} className="skeleton-mint h-[64px] w-full" />
                ))}
              </div>
            ) : slots.length === 0 ? (
              <div className="empty-mint space-y-3">
                <p className="text-sm m-0" style={{ color: 'var(--muted)' }}>
                  No slots found for Doctor #{doctorId} on {date}.
                </p>
                <div className="flex flex-wrap justify-center gap-2">
                  <button
                    type="button"
                    className="btn ghost"
                    onClick={() => createSlotMut.mutate()}
                    disabled={createSlotMut.isPending}
                  >
                    <Plus size={15} strokeWidth={1.75} />
                    Create {slotForm.startTime} slot
                  </button>
                  {date !== today && (
                    <button type="button" className="btn ghost" onClick={() => setDate(today)}>
                      Jump to today
                    </button>
                  )}
                </div>
              </div>
            ) : (
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                {slots.map((s) => {
                  const isSelected = bookForm.slotId === String(s.id);
                  return (
                    <div
                      key={s.id}
                      className="flex items-center justify-between transition-colors [&:has(>button:focus-visible)]:outline [&:has(>button:focus-visible)]:outline-2 [&:has(>button:focus-visible)]:outline-[var(--green-700)] [&:has(>button:focus-visible)]:outline-offset-[1px]"
                      style={{
                        borderRadius: 'var(--radius)',
                        border: `1px solid ${isSelected ? 'var(--green-700)' : 'var(--line)'}`,
                        background: isSelected ? 'var(--mint-100)' : 'var(--mint-50)',
                        opacity: s.isBlocked ? 0.58 : 1,
                      }}
                    >
                      <button
                        type="button"
                        disabled={s.isBlocked}
                        onClick={() => setBookForm({ ...bookForm, slotId: String(s.id) })}
                        className="flex-1 text-left px-3 py-2.5 min-h-[56px] flex flex-col justify-center gap-0.5 cursor-pointer disabled:cursor-not-allowed focus-visible:!outline-none"
                      >
                        <span className="text-[15px] font-medium tabular-nums" style={{ color: 'var(--ink)' }}>
                          {s.startTime.slice(0, 5)} – {s.endTime.slice(0, 5)}
                        </span>
                        <span className="text-xs" style={{ color: 'var(--muted)' }}>
                          Slot #{s.id} · Booked {s.bookedCount}/{s.maxCapacity}
                        </span>
                      </button>

                      <div className="flex items-center gap-1.5 pr-2">
                        <span className={s.isBlocked ? 'chip bad' : 'chip ok'}>
                          {s.isBlocked ? 'Blocked' : 'Open'}
                        </span>
                        {!s.isBlocked && (
                          <button
                            type="button"
                            onClick={() => blockSlotMut.mutate(s.id)}
                            disabled={blockSlotMut.isPending}
                            className="icon-btn"
                            aria-label={`Block slot ${s.startTime.slice(0, 5)}`}
                            title="Block slot"
                          >
                            <Ban size={15} strokeWidth={1.75} />
                          </button>
                        )}
                      </div>
                    </div>
                  );
                })}
              </div>
            )}

            {/* Create Slot strip */}
            <div className="pt-4 flex flex-wrap items-end gap-3" style={{ borderTop: '1px solid var(--line)' }}>
              <div className="field w-32">
                <label htmlFor="slot-start">Start</label>
                <input
                  id="slot-start"
                  type="time"
                  value={slotForm.startTime}
                  onChange={(e) => setSlotForm({ ...slotForm, startTime: e.target.value })}
                />
              </div>
              <div className="field w-32">
                <label htmlFor="slot-end">End</label>
                <input
                  id="slot-end"
                  type="time"
                  value={slotForm.endTime}
                  onChange={(e) => setSlotForm({ ...slotForm, endTime: e.target.value })}
                />
              </div>
              <div className="field w-24">
                <label htmlFor="slot-cap">Capacity</label>
                <input
                  id="slot-cap"
                  type="number"
                  min={1}
                  value={slotForm.maxCapacity}
                  onChange={(e) => setSlotForm({ ...slotForm, maxCapacity: e.target.value })}
                />
              </div>
              <button
                type="button"
                className="btn ghost"
                onClick={() => createSlotMut.mutate()}
                disabled={createSlotMut.isPending}
              >
                <Plus size={15} strokeWidth={1.75} />
                {createSlotMut.isPending ? 'Adding…' : 'Add slot'}
              </button>
            </div>
          </section>

          {/* Book Appointment form */}
          <form className="card space-y-3" onSubmit={(e) => bookMut.mutate(e)}>
            <h2 className="text-[17px] font-medium m-0 flex items-center gap-2">
              <Calendar size={16} strokeWidth={1.75} style={{ color: 'var(--green-700)' }} />
              Book appointment
            </h2>

            <div className="field">
              <label htmlFor="book-patient-search">Find registered patient (Name / UHID / Mobile)</label>
              <div className="flex gap-2">
                <input
                  id="book-patient-search"
                  placeholder="Search patient..."
                  value={patientQuery}
                  onChange={(e) => setPatientQuery(e.target.value)}
                />
                <button type="button" className="btn ghost shrink-0" onClick={() => void handlePatientSearch()}>
                  <Search size={14} strokeWidth={1.75} /> Find
                </button>
              </div>
              {patientMatches.length > 0 && (
                <div className="flex flex-wrap gap-1.5 mt-1.5">
                  {patientMatches.map((p) => (
                    <button
                      key={p.id}
                      type="button"
                      className="chip duty cursor-pointer"
                      onClick={() => {
                        setBookForm({
                          ...bookForm,
                          patientId: String(toNumericId(p.id, p.uhid)),
                          patientUhid: p.uhid,
                          patientName: `${p.firstName} ${p.lastName}`.trim(),
                        });
                        setPatientMatches([]);
                      }}
                    >
                      {p.uhid} · {p.firstName} {p.lastName}
                    </button>
                  ))}
                </div>
              )}
              {bookForm.patientName && (
                <div className="text-xs mt-1" style={{ color: 'var(--green-700)' }}>
                  Selected: <b>{bookForm.patientName}</b> ({bookForm.patientUhid})
                </div>
              )}
            </div>

            <div className="field">
              <label htmlFor="book-slot">Slot ID *</label>
              <input
                id="book-slot"
                type="number"
                placeholder="Select a slot or enter ID"
                value={bookForm.slotId}
                onChange={(e) => setBookForm({ ...bookForm, slotId: e.target.value })}
                required
              />
            </div>

            <div className="field">
              <label htmlFor="book-patient-id">Patient Numeric ID *</label>
              <input
                id="book-patient-id"
                type="number"
                placeholder="Patient Numeric ID *"
                value={bookForm.patientId}
                onChange={(e) => setBookForm({ ...bookForm, patientId: e.target.value })}
                required
              />
            </div>

            <div className="field">
              <label htmlFor="book-uhid">Patient UHID *</label>
              <input
                id="book-uhid"
                placeholder="Patient UHID (e.g. MUM2026000001) *"
                value={bookForm.patientUhid}
                onChange={(e) => setBookForm({ ...bookForm, patientUhid: e.target.value })}
                required
              />
            </div>

            <div className="field">
              <label htmlFor="book-type">Visit type</label>
              <select
                id="book-type"
                value={bookForm.appointmentType}
                onChange={(e) => setBookForm({ ...bookForm, appointmentType: e.target.value })}
              >
                {['SCHEDULED', 'WALK_IN', 'FOLLOW_UP', 'EMERGENCY', 'TELECONSULTATION', 'REFERRAL'].map((t) => (
                  <option key={t} value={t}>
                    {t}
                  </option>
                ))}
              </select>
            </div>

            <div className="field">
              <label htmlFor="book-complaint">Chief complaint</label>
              <textarea
                id="book-complaint"
                rows={2}
                placeholder="Reason for visit"
                value={bookForm.chiefComplaint}
                onChange={(e) => setBookForm({ ...bookForm, chiefComplaint: e.target.value })}
              />
            </div>

            <button type="submit" className="btn w-full" disabled={bookMut.isPending}>
              {bookMut.isPending ? 'Booking slot…' : 'Book slot'}
            </button>
          </form>
        </div>

        {/* Department Queue / Doctor Schedule */}
        <section className="space-y-3">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <h2 className="sec-title" style={{ margin: 0 }}>
              {viewMode === 'queue'
                ? `Department queue (${activeRows.length})`
                : `Doctor #${doctorId} schedule (${activeRows.length})`}
            </h2>

            <div
              className="inline-flex max-w-full overflow-x-auto overflow-hidden"
              style={{ border: '1px solid var(--line)', borderRadius: 'var(--radius)' }}
              role="tablist"
              aria-label="Schedule view mode"
            >
              <button
                type="button"
                role="tab"
                aria-selected={viewMode === 'queue'}
                onClick={() => setViewMode('queue')}
                className="min-h-[36px] px-3.5 text-[13px] font-medium cursor-pointer whitespace-nowrap"
                style={{
                  background: viewMode === 'queue' ? 'var(--green-700)' : 'var(--mint-50)',
                  color: viewMode === 'queue' ? '#ffffff' : 'var(--ink)',
                }}
              >
                Active queue
              </button>
              <button
                type="button"
                role="tab"
                aria-selected={viewMode === 'doctor'}
                onClick={() => setViewMode('doctor')}
                className="min-h-[36px] px-3.5 text-[13px] font-medium cursor-pointer whitespace-nowrap"
                style={{
                  borderLeft: '1px solid var(--line)',
                  background: viewMode === 'doctor' ? 'var(--green-700)' : 'var(--mint-50)',
                  color: viewMode === 'doctor' ? '#ffffff' : 'var(--ink)',
                }}
              >
                Doctor schedule (All)
              </button>
            </div>
          </div>

          {loadingRows ? (
            <div className="space-y-2" aria-label="Loading appointments">
              {[0, 1, 2, 3].map((i) => (
                <div key={i} className="skeleton-mint h-[46px] w-full" />
              ))}
            </div>
          ) : activeRows.length === 0 ? (
            <div className="empty-mint space-y-3">
              <p className="text-sm m-0" style={{ color: 'var(--muted)' }}>
                No appointments found for {date}.
              </p>
              <div className="flex flex-wrap justify-center gap-2">
                {viewMode === 'queue' ? (
                  <button type="button" className="btn ghost" onClick={() => setViewMode('doctor')}>
                    View doctor schedule
                  </button>
                ) : (
                  <button type="button" className="btn ghost" onClick={() => setViewMode('queue')}>
                    View active queue
                  </button>
                )}
                {date !== today && (
                  <button type="button" className="btn ghost" onClick={() => setDate(today)}>
                    Show today
                  </button>
                )}
              </div>
            </div>
          ) : (
            <div className="t-wrap">
              <table className="t">
                <thead>
                  <tr>
                    <th>ID</th>
                    <th>UHID</th>
                    <th>Type</th>
                    <th>Token</th>
                    <th>Status</th>
                    <th className="text-right">Actions</th>
                  </tr>
                </thead>
                <tbody>
                  {activeRows.map((a) => (
                    <tr key={a.id}>
                      <td className="font-mono text-xs">#{a.id}</td>
                      <td className="font-medium">{a.patientUhid}</td>
                      <td style={{ color: 'var(--muted)' }}>{a.appointmentType}</td>
                      <td className="font-mono text-xs">{a.tokenNumber ?? '—'}</td>
                      <td>
                        <span className={getStatusChipClass(a.status)}>{a.status}</span>
                      </td>
                      <td className="text-right">
                        <div className="inline-flex items-center justify-end gap-1.5">
                          <button
                            type="button"
                            onClick={() => tokenMut.mutate(a.id)}
                            disabled={tokenMut.isPending}
                            className="btn ghost px-2.5 text-xs"
                          >
                            <Ticket size={14} strokeWidth={1.75} /> Token
                          </button>
                          {(a.status === 'CONFIRMED' || a.status === 'PENDING') && (
                            <button
                              type="button"
                              onClick={() => statusMut.mutate({ id: a.id, status: 'CHECKED_IN' })}
                              disabled={statusMut.isPending}
                              className="btn px-2.5 text-xs"
                            >
                              Check In
                            </button>
                          )}
                          {a.status === 'CHECKED_IN' && (
                            <button
                              type="button"
                              onClick={() => statusMut.mutate({ id: a.id, status: 'IN_PROGRESS' })}
                              disabled={statusMut.isPending}
                              className="btn ghost px-2.5 text-xs"
                            >
                              Start Consult
                            </button>
                          )}
                          {(a.status === 'CHECKED_IN' || a.status === 'IN_PROGRESS') && (
                            <button
                              type="button"
                              onClick={() => statusMut.mutate({ id: a.id, status: 'COMPLETED' })}
                              disabled={statusMut.isPending}
                              className="btn px-2.5 text-xs"
                            >
                              Complete
                            </button>
                          )}
                          {canEmr && (
                            <Link
                              to={`/emr?uhid=${encodeURIComponent(a.patientUhid)}`}
                              className="btn ghost px-2.5 text-xs"
                              title={`Open EMR chart for ${a.patientUhid}`}
                            >
                              <FileText size={13} strokeWidth={1.75} /> EMR
                            </Link>
                          )}
                          {a.status !== 'COMPLETED' && a.status !== 'CANCELLED' && (
                            <button
                              type="button"
                              onClick={() => statusMut.mutate({ id: a.id, status: 'CANCELLED' })}
                              disabled={statusMut.isPending}
                              className="btn ghost px-2.5 text-xs"
                              style={{ borderColor: 'var(--alert)', color: 'var(--alert)' }}
                            >
                              Cancel
                            </button>
                          )}
                        </div>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </section>
      </div>
    </>
  );
}
