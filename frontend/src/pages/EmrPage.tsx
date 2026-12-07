import React, { useEffect, useRef, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { emrApi, patientApi } from '../lib/api';
import { useAuth } from '../contexts/AuthContext';
import { canAccessRoute, hasAnyRole } from '../lib/roles';
import { isUuid, resolvePatientByQuery, toBranchUuid, toNumericId } from '../lib/ids';
import { FileText, HeartPulse, Plus, Search, Pill, Stethoscope, CreditCard, BedDouble, FlaskConical, Scan } from 'lucide-react';

interface Encounter {
  id: string;
  encounterNumber?: string;
  encounterType: string;
  status: string;
  temporaryPatientRef?: string;
  chiefComplaint?: string;
  triageLevel?: string;
  createdAt?: string;
}

interface Vital {
  id: string;
  temperatureC?: number;
  heartRateBpm?: number;
  systolicBp?: number;
  diastolicBp?: number;
  spo2Percent?: number;
  isCritical?: boolean;
  recordedAt?: string;
}

interface ClinicalNote {
  id: string;
  noteType: string;
  version?: number;
  subjective?: string;
  objective?: string;
  assessment?: string;
  plan?: string;
  content?: string;
  isSigned?: boolean;
}

interface DiagnosisItem {
  id: string;
  icd10Code: string;
  description: string;
  diagnosisType: string;
  isPrimary?: boolean;
  notes?: string;
}

interface MedOrderItem {
  id: string;
  drugName: string;
  genericName?: string;
  dose: number;
  doseUnit: string;
  route: string;
  frequency: string;
  durationDays?: number;
  quantity?: number;
  instructions?: string;
  status: string;
}

const DEFAULT_UUID = '00000000-0000-0000-0000-000000000001';

interface PatientLite {
  id: string;
  uhid: string;
  firstName: string;
  lastName: string;
  numericId?: number;
}

function getEncounterStatusChip(status: string): string {
  if (status === 'OPEN' || status === 'COMPLETED' || status === 'CLOSED') return 'chip ok';
  if (status === 'CANCELLED') return 'chip bad';
  return 'chip duty';
}

function getTriageChip(level: string): string {
  if (level === 'RED') return 'chip bad';
  if (level === 'GREEN') return 'chip ok';
  return 'chip warn';
}

interface EncounterFull extends Encounter {
  patientId?: string;
}

export default function EmrPage() {
  const { user } = useAuth();
  const [searchParams] = useSearchParams();
  const qc = useQueryClient();

  const lookupInputRef = useRef<HTMLInputElement>(null);
  const tempInputRef = useRef<HTMLInputElement>(null);
  const subjInputRef = useRef<HTMLTextAreaElement>(null);

  const [encounterId, setEncounterId] = useState('');
  const [lookupInput, setLookupInput] = useState('');
  const [lookingUp, setLookingUp] = useState(false);
  const [matchedPatient, setMatchedPatient] = useState<PatientLite | null>(null);
  const [patientEncounters, setPatientEncounters] = useState<Encounter[]>([]);
  const [err, setErr] = useState('');
  const [info, setInfo] = useState('');

  const canWriteEmr = hasAnyRole(user?.roles, [
    'HOSPITAL_ADMIN', 'DOCTOR', 'ATTENDING_PHYSICIAN', 'SENIOR_CLINICIAN', 'RESIDENT', 'SURGEON',
    'MEDICAL_DIRECTOR', 'MEDICAL_SUPERINTENDENT', 'NURSE', 'EMERGENCY', 'ICU_STAFF', 'OT_COORDINATOR', 'RECEPTIONIST',
  ]);
  const canPrescribe = hasAnyRole(user?.roles, [
    'HOSPITAL_ADMIN', 'DOCTOR', 'ATTENDING_PHYSICIAN', 'SENIOR_CLINICIAN', 'RESIDENT', 'SURGEON',
    'MEDICAL_DIRECTOR', 'MEDICAL_SUPERINTENDENT', 'ICU_STAFF',
  ]);
  const canAdministerMar = hasAnyRole(user?.roles, [
    'HOSPITAL_ADMIN', 'NURSE', 'ICU_STAFF', 'EMERGENCY', 'DOCTOR', 'ATTENDING_PHYSICIAN', 'SENIOR_CLINICIAN', 'RESIDENT',
  ]);

  const { data: quickPatientsPage } = useQuery<{ content: PatientLite[] }>({
    queryKey: ['emr-quick-patients'],
    queryFn: () => patientApi.search('', 0, 6),
    staleTime: 20_000,
    retry: false,
  });
  const quickPatients = quickPatientsPage?.content ?? [];

  // Open encounter state
  const [encForm, setEncForm] = useState({
    patientId: '',
    departmentId: '2',
    encounterType: 'EMERGENCY',
    chiefComplaint: '',
    triageLevel: 'YELLOW',
  });

  // Record vitals state
  const [vitalForm, setVitalForm] = useState({
    temperatureC: '37.0',
    heartRateBpm: '78',
    systolicBp: '120',
    diastolicBp: '80',
    spo2Percent: '98',
  });

  // Clinical note state
  const [noteForm, setNoteForm] = useState({
    noteType: 'SOAP',
    subjective: '',
    objective: '',
    assessment: '',
    plan: '',
  });

  const [diagForm, setDiagForm] = useState({
    icd10Code: '',
    description: '',
    diagnosisType: 'PROVISIONAL',
    isPrimary: true,
    notes: '',
  });

  const [medForm, setMedForm] = useState({
    drugName: '',
    genericName: '',
    dose: '500',
    doseUnit: 'mg',
    route: 'ORAL',
    frequency: 'BD',
    durationDays: '5',
    quantity: '10',
    instructions: '',
  });

  const { data: encounter, isLoading: loadingEnc, isError: encIsError, error: encError } = useQuery<EncounterFull>({
    queryKey: ['emr-encounter', encounterId],
    queryFn: () => emrApi.getEncounter(encounterId),
    enabled: isUuid(encounterId),
    retry: false,
  });

  const { data: vitals = [], isLoading: loadingVitals } = useQuery<Vital[]>({
    queryKey: ['emr-vitals', encounterId],
    queryFn: () => emrApi.getVitals(encounterId),
    enabled: isUuid(encounterId),
    retry: false,
  });

  const { data: notes = [], isLoading: loadingNotes } = useQuery<ClinicalNote[]>({
    queryKey: ['emr-notes', encounterId],
    queryFn: () => emrApi.getNotes(encounterId),
    enabled: isUuid(encounterId),
    retry: false,
  });

  const { data: diagnoses = [] } = useQuery<DiagnosisItem[]>({
    queryKey: ['emr-diagnoses', encounterId],
    queryFn: () => emrApi.getDiagnoses(encounterId),
    enabled: isUuid(encounterId),
    retry: false,
  });

  const { data: medOrders = [] } = useQuery<MedOrderItem[]>({
    queryKey: ['emr-med-orders', encounterId],
    queryFn: () => emrApi.getMedicationOrders(encounterId),
    enabled: isUuid(encounterId),
    retry: false,
  });

  const extractErr = (e: unknown, fallback = 'EMR request failed') => {
    const ex = e as { response?: { status?: number; data?: { message?: string; detail?: string; error?: string } }; message?: string };
    if (ex?.response?.status === 403) {
      return ex?.response?.data?.detail ?? ex?.response?.data?.error ?? 'Access denied for this role. Switch to Doctor, Nurse, Emergency, or Admin to modify EMR.';
    }
    return ex?.response?.data?.message ?? ex?.response?.data?.detail ?? ex?.response?.data?.error ?? ex?.message ?? fallback;
  };

  const onErr = (e: unknown) => {
    setErr(extractErr(e));
    setInfo('');
  };

  const runSmartLookup = async (rawQuery: string) => {
    const q = rawQuery.trim();
    setErr('');
    setInfo('');
    if (!q) {
      setEncounterId('');
      setMatchedPatient(null);
      setPatientEncounters([]);
      return;
    }
    if (isUuid(q)) {
      setMatchedPatient(null);
      setPatientEncounters([]);
      setEncounterId(q);
      return;
    }
    setLookingUp(true);
    try {
      const p = await resolvePatientByQuery(q);
      setMatchedPatient(p);
      setEncForm((prev) => ({ ...prev, patientId: p.uhid }));
      const list: Encounter[] = await emrApi.getPatientEncounters(p.id);
      setPatientEncounters(Array.isArray(list) ? list : []);
      if (Array.isArray(list) && list.length > 0) {
        setEncounterId(list[0].id);
        setInfo(`Loaded ${list.length} encounter(s) for ${p.firstName} ${p.lastName} (${p.uhid}).`);
      } else {
        setEncounterId('');
        setInfo(`Found ${p.firstName} ${p.lastName} (${p.uhid}) — no EMR encounters yet. Use "Open new encounter" on the left to start one.`);
      }
    } catch (e) {
      setMatchedPatient(null);
      setPatientEncounters([]);
      setEncounterId('');
      setErr(extractErr(e, `Could not find patient or encounter matching "${q}".`));
    } finally {
      setLookingUp(false);
    }
  };

  useEffect(() => {
    const initialQ = searchParams.get('encounterId') || searchParams.get('uhid') || searchParams.get('patientId');
    if (initialQ) {
      setLookupInput(initialQ);
      void runSmartLookup(initialQ);
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [searchParams]);

  const openEncMut = useMutation({
    mutationFn: async (e: React.FormEvent) => {
      e.preventDefault();
      let resolvedPatientUuid: string | undefined;
      const rawPid = encForm.patientId.trim();
      if (rawPid) {
        const resolved = await resolvePatientByQuery(rawPid);
        resolvedPatientUuid = resolved.id;
        setMatchedPatient(resolved);
      }
      return emrApi.openEncounter({
        branchId: toBranchUuid(user?.branchId),
        departmentId: encForm.departmentId,
        patientId: resolvedPatientUuid,
        attendingDoctorId: user?.uuid || DEFAULT_UUID,
        encounterType: encForm.encounterType,
        chiefComplaint: encForm.chiefComplaint || undefined,
        triageLevel: encForm.triageLevel || undefined,
      });
    },
    onSuccess: (created: Encounter) => {
      setErr('');
      setEncounterId(created.id);
      setLookupInput(matchedPatient?.uhid || created.id);
      setPatientEncounters((prev) => [created, ...prev.filter((p) => p.id !== created.id)]);
      setInfo(`Encounter opened: ${created.encounterNumber ?? created.id}${created.temporaryPatientRef ? ` (${created.temporaryPatientRef})` : ''}`);
      setEncForm({ ...encForm, chiefComplaint: '' });
    },
    onError: onErr,
  });

  const vitalMut = useMutation({
    mutationFn: (e: React.FormEvent) => {
      e.preventDefault();
      return emrApi.recordVitals({
        encounterId,
        recordedBy: user?.uuid || DEFAULT_UUID,
        temperatureC: Number(vitalForm.temperatureC),
        heartRateBpm: Number(vitalForm.heartRateBpm),
        systolicBp: Number(vitalForm.systolicBp),
        diastolicBp: Number(vitalForm.diastolicBp),
        spo2Percent: Number(vitalForm.spo2Percent),
      });
    },
    onSuccess: () => {
      setErr('');
      setInfo('Vitals recorded.');
      qc.invalidateQueries({ queryKey: ['emr-vitals', encounterId] });
    },
    onError: onErr,
  });

  const noteMut = useMutation({
    mutationFn: (e: React.FormEvent) => {
      e.preventDefault();
      return emrApi.createNote({
        encounterId,
        authorId: user?.uuid || DEFAULT_UUID,
        noteType: noteForm.noteType,
        subjective: noteForm.subjective || undefined,
        objective: noteForm.objective || undefined,
        assessment: noteForm.assessment || undefined,
        plan: noteForm.plan || undefined,
      });
    },
    onSuccess: () => {
      setErr('');
      setInfo('Clinical note saved.');
      setNoteForm({ noteType: 'SOAP', subjective: '', objective: '', assessment: '', plan: '' });
      qc.invalidateQueries({ queryKey: ['emr-notes', encounterId] });
    },
    onError: onErr,
  });

  const signNoteMut = useMutation({
    mutationFn: (noteId: string) =>
      emrApi.signNote(noteId, {
        signerId: user?.uuid || DEFAULT_UUID,
        signerRole: user?.roles?.[0] ?? 'DOCTOR',
      }),
    onSuccess: () => {
      setErr('');
      setInfo('Clinical note digitally signed.');
      qc.invalidateQueries({ queryKey: ['emr-notes', encounterId] });
    },
    onError: onErr,
  });

  const closeEncMut = useMutation({
    mutationFn: () => emrApi.closeEncounter(encounterId, user?.uuid || DEFAULT_UUID),
    onSuccess: (closed: Encounter) => {
      setErr('');
      setInfo('Encounter closed.');
      setPatientEncounters((prev) => prev.map((e) => (e.id === closed.id ? closed : e)));
      qc.invalidateQueries({ queryKey: ['emr-encounter', encounterId] });
    },
    onError: onErr,
  });

  const diagMut = useMutation({
    mutationFn: (e: React.FormEvent) => {
      e.preventDefault();
      return emrApi.addDiagnosis({
        encounterId,
        patientId: encounter?.patientId ?? matchedPatient?.id ?? undefined,
        icd10Code: diagForm.icd10Code.trim().toUpperCase(),
        description: diagForm.description.trim(),
        diagnosisType: diagForm.diagnosisType,
        isPrimary: diagForm.isPrimary,
        diagnosedBy: user?.uuid || DEFAULT_UUID,
        notes: diagForm.notes.trim() || undefined,
      });
    },
    onSuccess: () => {
      setErr('');
      setInfo('Diagnosis added to clinical chart.');
      setDiagForm({ icd10Code: '', description: '', diagnosisType: 'PROVISIONAL', isPrimary: false, notes: '' });
      qc.invalidateQueries({ queryKey: ['emr-diagnoses', encounterId] });
    },
    onError: onErr,
  });

  const medOrderMut = useMutation({
    mutationFn: (e: React.FormEvent) => {
      e.preventDefault();
      return emrApi.createMedicationOrder({
        encounterId,
        patientId: encounter?.patientId ?? matchedPatient?.id ?? undefined,
        drugName: medForm.drugName.trim(),
        genericName: medForm.genericName.trim() || undefined,
        dose: Number(medForm.dose),
        doseUnit: medForm.doseUnit.trim(),
        route: medForm.route,
        frequency: medForm.frequency.trim(),
        durationDays: Number(medForm.durationDays) || undefined,
        quantity: Number(medForm.quantity) || undefined,
        instructions: medForm.instructions.trim() || undefined,
        orderedBy: user?.uuid || DEFAULT_UUID,
      });
    },
    onSuccess: () => {
      setErr('');
      setInfo('Medication order recorded in EMR.');
      setMedForm({ ...medForm, drugName: '', genericName: '', instructions: '' });
      qc.invalidateQueries({ queryKey: ['emr-med-orders', encounterId] });
    },
    onError: onErr,
  });

  const medStatusMut = useMutation({
    mutationFn: ({ id, action }: { id: string; action: 'hold' | 'discontinue' }) =>
      action === 'hold'
        ? emrApi.holdMedicationOrder(id, user?.uuid || DEFAULT_UUID, 'Clinical hold')
        : emrApi.discontinueMedicationOrder(id, user?.uuid || DEFAULT_UUID, 'Discontinued by clinician'),
    onSuccess: () => {
      setErr('');
      setInfo('Medication order status updated.');
      qc.invalidateQueries({ queryKey: ['emr-med-orders', encounterId] });
    },
    onError: onErr,
  });

  const marAdminMut = useMutation({
    mutationFn: (order: MedOrderItem) =>
      emrApi.recordMedAdministration({
        encounterId,
        medicationOrderId: order.id,
        scheduledAt: new Date().toISOString(),
        administeredAt: new Date().toISOString(),
        administeredBy: user?.uuid || DEFAULT_UUID,
        doseGiven: order.dose,
        doseUnit: order.doseUnit,
        status: 'ADMINISTERED',
        notes: 'Administered via EMR MAR',
      }),
    onSuccess: () => {
      setErr('');
      setInfo('MAR medication administration recorded.');
    },
    onError: onErr,
  });

  return (
    <>
      <section className="hero">
        <div className="hero-inner">
          <div className="crumb">Home / EMR</div>
          <div className="eyebrow">Clinical Chart</div>
          <h1>Electronic Medical Records</h1>
          <p>Open clinical encounters, chart vitals and author clinical notes.</p>
        </div>
      </section>

      <div className="page space-y-6">
        {/* Encounter / Patient Lookup Bar */}
        <div className="space-y-2.5">
          <form
            className="flex flex-wrap items-end gap-3"
            onSubmit={(e) => {
              e.preventDefault();
              void runSmartLookup(lookupInput);
            }}
          >
            <div className="field flex-1 min-w-[240px] max-w-[480px]">
              <label htmlFor="emr-lookup-uuid">Patient UHID / Name or Encounter UUID</label>
              <div className="relative">
                <Search
                  size={16}
                  strokeWidth={1.75}
                  className="pointer-events-none absolute left-3 top-1/2 -translate-y-1/2"
                  style={{ color: 'var(--muted)' }}
                />
                <input
                  ref={lookupInputRef}
                  id="emr-lookup-uuid"
                  aria-label="Patient UHID, Name, or Encounter UUID"
                  style={{ paddingLeft: '36px' }}
                  placeholder="Enter patient UHID, name, or encounter UUID..."
                  value={lookupInput}
                  onChange={(e) => setLookupInput(e.target.value)}
                />
              </div>
            </div>

            <button className="btn" type="submit" disabled={lookingUp}>
              {lookingUp ? 'Searching…' : 'Load encounter'}
            </button>

            {(encounterId || matchedPatient || lookupInput) && (
              <button
                type="button"
                className="btn ghost"
                onClick={() => {
                  setLookupInput('');
                  setEncounterId('');
                  setMatchedPatient(null);
                  setPatientEncounters([]);
                  setErr('');
                  setInfo('');
                }}
              >
                Clear
              </button>
            )}
          </form>

          {quickPatients.length > 0 && (
            <div className="flex flex-wrap items-center gap-2 text-xs">
              <span style={{ color: 'var(--muted)' }}>Quick select patient:</span>
              {quickPatients.map((qp) => (
                <button
                  key={qp.id}
                  type="button"
                  className={matchedPatient?.id === qp.id ? 'chip ok cursor-pointer' : 'chip duty cursor-pointer'}
                  onClick={() => {
                    setLookupInput(qp.uhid);
                    void runSmartLookup(qp.uhid);
                  }}
                >
                  {qp.uhid} · {qp.firstName} {qp.lastName}
                </button>
              ))}
            </div>
          )}

          {patientEncounters.length > 0 && (
            <div className="flex flex-wrap items-center gap-2 text-xs">
              <span style={{ color: 'var(--muted)' }}>
                Encounters for {matchedPatient?.firstName} {matchedPatient?.lastName}:
              </span>
              {patientEncounters.map((enc) => (
                <button
                  key={enc.id}
                  type="button"
                  className={encounterId === enc.id ? 'chip ok cursor-pointer' : 'chip warn cursor-pointer'}
                  onClick={() => {
                    setErr('');
                    setEncounterId(enc.id);
                  }}
                >
                  {enc.encounterNumber || enc.id.slice(0, 8)} · {enc.encounterType} ({enc.status})
                </button>
              ))}
            </div>
          )}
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

        <div className="grid grid-cols-1 lg:grid-cols-12 gap-5 items-start">
          {/* Open Encounter */}
          <form className="card lg:col-span-4 space-y-3" onSubmit={(e) => openEncMut.mutate(e)}>
            <div className="flex items-center justify-between gap-2 pb-3" style={{ borderBottom: '1px solid var(--line)' }}>
              <h2 className="text-[17px] font-medium m-0 flex items-center gap-2">
                <Plus size={16} strokeWidth={1.75} style={{ color: 'var(--green-700)' }} />
                Open new encounter
              </h2>
              <span className="tag">Intake</span>
            </div>

            <div className="field">
              <label htmlFor="emr-patient-uuid">Patient UHID or UUID (optional for EMERGENCY)</label>
              <input
                id="emr-patient-uuid"
                placeholder="Patient UHID, name, or UUID"
                value={encForm.patientId}
                onChange={(e) => setEncForm({ ...encForm, patientId: e.target.value })}
              />
            </div>

            <div className="grid grid-cols-2 gap-3">
              <div className="field">
                <label htmlFor="emr-enc-type">Encounter type</label>
                <select
                  id="emr-enc-type"
                  value={encForm.encounterType}
                  onChange={(e) => setEncForm({ ...encForm, encounterType: e.target.value })}
                >
                  {['EMERGENCY', 'OPD', 'IPD', 'DAYCARE', 'TELEMEDICINE'].map((t) => (
                    <option key={t} value={t}>
                      {t}
                    </option>
                  ))}
                </select>
              </div>
              <div className="field">
                <label htmlFor="emr-triage">Triage</label>
                <select
                  id="emr-triage"
                  value={encForm.triageLevel}
                  onChange={(e) => setEncForm({ ...encForm, triageLevel: e.target.value })}
                >
                  {['RED', 'YELLOW', 'GREEN'].map((t) => (
                    <option key={t} value={t}>
                      {t} Triage
                    </option>
                  ))}
                </select>
              </div>
            </div>

            <div className="field">
              <label htmlFor="emr-dept-id">Department ID *</label>
              <input
                id="emr-dept-id"
                placeholder="Department ID"
                value={encForm.departmentId}
                onChange={(e) => setEncForm({ ...encForm, departmentId: e.target.value })}
                required
              />
            </div>

            <div className="field">
              <label htmlFor="emr-complaint">Chief complaint</label>
              <textarea
                id="emr-complaint"
                rows={2}
                placeholder="Primary reason for clinical encounter"
                value={encForm.chiefComplaint}
                onChange={(e) => setEncForm({ ...encForm, chiefComplaint: e.target.value })}
              />
            </div>

            {!canWriteEmr ? (
              <p className="text-xs m-0" style={{ color: 'var(--muted)' }}>
                Read-only role ({user?.roles?.join(', ')}): look up patient encounters by UHID/name above; switch to Doctor, Nurse, Emergency, Reception, or Admin to open encounters.
              </p>
            ) : (
              <button type="submit" className="btn w-full" disabled={openEncMut.isPending}>
                {openEncMut.isPending ? 'Opening encounter…' : 'Open encounter'}
              </button>
            )}
          </form>

          {/* Active Encounter Chart */}
          <div className="lg:col-span-8 flex flex-col gap-4">
            {!encounterId ? (
              <section className="card">
                <div className="empty-mint space-y-3">
                  <p className="text-sm m-0" style={{ color: 'var(--muted)' }}>
                    Search by patient UHID, name, or encounter UUID above, or open a new encounter on the left.
                  </p>
                  <button
                    type="button"
                    className="btn ghost"
                    onClick={() => lookupInputRef.current?.focus()}
                  >
                    <Search size={15} strokeWidth={1.75} />
                    Search by UHID or UUID
                  </button>
                </div>
              </section>
            ) : loadingEnc ? (
              <section className="card space-y-3" aria-label="Loading encounter">
                <div className="skeleton-mint h-[28px] w-1/2" />
                <div className="skeleton-mint h-[56px] w-full" />
                <div className="skeleton-mint h-[120px] w-full" />
              </section>
            ) : encIsError ? (
              <section className="card">
                <div className="empty-mint space-y-3">
                  <p className="text-sm m-0" style={{ color: 'var(--alert)' }}>
                    {extractErr(encError, `Could not load encounter "${encounterId}".`)}
                  </p>
                  <button
                    type="button"
                    className="btn ghost"
                    onClick={() => {
                      setLookupInput('');
                      setEncounterId('');
                      setErr('');
                    }}
                  >
                    Clear lookup
                  </button>
                </div>
              </section>
            ) : encounter ? (
              <>
                {/* Encounter Summary */}
                <section className="card flex flex-wrap items-center justify-between gap-4">
                  <div className="space-y-2 min-w-0">
                    <div className="flex flex-wrap items-center gap-2">
                      <span className="font-mono text-xs break-all font-semibold" style={{ color: 'var(--green-700)' }}>
                        {encounter.id}
                      </span>
                      <span className="chip duty">{encounter.encounterType}</span>
                      <span className={getEncounterStatusChip(encounter.status)}>{encounter.status}</span>
                      {encounter.triageLevel && (
                        <span className={getTriageChip(encounter.triageLevel)}>{encounter.triageLevel}</span>
                      )}
                    </div>
                    <p className="text-[15px] m-0" style={{ color: 'var(--ink)' }}>
                      {encounter.chiefComplaint || 'No chief complaint logged'}
                      {encounter.temporaryPatientRef && (
                        <span style={{ color: 'var(--muted)' }}>{` · Temp Ref: ${encounter.temporaryPatientRef}`}</span>
                      )}
                    </p>
                  </div>

                  <div className="flex flex-wrap items-center gap-2">
                    {canAccessRoute(user?.roles, '/lab') && (
                      <Link
                        to={`/lab?patientId=${toNumericId(encounter.patientId ?? matchedPatient?.id, matchedPatient?.uhid)}&uhid=${encodeURIComponent(matchedPatient?.uhid || '')}`}
                        className="btn ghost text-xs"
                      >
                        <FlaskConical size={14} strokeWidth={1.75} /> Lab Order
                      </Link>
                    )}
                    {canAccessRoute(user?.roles, '/radiology') && (
                      <Link
                        to={`/radiology?patientId=${toNumericId(encounter.patientId ?? matchedPatient?.id, matchedPatient?.uhid)}&uhid=${encodeURIComponent(matchedPatient?.uhid || '')}`}
                        className="btn ghost text-xs"
                      >
                        <Scan size={14} strokeWidth={1.75} /> Radiology
                      </Link>
                    )}
                    {canAccessRoute(user?.roles, '/billing') && (
                      <Link
                        to={`/billing?encounterId=${encodeURIComponent(encounter.id)}&patientId=${encodeURIComponent(encounter.patientId ?? matchedPatient?.id ?? '')}`}
                        className="btn ghost text-xs"
                      >
                        <CreditCard size={14} strokeWidth={1.75} /> Billing
                      </Link>
                    )}
                    {canAccessRoute(user?.roles, '/ipd') && (encounter.patientId || matchedPatient?.id) && (
                      <Link
                        to={`/ipd?patientId=${encodeURIComponent(encounter.patientId ?? matchedPatient?.id ?? '')}&uhid=${encodeURIComponent(matchedPatient?.uhid || '')}`}
                        className="btn ghost text-xs"
                      >
                        <BedDouble size={14} strokeWidth={1.75} /> Admit IPD
                      </Link>
                    )}
                    {encounter.status !== 'CLOSED' && encounter.status !== 'CANCELLED' && (
                      <button
                        type="button"
                        className="btn ghost"
                        onClick={() => closeEncMut.mutate()}
                        disabled={closeEncMut.isPending}
                      >
                        {closeEncMut.isPending ? 'Closing…' : 'Close encounter'}
                      </button>
                    )}
                  </div>
                </section>

                {/* Vitals */}
                <section className="card space-y-4">
                  <div className="flex flex-wrap items-center justify-between gap-2 pb-3" style={{ borderBottom: '1px solid var(--line)' }}>
                    <h2 className="text-[17px] font-medium m-0 flex items-center gap-2">
                      <HeartPulse size={16} strokeWidth={1.75} style={{ color: 'var(--alert)' }} />
                      Vitals ({vitals.length})
                    </h2>
                    <span className="tag">Observations</span>
                  </div>

                  <form className="grid grid-cols-2 sm:grid-cols-6 gap-3 items-end" onSubmit={(e) => vitalMut.mutate(e)}>
                    <div className="field">
                      <label htmlFor="v-temp">Temp °C</label>
                      <input
                        ref={tempInputRef}
                        id="v-temp"
                        type="number"
                        step="0.1"
                        placeholder="37.0"
                        value={vitalForm.temperatureC}
                        onChange={(e) => setVitalForm({ ...vitalForm, temperatureC: e.target.value })}
                      />
                    </div>
                    <div className="field">
                      <label htmlFor="v-hr">HR bpm</label>
                      <input
                        id="v-hr"
                        type="number"
                        placeholder="78"
                        value={vitalForm.heartRateBpm}
                        onChange={(e) => setVitalForm({ ...vitalForm, heartRateBpm: e.target.value })}
                      />
                    </div>
                    <div className="field">
                      <label htmlFor="v-sys">Systolic</label>
                      <input
                        id="v-sys"
                        type="number"
                        placeholder="120"
                        value={vitalForm.systolicBp}
                        onChange={(e) => setVitalForm({ ...vitalForm, systolicBp: e.target.value })}
                      />
                    </div>
                    <div className="field">
                      <label htmlFor="v-dia">Diastolic</label>
                      <input
                        id="v-dia"
                        type="number"
                        placeholder="80"
                        value={vitalForm.diastolicBp}
                        onChange={(e) => setVitalForm({ ...vitalForm, diastolicBp: e.target.value })}
                      />
                    </div>
                    <div className="field">
                      <label htmlFor="v-spo2">SpO2 %</label>
                      <input
                        id="v-spo2"
                        type="number"
                        placeholder="98"
                        value={vitalForm.spo2Percent}
                        onChange={(e) => setVitalForm({ ...vitalForm, spo2Percent: e.target.value })}
                      />
                    </div>
                    <button type="submit" className="btn col-span-2 sm:col-span-1 w-full" disabled={vitalMut.isPending}>
                      {vitalMut.isPending ? 'Saving…' : 'Record'}
                    </button>
                  </form>

                  {loadingVitals ? (
                    <div className="space-y-2" aria-label="Loading vitals">
                      <div className="skeleton-mint h-[44px] w-full" />
                      <div className="skeleton-mint h-[44px] w-full" />
                    </div>
                  ) : vitals.length === 0 ? (
                    <div className="empty-mint flex flex-wrap items-center justify-between gap-3 text-left">
                      <p className="text-sm m-0" style={{ color: 'var(--muted)' }}>
                        No vitals recorded for this encounter yet.
                      </p>
                      <button
                        type="button"
                        className="btn ghost"
                        onClick={() => tempInputRef.current?.focus()}
                      >
                        Enter vitals
                      </button>
                    </div>
                  ) : (
                    <div className="t-wrap">
                      <table className="t">
                        <thead>
                          <tr>
                            <th>Temp</th>
                            <th>Heart rate</th>
                            <th>BP</th>
                            <th>SpO2</th>
                            <th>Status</th>
                          </tr>
                        </thead>
                        <tbody>
                          {vitals.map((v) => (
                            <tr key={v.id}>
                              <td className="tabular-nums">{v.temperatureC ?? '—'}°C</td>
                              <td className="tabular-nums">{v.heartRateBpm ?? '—'} bpm</td>
                              <td className="tabular-nums">
                                {v.systolicBp ?? '—'}/{v.diastolicBp ?? '—'}
                              </td>
                              <td className="tabular-nums">{v.spo2Percent ?? '—'}%</td>
                              <td>
                                {v.isCritical ? (
                                  <span className="chip bad">CRITICAL</span>
                                ) : (
                                  <span className="chip ok">Normal</span>
                                )}
                              </td>
                            </tr>
                          ))}
                        </tbody>
                      </table>
                    </div>
                  )}
                </section>

                {/* Clinical Notes */}
                <section className="card space-y-4">
                  <div className="flex flex-wrap items-center justify-between gap-2 pb-3" style={{ borderBottom: '1px solid var(--line)' }}>
                    <h2 className="text-[17px] font-medium m-0 flex items-center gap-2">
                      <FileText size={16} strokeWidth={1.75} style={{ color: 'var(--green-700)' }} />
                      Clinical notes ({notes.length})
                    </h2>
                    <span className="tag">SOAP / Progress</span>
                  </div>

                  <form className="space-y-3" onSubmit={(e) => noteMut.mutate(e)}>
                    <div className="field w-full sm:w-56">
                      <label htmlFor="emr-note-type">Note type</label>
                      <select
                        id="emr-note-type"
                        value={noteForm.noteType}
                        onChange={(e) => setNoteForm({ ...noteForm, noteType: e.target.value })}
                      >
                        {['SOAP', 'PROGRESS', 'CONSULTATION', 'NURSING', 'EMERGENCY', 'DISCHARGE_SUMMARY'].map((t) => (
                          <option key={t} value={t}>
                            {t}
                          </option>
                        ))}
                      </select>
                    </div>

                    <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                      <div className="field">
                        <label htmlFor="emr-note-s">Subjective</label>
                        <textarea
                          ref={subjInputRef}
                          id="emr-note-s"
                          aria-label="Subjective"
                          rows={2}
                          placeholder="Patient symptoms & history"
                          value={noteForm.subjective}
                          onChange={(e) => setNoteForm({ ...noteForm, subjective: e.target.value })}
                        />
                      </div>
                      <div className="field">
                        <label htmlFor="emr-note-o">Objective</label>
                        <textarea
                          id="emr-note-o"
                          aria-label="Objective"
                          rows={2}
                          placeholder="Exam findings & measurements"
                          value={noteForm.objective}
                          onChange={(e) => setNoteForm({ ...noteForm, objective: e.target.value })}
                        />
                      </div>
                      <div className="field">
                        <label htmlFor="emr-note-a">Assessment</label>
                        <textarea
                          id="emr-note-a"
                          aria-label="Assessment"
                          rows={2}
                          placeholder="Clinical impression / diagnosis"
                          value={noteForm.assessment}
                          onChange={(e) => setNoteForm({ ...noteForm, assessment: e.target.value })}
                        />
                      </div>
                      <div className="field">
                        <label htmlFor="emr-note-p">Plan</label>
                        <textarea
                          id="emr-note-p"
                          aria-label="Plan"
                          rows={2}
                          placeholder="Treatment & follow-up plan"
                          value={noteForm.plan}
                          onChange={(e) => setNoteForm({ ...noteForm, plan: e.target.value })}
                        />
                      </div>
                    </div>

                    <button type="submit" className="btn" disabled={noteMut.isPending}>
                      {noteMut.isPending ? 'Saving note…' : 'Save note'}
                    </button>
                  </form>

                  {loadingNotes ? (
                    <div className="space-y-2" aria-label="Loading notes">
                      <div className="skeleton-mint h-[88px] w-full" />
                    </div>
                  ) : notes.length === 0 ? (
                    <div className="empty-mint flex flex-wrap items-center justify-between gap-3 text-left">
                      <p className="text-sm m-0" style={{ color: 'var(--muted)' }}>
                        No clinical notes recorded for this encounter yet.
                      </p>
                      <button
                        type="button"
                        className="btn ghost"
                        onClick={() => subjInputRef.current?.focus()}
                      >
                        Write first note
                      </button>
                    </div>
                  ) : (
                    <div className="space-y-3">
                      {notes.map((n) => (
                        <div
                          key={n.id}
                          className="p-4 text-sm space-y-2"
                          style={{
                            borderRadius: 'var(--radius)',
                            background: 'var(--mint-50)',
                            border: '1px solid var(--line)',
                          }}
                        >
                          <div className="flex flex-wrap items-center justify-between gap-2">
                            <span className="chip duty">
                              {n.noteType} v{n.version ?? 1}
                            </span>
                            <div className="flex items-center gap-2">
                              <span className={n.isSigned ? 'chip ok' : 'chip warn'}>
                                {n.isSigned ? 'Signed' : 'Draft'}
                              </span>
                              {!n.isSigned && (
                                <button
                                  type="button"
                                  className="btn ghost text-[13px]"
                                  style={{ minHeight: '30px', padding: '0 10px' }}
                                  onClick={() => signNoteMut.mutate(n.id)}
                                  disabled={signNoteMut.isPending}
                                >
                                  Sign note
                                </button>
                              )}
                            </div>
                          </div>
                          {n.subjective && (
                            <p className="m-0">
                              <b>S:</b> {n.subjective}
                            </p>
                          )}
                          {n.objective && (
                            <p className="m-0">
                              <b>O:</b> {n.objective}
                            </p>
                          )}
                          {n.assessment && (
                            <p className="m-0">
                              <b>A:</b> {n.assessment}
                            </p>
                          )}
                          {n.plan && (
                            <p className="m-0">
                              <b>P:</b> {n.plan}
                            </p>
                          )}
                        </div>
                      ))}
                    </div>
                  )}
                </section>

                {/* Diagnoses (ICD-10) */}
                <section className="card space-y-4">
                  <div className="flex flex-wrap items-center justify-between gap-2 pb-3" style={{ borderBottom: '1px solid var(--line)' }}>
                    <h2 className="text-[17px] font-medium m-0 flex items-center gap-2">
                      <Stethoscope size={16} strokeWidth={1.75} style={{ color: 'var(--green-700)' }} />
                      Diagnoses ({diagnoses.length})
                    </h2>
                    <span className="tag">ICD-10</span>
                  </div>

                  {canWriteEmr && (
                    <form className="grid grid-cols-1 sm:grid-cols-6 gap-3 items-end" onSubmit={(e) => diagMut.mutate(e)}>
                      <div className="field">
                        <label htmlFor="diag-code">ICD-10 Code *</label>
                        <input
                          id="diag-code"
                          placeholder="e.g. J06.9"
                          value={diagForm.icd10Code}
                          onChange={(e) => setDiagForm({ ...diagForm, icd10Code: e.target.value })}
                          required
                        />
                      </div>
                      <div className="field sm:col-span-2">
                        <label htmlFor="diag-desc">Description *</label>
                        <input
                          id="diag-desc"
                          placeholder="Diagnosis description"
                          value={diagForm.description}
                          onChange={(e) => setDiagForm({ ...diagForm, description: e.target.value })}
                          required
                        />
                      </div>
                      <div className="field">
                        <label htmlFor="diag-type">Type</label>
                        <select
                          id="diag-type"
                          value={diagForm.diagnosisType}
                          onChange={(e) => setDiagForm({ ...diagForm, diagnosisType: e.target.value })}
                        >
                          {['PROVISIONAL', 'FINAL', 'DIFFERENTIAL', 'ADMISSION', 'DISCHARGE'].map((t) => (
                            <option key={t} value={t}>{t}</option>
                          ))}
                        </select>
                      </div>
                      <label className="flex items-center gap-2 text-xs h-[40px] cursor-pointer">
                        <input
                          type="checkbox"
                          checked={diagForm.isPrimary}
                          onChange={(e) => setDiagForm({ ...diagForm, isPrimary: e.target.checked })}
                        />
                        Primary
                      </label>
                      <button type="submit" className="btn w-full" disabled={diagMut.isPending}>
                        {diagMut.isPending ? 'Adding…' : 'Add'}
                      </button>
                    </form>
                  )}

                  {diagnoses.length > 0 && (
                    <div className="t-wrap">
                      <table className="t">
                        <thead>
                          <tr>
                            <th>Code</th>
                            <th>Description</th>
                            <th>Type</th>
                            <th>Primary</th>
                          </tr>
                        </thead>
                        <tbody>
                          {diagnoses.map((d) => (
                            <tr key={d.id}>
                              <td className="font-mono font-medium">{d.icd10Code}</td>
                              <td>{d.description}</td>
                              <td><span className="chip duty">{d.diagnosisType}</span></td>
                              <td>{d.isPrimary ? <span className="chip ok">Primary</span> : '—'}</td>
                            </tr>
                          ))}
                        </tbody>
                      </table>
                    </div>
                  )}
                </section>

                {/* Medication Orders (CPOE + MAR) */}
                <section className="card space-y-4">
                  <div className="flex flex-wrap items-center justify-between gap-2 pb-3" style={{ borderBottom: '1px solid var(--line)' }}>
                    <h2 className="text-[17px] font-medium m-0 flex items-center gap-2">
                      <Pill size={16} strokeWidth={1.75} style={{ color: 'var(--green-700)' }} />
                      Prescriptions &amp; Medication Orders ({medOrders.length})
                    </h2>
                    <span className="tag">CPOE / MAR</span>
                  </div>

                  {canPrescribe && (
                    <form className="grid grid-cols-2 sm:grid-cols-6 gap-3 items-end" onSubmit={(e) => medOrderMut.mutate(e)}>
                      <div className="field col-span-2">
                        <label htmlFor="med-drug">Drug Name *</label>
                        <input
                          id="med-drug"
                          placeholder="e.g. Paracetamol"
                          value={medForm.drugName}
                          onChange={(e) => setMedForm({ ...medForm, drugName: e.target.value })}
                          required
                        />
                      </div>
                      <div className="field">
                        <label htmlFor="med-dose">Dose *</label>
                        <input
                          id="med-dose"
                          type="number"
                          step="0.1"
                          value={medForm.dose}
                          onChange={(e) => setMedForm({ ...medForm, dose: e.target.value })}
                          required
                        />
                      </div>
                      <div className="field">
                        <label htmlFor="med-unit">Unit *</label>
                        <input
                          id="med-unit"
                          value={medForm.doseUnit}
                          onChange={(e) => setMedForm({ ...medForm, doseUnit: e.target.value })}
                          required
                        />
                      </div>
                      <div className="field">
                        <label htmlFor="med-route">Route</label>
                        <select
                          id="med-route"
                          value={medForm.route}
                          onChange={(e) => setMedForm({ ...medForm, route: e.target.value })}
                        >
                          {['ORAL', 'IV', 'IM', 'SC', 'TOPICAL', 'INHALATION', 'SUBLINGUAL'].map((r) => (
                            <option key={r} value={r}>{r}</option>
                          ))}
                        </select>
                      </div>
                      <div className="field">
                        <label htmlFor="med-freq">Frequency *</label>
                        <input
                          id="med-freq"
                          placeholder="OD / BD / TDS"
                          value={medForm.frequency}
                          onChange={(e) => setMedForm({ ...medForm, frequency: e.target.value })}
                          required
                        />
                      </div>
                      <div className="field">
                        <label htmlFor="med-days">Days</label>
                        <input
                          id="med-days"
                          type="number"
                          min={1}
                          value={medForm.durationDays}
                          onChange={(e) => setMedForm({ ...medForm, durationDays: e.target.value })}
                        />
                      </div>
                      <div className="field">
                        <label htmlFor="med-qty">Qty</label>
                        <input
                          id="med-qty"
                          type="number"
                          min={1}
                          value={medForm.quantity}
                          onChange={(e) => setMedForm({ ...medForm, quantity: e.target.value })}
                        />
                      </div>
                      <div className="field col-span-2 sm:col-span-3">
                        <label htmlFor="med-inst">Instructions</label>
                        <input
                          id="med-inst"
                          placeholder="After food, SOS fever..."
                          value={medForm.instructions}
                          onChange={(e) => setMedForm({ ...medForm, instructions: e.target.value })}
                        />
                      </div>
                      <button type="submit" className="btn col-span-2 sm:col-span-1 w-full" disabled={medOrderMut.isPending}>
                        {medOrderMut.isPending ? 'Saving…' : 'Prescribe'}
                      </button>
                    </form>
                  )}

                  {medOrders.length > 0 && (
                    <div className="t-wrap">
                      <table className="t">
                        <thead>
                          <tr>
                            <th>Drug</th>
                            <th>Regimen</th>
                            <th>Status</th>
                            <th className="text-right">Actions</th>
                          </tr>
                        </thead>
                        <tbody>
                          {medOrders.map((m) => (
                            <tr key={m.id}>
                              <td className="font-medium">{m.drugName}</td>
                              <td className="text-xs">
                                {m.dose} {m.doseUnit} · {m.route} · {m.frequency}
                                {m.durationDays ? ` · ${m.durationDays}d` : ''}
                              </td>
                              <td>
                                <span className={m.status === 'ACTIVE' ? 'chip ok' : m.status === 'ON_HOLD' ? 'chip warn' : 'chip bad'}>
                                  {m.status}
                                </span>
                              </td>
                              <td className="text-right">
                                <div className="inline-flex gap-1.5 justify-end">
                                  {m.status === 'ACTIVE' && canAdministerMar && (
                                    <button
                                      type="button"
                                      className="btn ghost text-xs px-2"
                                      onClick={() => marAdminMut.mutate(m)}
                                      disabled={marAdminMut.isPending}
                                    >
                                      MAR Given
                                    </button>
                                  )}
                                  {m.status === 'ACTIVE' && canPrescribe && (
                                    <>
                                      <button
                                        type="button"
                                        className="btn ghost text-xs px-2"
                                        onClick={() => medStatusMut.mutate({ id: m.id, action: 'hold' })}
                                      >
                                        Hold
                                      </button>
                                      <button
                                        type="button"
                                        className="btn ghost text-xs px-2"
                                        style={{ color: 'var(--alert)' }}
                                        onClick={() => medStatusMut.mutate({ id: m.id, action: 'discontinue' })}
                                      >
                                        Stop
                                      </button>
                                    </>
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
              </>
            ) : (
              <section className="card">
                <div className="empty-mint space-y-3">
                  <p className="text-sm m-0" style={{ color: 'var(--muted)' }}>
                    No encounter matched UUID “{encounterId}”.
                  </p>
                  <button
                    type="button"
                    className="btn ghost"
                    onClick={() => {
                      setLookupInput('');
                      setEncounterId('');
                      setErr('');
                    }}
                  >
                    Clear lookup
                  </button>
                </div>
              </section>
            )}
          </div>
        </div>
      </div>
    </>
  );
}
