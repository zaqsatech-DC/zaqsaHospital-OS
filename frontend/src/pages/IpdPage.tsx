import React, { useEffect, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { ipdApi } from '../lib/api';
import { isUuid, resolvePatientByQuery } from '../lib/ids';
import { useAuth } from '../contexts/AuthContext';
import { ServiceOfflineBanner } from '../components/ServiceOfflineBanner';
import { BedDouble, Plus, Search } from 'lucide-react';

interface BedRow {
  id: string;
  bedNumber?: string;
  bed_number?: string;
  roomNumber?: string;
  bedType?: string;
  wardName?: string;
  wardCode?: string;
  status?: string;
  hasOxygen?: boolean;
  hasVentilator?: boolean;
  hasMonitor?: boolean;
}

interface WardSummary {
  wardId: string;
  wardCode?: string;
  wardName: string;
  wardType?: string;
  floor?: string;
  totalBeds: number;
  available: number;
  occupied: number;
  reserved?: number;
  beingCleaned?: number;
  maintenance?: number;
  occupancyPercent?: number;
}

interface BedBoardData {
  tenantId?: string;
  branchId?: string;
  totalBeds: number;
  availableBeds: number;
  occupiedBeds: number;
  reservedBeds: number;
  beingCleanedBeds: number;
  maintenanceBeds: number;
  occupancyRatePercent: number;
  wards?: WardSummary[];
}

const DEFAULT_UUID = '00000000-0000-0000-0000-000000000001';

export default function IpdPage() {
  const { user } = useAuth();
  const [searchParams] = useSearchParams();
  const qc = useQueryClient();
  const [msg, setMsg] = useState('');
  const [err, setErr] = useState('');
  const [patientLookup, setPatientLookup] = useState(() => searchParams.get('uhid') || '');
  const [admitForm, setAdmitForm] = useState({
    patientId: searchParams.get('patientId') || '',
    bedId: '',
    admissionType: 'ELECTIVE',
    chiefComplaint: '',
  });
  const [admissionLookupId, setAdmissionLookupId] = useState('');
  const [dischargeSummary, setDischargeSummary] = useState('');

  useEffect(() => {
    const pid = searchParams.get('patientId');
    const uhid = searchParams.get('uhid');
    if (pid) setAdmitForm((prev) => ({ ...prev, patientId: pid }));
    if (uhid) setPatientLookup(uhid);
  }, [searchParams]);

  const resolveAdmitPatient = async () => {
    if (!patientLookup.trim()) return;
    try {
      const p = await resolvePatientByQuery(patientLookup);
      setAdmitForm((prev) => ({ ...prev, patientId: p.id }));
      setMsg(`Resolved ${p.firstName} ${p.lastName} (${p.uhid}) → UUID ${p.id}`);
      setErr('');
    } catch (e: unknown) {
      setErr(e instanceof Error ? e.message : 'Patient lookup failed');
    }
  };

  const { data: board, isLoading: loadingBoard, error: boardErr } = useQuery<BedBoardData>({
    queryKey: ['ipd-board'],
    queryFn: () => ipdApi.getBedBoard(),
    refetchInterval: 15_000,
    retry: false,
  });

  const { data: available = [], isLoading: loadingAvail } = useQuery<BedRow[]>({
    queryKey: ['ipd-available'],
    queryFn: () => ipdApi.getAvailableBeds(),
    refetchInterval: 15_000,
    retry: false,
    enabled: !boardErr,
  });

  const { data: activeAdmission } = useQuery<{ id: string; admissionNumber?: string; status?: string; patientId?: string; bedNumber?: string }>({
    queryKey: ['ipd-admission', admissionLookupId],
    queryFn: () => ipdApi.getAdmission(admissionLookupId.trim()),
    enabled: isUuid(admissionLookupId) && !boardErr,
    retry: false,
  });

  const admitMut = useMutation({
    mutationFn: (e: React.FormEvent) => {
      e.preventDefault();
      return ipdApi.admitPatient({
        patientId: admitForm.patientId.trim(),
        attendingDoctorId: user?.uuid || DEFAULT_UUID,
        bedId: admitForm.bedId.trim(),
        admissionType: admitForm.admissionType,
        chiefComplaint: admitForm.chiefComplaint || undefined,
      });
    },
    onSuccess: (res: { id?: string; admissionNumber?: string }) => {
      setErr('');
      setMsg(`Patient admitted (${res.admissionNumber ?? res.id ?? 'OK'}).`);
      if (res.id) setAdmissionLookupId(res.id);
      setAdmitForm({ patientId: '', bedId: '', admissionType: 'ELECTIVE', chiefComplaint: '' });
      qc.invalidateQueries({ queryKey: ['ipd-board'] });
      qc.invalidateQueries({ queryKey: ['ipd-available'] });
      qc.invalidateQueries({ queryKey: ['bed-occupancy'] });
      qc.invalidateQueries({ queryKey: ['rep-occupancy'] });
    },
    onError: (e: unknown) => {
      const ex = e as { response?: { data?: { message?: string; detail?: string; error?: string } } };
      setErr(ex?.response?.data?.message ?? ex?.response?.data?.detail ?? ex?.response?.data?.error ?? 'Admission failed');
      setMsg('');
    },
  });

  const dischargeMut = useMutation({
    mutationFn: (e: React.FormEvent) => {
      e.preventDefault();
      return ipdApi.dischargePatient(admissionLookupId.trim(), {
        dischargeSummary: dischargeSummary.trim(),
        disposition: 'HOME',
        dischargedBy: user?.username || 'Doctor',
      });
    },
    onSuccess: () => {
      setErr('');
      setMsg(`Admission ${admissionLookupId} discharged and bed released for cleaning.`);
      setDischargeSummary('');
      qc.invalidateQueries({ queryKey: ['ipd-admission', admissionLookupId] });
      qc.invalidateQueries({ queryKey: ['ipd-board'] });
      qc.invalidateQueries({ queryKey: ['ipd-available'] });
      qc.invalidateQueries({ queryKey: ['bed-occupancy'] });
      qc.invalidateQueries({ queryKey: ['rep-occupancy'] });
    },
    onError: (e: unknown) => {
      const ex = e as { response?: { data?: { message?: string; detail?: string; error?: string } } };
      setErr(ex?.response?.data?.message ?? ex?.response?.data?.detail ?? ex?.response?.data?.error ?? 'Discharge failed');
    },
  });

  const wards = board?.wards ?? [];

  return (
    <>
      <section className="hero">
        <div className="hero-inner">
          <div className="crumb">Home / IPD</div>
          <div className="eyebrow">Inpatient Care</div>
          <h1>Inpatient Department</h1>
          <p>Live bed board, available beds and inpatient admission.</p>
        </div>
      </section>

      <div className="page space-y-6">
        <ServiceOfflineBanner error={boardErr} serviceName="IPD Service" profileHint="clinical-extended" />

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

        {!boardErr && (
          <>
            {/* Overview KPI Strip */}
            {loadingBoard ? (
              <div className="harbor-grid-4" aria-label="Loading bed overview">
                {[0, 1, 2, 3].map((i) => (
                  <div key={i} className="skeleton-mint h-[108px] w-full" />
                ))}
              </div>
            ) : (
              board && (
                <section aria-label="Bed overview">
                  <div className="harbor-grid-4">
                    <div className="card stat">
                      <span className="tag">Total Beds</span>
                      <b className="tabular-nums">{board.totalBeds ?? 0}</b>
                      <span>Across {wards.length} ward(s)</span>
                    </div>
                    <div className="card stat">
                      <span className="tag">Available</span>
                      <b className="tabular-nums">{board.availableBeds ?? 0}</b>
                      <span>Ready for admission</span>
                    </div>
                    <div className="card stat">
                      <span className="tag">Occupied</span>
                      <b className="tabular-nums">{board.occupiedBeds ?? 0}</b>
                      <span>
                        Reserved {board.reservedBeds ?? 0} · Cleaning {board.beingCleanedBeds ?? 0}
                      </span>
                    </div>
                    <div className="card stat">
                      <span className="tag">Occupancy</span>
                      <b className="tabular-nums">{Math.round(board.occupancyRatePercent ?? 0)}%</b>
                      <span>Maintenance {board.maintenanceBeds ?? 0} bed(s)</span>
                    </div>
                  </div>
                </section>
              )
            )}

            <div className="harbor-split items-start">
              <div className="flex flex-col gap-5 min-w-0">
                {/* Ward Board Table */}
                {loadingBoard ? (
                  <section className="card space-y-3" aria-label="Loading ward board">
                    <div className="skeleton-mint h-[24px] w-1/3" />
                    <div className="skeleton-mint h-[120px] w-full" />
                  </section>
                ) : (
                  board && (
                    <section className="card space-y-4">
                      <div
                        className="flex flex-wrap items-center justify-between gap-2 pb-3"
                        style={{ borderBottom: '1px solid var(--line)' }}
                      >
                        <h2 className="text-[17px] font-medium m-0 flex items-center gap-2">
                          <BedDouble size={16} strokeWidth={1.75} style={{ color: 'var(--green-700)' }} />
                          Ward bed board ({wards.length})
                        </h2>
                        <span className="tag">Ward Board</span>
                      </div>

                      {wards.length === 0 ? (
                        <div className="empty-mint">
                          <p className="text-sm m-0" style={{ color: 'var(--muted)' }}>
                            No wards configured for this branch.
                          </p>
                        </div>
                      ) : (
                        <div className="t-wrap">
                          <table className="t">
                            <thead>
                              <tr>
                                <th>Ward</th>
                                <th>Floor</th>
                                <th>Type</th>
                                <th className="text-right">Total</th>
                                <th className="text-right">Available</th>
                                <th className="text-right">Occupied</th>
                                <th className="text-right">Occupancy</th>
                              </tr>
                            </thead>
                            <tbody>
                              {wards.map((w) => (
                                <tr key={w.wardId}>
                                  <td>
                                    <div>{w.wardName}</div>
                                    {w.wardCode && (
                                      <div className="text-[11px] font-mono font-normal" style={{ color: 'var(--muted)' }}>
                                        {w.wardCode}
                                      </div>
                                    )}
                                  </td>
                                  <td className="whitespace-nowrap">{w.floor ?? '—'}</td>
                                  <td className="whitespace-nowrap">
                                    <span className="chip duty">{w.wardType ?? 'GENERAL'}</span>
                                  </td>
                                  <td className="text-right tabular-nums">{w.totalBeds}</td>
                                  <td className="text-right tabular-nums" style={{ color: 'var(--green-700)', fontWeight: 600 }}>
                                    {w.available}
                                  </td>
                                  <td className="text-right tabular-nums">{w.occupied}</td>
                                  <td className="text-right tabular-nums">
                                    {Math.round(w.occupancyPercent ?? 0)}%
                                  </td>
                                </tr>
                              ))}
                            </tbody>
                          </table>
                        </div>
                      )}
                    </section>
                  )
                )}

                {/* Available Beds Table */}
                <section className="card space-y-4">
                  <div
                    className="flex flex-wrap items-center justify-between gap-2 pb-3"
                    style={{ borderBottom: '1px solid var(--line)' }}
                  >
                    <h2 className="text-[17px] font-medium m-0">Available beds ({available.length})</h2>
                    <span className="tag">Select Row to Admit</span>
                  </div>

                  {loadingAvail ? (
                    <div className="space-y-2" aria-label="Loading available beds">
                      {[0, 1, 2].map((i) => (
                        <div key={i} className="skeleton-mint h-[48px] w-full" />
                      ))}
                    </div>
                  ) : available.length === 0 ? (
                    <div className="empty-mint space-y-3">
                      <p className="text-sm m-0" style={{ color: 'var(--muted)' }}>
                        No available beds returned.
                      </p>
                      <button
                        type="button"
                        className="btn ghost"
                        onClick={() => qc.invalidateQueries({ queryKey: ['ipd-available'] })}
                      >
                        Refresh beds
                      </button>
                    </div>
                  ) : (
                    <div className="t-wrap">
                      <table className="t">
                        <thead>
                          <tr>
                            <th>Bed</th>
                            <th>Ward</th>
                            <th>Type</th>
                            <th>Equipment</th>
                            <th className="text-right">Status</th>
                          </tr>
                        </thead>
                        <tbody>
                          {available.map((b) => {
                            const isSelected = admitForm.bedId === b.id;
                            const equip = [
                              b.hasOxygen ? 'O2' : null,
                              b.hasVentilator ? 'Vent' : null,
                              b.hasMonitor ? 'Monitor' : null,
                            ]
                              .filter(Boolean)
                              .join(' · ');
                            return (
                              <tr
                                key={b.id}
                                className="cursor-pointer"
                                style={isSelected ? { background: 'var(--mint-100)' } : undefined}
                                onClick={() => setAdmitForm({ ...admitForm, bedId: b.id })}
                              >
                                <td className="font-mono whitespace-nowrap">
                                  <div>{b.bedNumber ?? b.bed_number ?? b.id}</div>
                                  {b.roomNumber && (
                                    <div className="text-[11px] font-sans font-normal" style={{ color: 'var(--muted)' }}>
                                      Room {b.roomNumber}
                                    </div>
                                  )}
                                </td>
                                <td className="whitespace-nowrap">{b.wardName ?? '—'}</td>
                                <td className="whitespace-nowrap">
                                  <span className="chip duty">{b.bedType ?? 'GENERAL'}</span>
                                </td>
                                <td className="text-xs whitespace-nowrap" style={{ color: 'var(--muted)' }}>
                                  {equip || 'Standard'}
                                </td>
                                <td className="text-right whitespace-nowrap">
                                  <span className="chip ok">{b.status ?? 'AVAILABLE'}</span>
                                </td>
                              </tr>
                            );
                          })}
                        </tbody>
                      </table>
                    </div>
                  )}
                </section>
              </div>

              <form className="card space-y-3" onSubmit={(e) => admitMut.mutate(e)}>
                <div
                  className="flex items-center justify-between gap-2 pb-3"
                  style={{ borderBottom: '1px solid var(--line)' }}
                >
                  <h2 className="text-[17px] font-medium m-0 flex items-center gap-2">
                    <Plus size={16} strokeWidth={1.75} style={{ color: 'var(--green-700)' }} />
                    Admit patient
                  </h2>
                  <span className="tag">Admission</span>
                </div>

                <div className="field">
                  <label htmlFor="ipd-patient-lookup">Find patient by UHID / Name (auto-fills UUID)</label>
                  <div className="flex gap-2">
                    <input
                      id="ipd-patient-lookup"
                      placeholder="e.g. MUM2026000001"
                      value={patientLookup}
                      onChange={(e) => setPatientLookup(e.target.value)}
                    />
                    <button type="button" className="btn ghost shrink-0" onClick={() => void resolveAdmitPatient()}>
                      <Search size={14} strokeWidth={1.75} />
                    </button>
                  </div>
                </div>

                <div className="field">
                  <label htmlFor="ipd-patient-uuid">Patient UUID *</label>
                  <input
                    id="ipd-patient-uuid"
                    placeholder="Patient UUID *"
                    value={admitForm.patientId}
                    onChange={(e) => setAdmitForm({ ...admitForm, patientId: e.target.value })}
                    required
                  />
                </div>

                <div className="field">
                  <label htmlFor="ipd-bed-uuid">Bed UUID *</label>
                  <input
                    id="ipd-bed-uuid"
                    placeholder="Click a bed row or paste Bed UUID *"
                    value={admitForm.bedId}
                    onChange={(e) => setAdmitForm({ ...admitForm, bedId: e.target.value })}
                    required
                  />
                </div>

                <div className="field">
                  <label htmlFor="ipd-admission-type">Admission type</label>
                  <select
                    id="ipd-admission-type"
                    value={admitForm.admissionType}
                    onChange={(e) => setAdmitForm({ ...admitForm, admissionType: e.target.value })}
                  >
                    {['ELECTIVE', 'EMERGENCY', 'TRANSFER_IN', 'DAYCARE', 'NEWBORN'].map((t) => (
                      <option key={t} value={t}>
                        {t}
                      </option>
                    ))}
                  </select>
                </div>

                <div className="field">
                  <label htmlFor="ipd-complaint">Chief complaint</label>
                  <textarea
                    id="ipd-complaint"
                    rows={2}
                    placeholder="Chief complaint"
                    value={admitForm.chiefComplaint}
                    onChange={(e) => setAdmitForm({ ...admitForm, chiefComplaint: e.target.value })}
                  />
                </div>

                <button type="submit" className="btn w-full" disabled={admitMut.isPending}>
                  {admitMut.isPending ? 'Admitting…' : 'Admit patient'}
                </button>
              </form>
            </div>

            <section className="card space-y-3">
              <div className="flex items-center justify-between">
                <h2 className="text-[17px] font-medium m-0">Active Admission Lookup &amp; Discharge</h2>
                <span className="tag">Bed Release</span>
              </div>
              <div className="field max-w-md">
                <label htmlFor="ipd-adm-id">Admission UUID</label>
                <input
                  id="ipd-adm-id"
                  placeholder="Paste Admission UUID..."
                  value={admissionLookupId}
                  onChange={(e) => setAdmissionLookupId(e.target.value)}
                />
              </div>
              {activeAdmission && (
                <form className="panel-mint space-y-3" onSubmit={(e) => dischargeMut.mutate(e)}>
                  <div className="text-sm flex flex-wrap gap-3">
                    <b>{activeAdmission.admissionNumber ?? activeAdmission.id}</b>
                    <span className="chip duty">{activeAdmission.status}</span>
                    {activeAdmission.bedNumber && <span>Bed {activeAdmission.bedNumber}</span>}
                  </div>
                  {activeAdmission.status !== 'DISCHARGED' && (
                    <>
                      <div className="field">
                        <label htmlFor="ipd-disc-sum">Discharge Summary *</label>
                        <textarea
                          id="ipd-disc-sum"
                          rows={2}
                          placeholder="Clinical course and follow-up plan"
                          value={dischargeSummary}
                          onChange={(e) => setDischargeSummary(e.target.value)}
                          required
                        />
                      </div>
                      <button type="submit" className="btn" disabled={dischargeMut.isPending}>
                        {dischargeMut.isPending ? 'Discharging…' : 'Discharge Patient & Release Bed'}
                      </button>
                    </>
                  )}
                </form>
              )}
            </section>
          </>
        )}
      </div>
    </>
  );
}
