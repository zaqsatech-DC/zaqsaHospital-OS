import React, { useEffect, useState } from 'react';
import { Link, Navigate, useLocation, useSearchParams } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { publicApi } from '../lib/api';
import PublicShell from '../components/PublicShell';
import { usePublicHospital } from '../public/usePublicData';
import { AlertCircle, ArrowLeft, CheckCircle2, Clock } from 'lucide-react';
import clsx from 'clsx';

interface CatalogDept {
  id: number;
  name: string;
  code: string;
  type: string;
}

interface CatalogDoctor {
  id: number;
  fullName: string;
  departmentId: number;
}

interface PublicSlot {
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

interface BookingReceipt {
  isNewPatient: boolean;
  patient: {
    id: string;
    uhid: string;
    firstName: string;
    lastName: string;
    phone?: string;
  };
  appointment: {
    id: number;
    appointmentNumber: string;
    appointmentDate: string;
    doctorId: number;
    doctorName?: string;
    departmentName?: string;
    status: string;
    source: string;
    slotId?: number;
  };
}

function localToday(): string {
  const d = new Date();
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
}

export default function PublicBookPage() {
  const qc = useQueryClient();
  const location = useLocation();
  const [searchParams] = useSearchParams();
  const { data: hospitalData } = usePublicHospital();
  const initialDeptParam = searchParams.get('departmentId') ?? '';
  const initialDocParam = searchParams.get('doctorId') ?? '';
  const initialDateParam = searchParams.get('date') ?? '';
  const initialSlotParam = searchParams.get('slotId');

  const today = localToday();
  const [mode, setMode] = useState<'new' | 'returning'>('new');
  const [departmentId, setDepartmentId] = useState<string>(initialDeptParam);
  const [doctorId, setDoctorId] = useState<string>(initialDocParam);
  const [date, setDate] = useState<string>(initialDateParam || today);
  const [selectedSlotId, setSelectedSlotId] = useState<number | null>(
    initialSlotParam ? Number(initialSlotParam) : null,
  );
  const [receipt, setReceipt] = useState<BookingReceipt | null>(null);
  const [err, setErr] = useState('');

  const [form, setForm] = useState({
    patientUhid: '',
    firstName: '',
    lastName: '',
    phone: '',
    dateOfBirth: '',
    gender: 'MALE',
    email: '',
    city: '',
    chiefComplaint: '',
  });

  const { data: catalog, isLoading: loadingCatalog } = useQuery<{
    departments: CatalogDept[];
    doctors: CatalogDoctor[];
  }>({
    queryKey: ['public-catalog'],
    queryFn: () => publicApi.getCatalog(1, 1),
  });

  const departments = catalog?.departments ?? [];
  const doctors = catalog?.doctors ?? [];

  useEffect(() => {
    if (departments.length > 0 && !departmentId) {
      const opd = departments.find((d) => d.type === 'OPD') ?? departments[0];
      setDepartmentId(String(opd.id));
    }
  }, [departments, departmentId]);

  const deptDoctors = doctors.filter((d) => !departmentId || String(d.departmentId) === departmentId);
  const visibleDoctors = deptDoctors.length > 0 ? deptDoctors : doctors;

  useEffect(() => {
    if (visibleDoctors.length > 0 && (!doctorId || !visibleDoctors.some((d) => String(d.id) === doctorId))) {
      setDoctorId(String(visibleDoctors[0].id));
      setSelectedSlotId(null);
    }
  }, [visibleDoctors, doctorId]);

  const { data: slots = [], isLoading: loadingSlots, refetch: refetchSlots } = useQuery<PublicSlot[]>({
    queryKey: ['public-slots', doctorId, date],
    queryFn: () => publicApi.getSlots(Number(doctorId), date, 1),
    enabled: Boolean(hospitalData && !hospitalData.hospital?.queueMode && doctorId && date),
  });

  const bookMut = useMutation({
    mutationFn: (e: React.FormEvent) => {
      e.preventDefault();
      if (!selectedSlotId) throw new Error('Please choose an available time slot.');
      const chosenDept = departments.find((d) => String(d.id) === departmentId);
      const chosenDoc = visibleDoctors.find((d) => String(d.id) === doctorId);
      return publicApi.bookAppointment({
        tenantId: 1,
        branchId: '1',
        departmentId: Number(departmentId),
        departmentName: chosenDept?.name,
        doctorId: Number(doctorId),
        doctorName: chosenDoc?.fullName,
        slotId: selectedSlotId,
        chiefComplaint: form.chiefComplaint || undefined,
        ...(mode === 'returning'
          ? { patientUhid: form.patientUhid.trim().toUpperCase() }
          : {
              firstName: form.firstName.trim(),
              lastName: form.lastName.trim(),
              phone: form.phone.trim(),
              dateOfBirth: form.dateOfBirth,
              gender: form.gender,
              email: form.email.trim() || undefined,
              city: form.city.trim() || undefined,
            }),
      });
    },
    onSuccess: (data: BookingReceipt) => {
      setErr('');
      setReceipt(data);
      qc.invalidateQueries({ queryKey: ['public-slots'] });
    },
    onError: (e: unknown) => {
      const ex = e as { message?: string; response?: { data?: { error?: string; detail?: string; message?: string } } };
      setErr(
        ex?.response?.data?.error ??
          ex?.response?.data?.detail ??
          ex?.response?.data?.message ??
          ex?.message ??
          'Unable to complete registration & booking.',
      );
    },
  });

  const resetAll = () => {
    setReceipt(null);
    setErr('');
    setSelectedSlotId(null);
    setForm({
      patientUhid: '',
      firstName: '',
      lastName: '',
      phone: '',
      dateOfBirth: '',
      gender: 'MALE',
      email: '',
      city: '',
      chiefComplaint: '',
    });
  };

  if (hospitalData?.hospital?.queueMode) {
    return <Navigate to={`/token${location.search}`} replace />;
  }

  return (
    <PublicShell>
      <section className="hero">
        <div className="hero-inner">
          <div className="crumb">
            <Link to="/">Home</Link> / Book Appointment
          </div>
          <div className="eyebrow">Online Scheduling</div>
          <h1>Book an appointment</h1>
          <p>Register as a new patient or use your hospital UHID to reserve an open outpatient slot.</p>
        </div>
      </section>

      <div className="page">
        <div className="max-w-3xl mx-auto">
          {receipt ? (
            <section className="card space-y-5">
              <div className="flex items-start gap-3">
                <CheckCircle2 size={22} strokeWidth={1.75} className="shrink-0 mt-0.5" style={{ color: 'var(--green-700)' }} />
                <div>
                  <h2 className="text-xl font-medium m-0">Appointment confirmed</h2>
                  <p className="text-sm mt-1 mb-0" style={{ color: 'var(--muted)' }}>
                    {receipt.isNewPatient
                      ? 'Your patient UHID has been registered and your OPD slot is reserved.'
                      : 'Welcome back! Your OPD slot has been booked under your existing UHID.'}
                  </p>
                </div>
              </div>

              <div className="panel-mint grid grid-cols-1 sm:grid-cols-2 gap-4 text-sm">
                <div>
                  <div className="text-xs" style={{ color: 'var(--muted)' }}>Patient name</div>
                  <div className="font-semibold mt-0.5">
                    {receipt.patient.firstName} {receipt.patient.lastName}
                  </div>
                </div>
                <div>
                  <div className="text-xs" style={{ color: 'var(--muted)' }}>Hospital UHID</div>
                  <div className="font-mono font-semibold mt-0.5" style={{ color: 'var(--green-700)' }}>
                    {receipt.patient.uhid}
                  </div>
                </div>
                <div>
                  <div className="text-xs" style={{ color: 'var(--muted)' }}>Appointment number</div>
                  <div className="font-mono font-medium mt-0.5">{receipt.appointment.appointmentNumber}</div>
                </div>
                <div>
                  <div className="text-xs" style={{ color: 'var(--muted)' }}>Status &amp; source</div>
                  <div className="flex flex-wrap items-center gap-2 mt-1">
                    <span className="chip ok">{receipt.appointment.status}</span>
                    <span className="tag">{receipt.appointment.source}</span>
                  </div>
                </div>
                <div>
                  <div className="text-xs" style={{ color: 'var(--muted)' }}>Department</div>
                  <div className="font-medium mt-0.5">{receipt.appointment.departmentName ?? 'OPD'}</div>
                </div>
                <div>
                  <div className="text-xs" style={{ color: 'var(--muted)' }}>Doctor &amp; date</div>
                  <div className="font-medium mt-0.5">
                    {receipt.appointment.doctorName ?? `Doctor #${receipt.appointment.doctorId}`} · {receipt.appointment.appointmentDate}
                  </div>
                </div>
              </div>

              <div className="flex flex-wrap gap-3">
                <button type="button" onClick={resetAll} className="btn">
                  Book another appointment
                </button>
                <Link to="/doctors" className="btn ghost">
                  Browse doctors
                </Link>
              </div>
            </section>
          ) : (
            <form className="card space-y-6" onSubmit={(e) => bookMut.mutate(e)}>
              <div className="flex flex-wrap items-center justify-between gap-3">
                <div
                  className="grid grid-cols-2 sm:inline-flex w-full sm:w-auto overflow-hidden"
                  style={{ border: '1px solid var(--line)', borderRadius: 'var(--radius)' }}
                  role="tablist"
                  aria-label="Booking mode"
                >
                  <button
                    type="button"
                    role="tab"
                    aria-selected={mode === 'new'}
                    onClick={() => { setMode('new'); setErr(''); }}
                    className={clsx(
                      'min-h-[36px] px-3.5 py-1.5 text-[13px] cursor-pointer text-center font-medium transition-colors',
                    )}
                    style={{
                      background: mode === 'new' ? 'var(--green-700)' : 'var(--mint-50)',
                      color: mode === 'new' ? '#ffffff' : 'var(--ink)',
                    }}
                  >
                    New Patient Registration
                  </button>
                  <button
                    type="button"
                    role="tab"
                    aria-selected={mode === 'returning'}
                    onClick={() => { setMode('returning'); setErr(''); }}
                    className="min-h-[36px] px-3.5 py-1.5 text-[13px] cursor-pointer text-center font-medium transition-colors"
                    style={{
                      borderLeft: '1px solid var(--line)',
                      background: mode === 'returning' ? 'var(--green-700)' : 'var(--mint-50)',
                      color: mode === 'returning' ? '#ffffff' : 'var(--ink)',
                    }}
                  >
                    Returning Patient (UHID)
                  </button>
                </div>

                <Link to="/doctors" className="link text-xs">
                  <ArrowLeft size={14} strokeWidth={1.75} /> Back to doctors
                </Link>
              </div>

              {err && (
                <div
                  role="alert"
                  className="flex items-center gap-2 px-4 py-3 text-sm"
                  style={{ borderRadius: 'var(--radius)', border: '1px solid var(--alert)', background: 'var(--alert-bg)', color: 'var(--alert)' }}
                >
                  <AlertCircle size={16} strokeWidth={1.75} className="shrink-0" />
                  <span>{err}</span>
                </div>
              )}

              {/* Step 1: Patient Details */}
              <div className="space-y-3">
                <h2 className="text-[17px] font-medium m-0">1. Patient details</h2>

                {mode === 'returning' ? (
                  <div className="field max-w-sm">
                    <label htmlFor="pub-uhid">UHID *</label>
                    <input
                      id="pub-uhid"
                      className="font-mono"
                      placeholder="e.g. MUM2026000001"
                      value={form.patientUhid}
                      onChange={(e) => setForm({ ...form, patientUhid: e.target.value.toUpperCase() })}
                      required
                    />
                  </div>
                ) : (
                  <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                    <div className="field">
                      <label htmlFor="pub-fname">First Name *</label>
                      <input
                        id="pub-fname"
                        placeholder="First Name *"
                        value={form.firstName}
                        onChange={(e) => setForm({ ...form, firstName: e.target.value })}
                        required
                      />
                    </div>
                    <div className="field">
                      <label htmlFor="pub-lname">Last Name *</label>
                      <input
                        id="pub-lname"
                        placeholder="Last Name *"
                        value={form.lastName}
                        onChange={(e) => setForm({ ...form, lastName: e.target.value })}
                        required
                      />
                    </div>
                    <div className="field">
                      <label htmlFor="pub-phone">Phone Number *</label>
                      <input
                        id="pub-phone"
                        placeholder="10-digit or +91..."
                        value={form.phone}
                        onChange={(e) => setForm({ ...form, phone: e.target.value })}
                        required
                      />
                    </div>
                    <div className="field">
                      <label htmlFor="pub-dob">Date of Birth *</label>
                      <input
                        id="pub-dob"
                        aria-label="Date of Birth"
                        type="date"
                        max={today}
                        value={form.dateOfBirth}
                        onChange={(e) => setForm({ ...form, dateOfBirth: e.target.value })}
                        required
                      />
                    </div>
                    <div className="field">
                      <label htmlFor="pub-gender">Gender *</label>
                      <select
                        id="pub-gender"
                        aria-label="Gender"
                        value={form.gender}
                        onChange={(e) => setForm({ ...form, gender: e.target.value })}
                      >
                        <option value="MALE">MALE</option>
                        <option value="FEMALE">FEMALE</option>
                        <option value="OTHER">OTHER</option>
                      </select>
                    </div>
                    <div className="field">
                      <label htmlFor="pub-email">Email (optional)</label>
                      <input
                        id="pub-email"
                        type="email"
                        placeholder="Email (optional)"
                        value={form.email}
                        onChange={(e) => setForm({ ...form, email: e.target.value })}
                      />
                    </div>
                    <div className="field sm:col-span-2">
                      <label htmlFor="pub-city">City (optional)</label>
                      <input
                        id="pub-city"
                        placeholder="City (optional)"
                        value={form.city}
                        onChange={(e) => setForm({ ...form, city: e.target.value })}
                      />
                    </div>
                  </div>
                )}
              </div>

              {/* Step 2: Department, Doctor & Slot */}
              <div className="space-y-4 pt-4" style={{ borderTop: '1px solid var(--line)' }}>
                <h2 className="text-[17px] font-medium m-0">2. Choose department, doctor &amp; time slot</h2>

                {loadingCatalog ? (
                  <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
                    <div className="skeleton-mint h-9" />
                    <div className="skeleton-mint h-9" />
                    <div className="skeleton-mint h-9" />
                  </div>
                ) : (
                  <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
                    <div className="field">
                      <label htmlFor="pub-dept">Department</label>
                      <select
                        id="pub-dept"
                        aria-label="Department"
                        value={departmentId}
                        onChange={(e) => { setDepartmentId(e.target.value); setSelectedSlotId(null); }}
                        required
                      >
                        {departments.map((d) => (
                          <option key={d.id} value={d.id}>{d.name}</option>
                        ))}
                      </select>
                    </div>
                    <div className="field">
                      <label htmlFor="pub-doctor">Doctor</label>
                      <select
                        id="pub-doctor"
                        aria-label="Doctor"
                        value={doctorId}
                        onChange={(e) => { setDoctorId(e.target.value); setSelectedSlotId(null); }}
                        required
                      >
                        {visibleDoctors.map((doc) => (
                          <option key={doc.id} value={doc.id}>{doc.fullName}</option>
                        ))}
                      </select>
                    </div>
                    <div className="field">
                      <label htmlFor="pub-date">Appointment Date</label>
                      <input
                        id="pub-date"
                        aria-label="Appointment Date"
                        type="date"
                        min={today}
                        value={date}
                        onChange={(e) => { setDate(e.target.value); setSelectedSlotId(null); }}
                        required
                      />
                    </div>
                  </div>
                )}

                <div>
                  <div className="text-xs mb-2 flex items-center gap-1.5" style={{ color: 'var(--muted)' }}>
                    <Clock size={15} strokeWidth={1.75} style={{ color: 'var(--green-700)' }} />
                    <span>Available Time Slots ({slots.length})</span>
                  </div>

                  {loadingSlots ? (
                    <div className="grid grid-cols-2 sm:grid-cols-3 gap-2.5">
                      {[0, 1, 2].map((i) => (
                        <div key={i} className="skeleton-mint h-[54px]" />
                      ))}
                    </div>
                  ) : slots.length === 0 ? (
                    <div className="empty-mint flex flex-wrap items-center justify-between gap-3 text-left">
                      <p className="text-xs m-0" style={{ color: 'var(--muted)' }}>
                        No open slots available for this doctor on {date}. Try selecting another date.
                      </p>
                      <button type="button" className="btn ghost text-xs" onClick={() => refetchSlots()}>
                        Refresh slots
                      </button>
                    </div>
                  ) : (
                    <div className="grid grid-cols-2 sm:grid-cols-3 gap-2.5">
                      {slots.map((s) => {
                        const isSelected = selectedSlotId === s.id;
                        return (
                          <button
                            key={s.id}
                            type="button"
                            onClick={() => setSelectedSlotId(s.id)}
                            className="min-h-[54px] px-3 py-2 text-left cursor-pointer transition-colors"
                            style={{
                              borderRadius: 'var(--radius)',
                              border: `1px solid ${isSelected ? 'var(--green-700)' : 'var(--line)'}`,
                              background: isSelected ? 'var(--mint-100)' : 'var(--mint-50)',
                            }}
                          >
                            <div className="text-sm font-medium tabular-nums">
                              {s.startTime.slice(0, 5)} – {s.endTime.slice(0, 5)}
                            </div>
                            <div className="text-[11px] font-medium mt-0.5" style={{ color: 'var(--green-700)' }}>
                              {s.availableCapacity} spot(s) left
                            </div>
                          </button>
                        );
                      })}
                    </div>
                  )}
                </div>

                <div className="field">
                  <label htmlFor="pub-complaint">Reason for visit / Chief complaint (optional)</label>
                  <textarea
                    id="pub-complaint"
                    rows={2}
                    placeholder="Reason for visit / Chief complaint (optional)"
                    value={form.chiefComplaint}
                    onChange={(e) => setForm({ ...form, chiefComplaint: e.target.value })}
                  />
                </div>
              </div>

              <button
                type="submit"
                disabled={bookMut.isPending || !selectedSlotId}
                className="btn w-full whitespace-normal text-center py-2"
              >
                {bookMut.isPending ? 'Confirming booking…' : 'Confirm Self-Registration & Book Appointment'}
              </button>
            </form>
          )}
        </div>
      </div>
    </PublicShell>
  );
}
