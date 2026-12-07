import React, { useEffect, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { radiologyApi } from '../lib/api';
import { resolvePatientByQuery } from '../lib/ids';
import { useAuth } from '../contexts/AuthContext';
import { ServiceOfflineBanner } from '../components/ServiceOfflineBanner';
import { Scan, Plus, Search } from 'lucide-react';

interface RadOrder {
  id: number;
  studyCode?: string;
  studyDescription?: string;
  modality?: string;
  bodyPart?: string;
  priority?: string;
  status?: string;
  patientId?: number;
}

function getPriorityChip(priority?: string): string {
  if (priority === 'STAT') return 'chip bad';
  if (priority === 'URGENT') return 'chip warn';
  return 'chip ok';
}

function getStatusChip(status?: string): string {
  if (status === 'RELEASED' || status === 'SIGNED' || status === 'REPORTED') return 'chip ok';
  if (status === 'CANCELLED') return 'chip bad';
  return 'chip duty';
}

export default function RadiologyPage() {
  const { user } = useAuth();
  const [searchParams] = useSearchParams();
  const qc = useQueryClient();
  const [status, setStatus] = useState('ORDERED');
  const [msg, setMsg] = useState('');
  const [err, setErr] = useState('');
  const [patientLookup, setPatientLookup] = useState(() => searchParams.get('uhid') || '');
  const [scanForm, setScanForm] = useState({
    encounterId: '1',
    patientId: searchParams.get('patientId') || '1',
    modality: 'X_RAY',
    studyDescription: '',
    indication: '',
    priority: 'ROUTINE',
  });
  const [reportOrderId, setReportOrderId] = useState<number | null>(null);
  const [reportForm, setReportForm] = useState({ findings: '', impression: '', recommendations: '' });

  useEffect(() => {
    const pid = searchParams.get('patientId');
    const uhid = searchParams.get('uhid');
    if (pid) setScanForm((prev) => ({ ...prev, patientId: pid }));
    if (uhid) setPatientLookup(uhid);
  }, [searchParams]);

  const lookupPatient = async () => {
    if (!patientLookup.trim()) return;
    try {
      const p = await resolvePatientByQuery(patientLookup);
      setScanForm((prev) => ({ ...prev, patientId: String(p.numericId) }));
      setMsg(`Resolved ${p.firstName} ${p.lastName} (${p.uhid}) → RIS Patient ID #${p.numericId}`);
      setErr('');
    } catch (e: unknown) {
      setErr(e instanceof Error ? e.message : 'Patient lookup failed');
    }
  };

  const { data: orders = [], isLoading, error } = useQuery<RadOrder[]>({
    queryKey: ['rad-orders', status],
    queryFn: () => radiologyApi.listOrders(status),
    refetchInterval: 15_000,
    retry: false,
  });

  const orderScanMut = useMutation({
    mutationFn: (e: React.FormEvent) => {
      e.preventDefault();
      return radiologyApi.orderScan({
        encounterId: Number(scanForm.encounterId),
        patientId: Number(scanForm.patientId),
        modality: scanForm.modality,
        studyDescription: scanForm.studyDescription.trim(),
        indication: scanForm.indication || undefined,
        priority: scanForm.priority,
        orderedBy: user?.id ?? 1,
      });
    },
    onSuccess: (created: RadOrder) => {
      setErr('');
      setMsg(`Scan order #${created.id} created.`);
      setScanForm({ ...scanForm, studyDescription: '', indication: '' });
      qc.invalidateQueries({ queryKey: ['rad-orders'] });
    },
    onError: (e: unknown) => {
      const ex = e as { response?: { data?: { message?: string; detail?: string; error?: string } } };
      setErr(ex?.response?.data?.message ?? ex?.response?.data?.detail ?? ex?.response?.data?.error ?? 'Failed to order scan');
      setMsg('');
    },
  });

  const workflowMut = useMutation({
    mutationFn: async ({ id, action }: { id: number; action: 'schedule' | 'safety' | 'acquire' | 'cancel' }) => {
      if (action === 'schedule') {
        const dt = new Date(Date.now() + 3600_000).toISOString().slice(0, 19);
        return radiologyApi.scheduleScan(id, { scheduledAt: dt, radiologistId: user?.id ?? 1 });
      }
      if (action === 'safety') {
        return radiologyApi.safetyCheck(id, { cleared: true, notes: 'Safety checklist cleared via RIS' });
      }
      if (action === 'acquire') {
        return radiologyApi.acquireImages(id);
      }
      return radiologyApi.cancelOrder(id);
    },
    onSuccess: (_res, vars) => {
      setErr('');
      setMsg(`Order #${vars.id} updated (${vars.action}).`);
      qc.invalidateQueries({ queryKey: ['rad-orders'] });
    },
    onError: (e: unknown) => {
      const ex = e as { response?: { data?: { message?: string; detail?: string; error?: string } } };
      setErr(ex?.response?.data?.message ?? ex?.response?.data?.detail ?? ex?.response?.data?.error ?? 'Workflow update failed');
    },
  });

  const reportMut = useMutation({
    mutationFn: async (e: React.FormEvent) => {
      e.preventDefault();
      if (!reportOrderId) throw new Error('No order selected');
      const created: { id: number } = await radiologyApi.createReport(reportOrderId, {
        findings: reportForm.findings.trim(),
        impression: reportForm.impression.trim(),
        recommendations: reportForm.recommendations.trim() || undefined,
        reportedBy: user?.id ?? 1,
      });
      await radiologyApi.signReport(created.id, user?.id ?? 1);
      return radiologyApi.releaseReport(created.id);
    },
    onSuccess: () => {
      setErr('');
      setMsg(`Radiology report for order #${reportOrderId} created, signed, and released.`);
      setReportOrderId(null);
      setReportForm({ findings: '', impression: '', recommendations: '' });
      qc.invalidateQueries({ queryKey: ['rad-orders'] });
    },
    onError: (e: unknown) => {
      const ex = e as { response?: { data?: { message?: string; detail?: string; error?: string } } };
      setErr(ex?.response?.data?.message ?? ex?.response?.data?.detail ?? ex?.response?.data?.error ?? 'Report release failed');
    },
  });

  return (
    <>
      <section className="hero">
        <div className="hero-inner">
          <div className="crumb">Home / Radiology</div>
          <div className="eyebrow">Medical Imaging &amp; RIS</div>
          <h1>Radiology Information System</h1>
          <p>Imaging study orders by workflow status.</p>
        </div>
      </section>

      <div className="page space-y-6">
        <ServiceOfflineBanner error={error} serviceName="Radiology Service" profileHint="clinical-extended" />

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

        {!error && (
          <>
            <div className="flex flex-wrap items-end justify-between gap-3">
              <div className="field w-full sm:w-64">
                <label htmlFor="rad-workflow-status">Workflow status filter</label>
                <select
                  id="rad-workflow-status"
                  aria-label="Workflow status filter"
                  value={status}
                  onChange={(e) => setStatus(e.target.value)}
                >
                  {['ORDERED', 'SCHEDULED', 'SAFETY_CHECKED', 'ACQUIRED', 'REPORTED', 'SIGNED', 'RELEASED', 'CANCELLED'].map((s) => (
                    <option key={s} value={s}>
                      {s}
                    </option>
                  ))}
                </select>
              </div>
            </div>

            <div className="harbor-split items-start">
              <section className="card space-y-4 min-w-0">
                <div
                  className="flex flex-wrap items-center justify-between gap-2 pb-3"
                  style={{ borderBottom: '1px solid var(--line)' }}
                >
                  <h2 className="text-[17px] font-medium m-0 flex items-center gap-2">
                    <Scan size={16} strokeWidth={1.75} style={{ color: 'var(--green-700)' }} />
                    Imaging orders — {status} ({orders.length})
                  </h2>
                  <span className="tag">Worklist</span>
                </div>

                {isLoading ? (
                  <div className="space-y-2" aria-label="Loading radiology orders">
                    {[0, 1, 2].map((i) => (
                      <div key={i} className="skeleton-mint h-[48px] w-full" />
                    ))}
                  </div>
                ) : orders.length === 0 ? (
                  <div className="empty-mint space-y-3">
                    <p className="text-sm m-0" style={{ color: 'var(--muted)' }}>
                      No {status.toLowerCase()} radiology orders found.
                    </p>
                    {status !== 'ORDERED' ? (
                      <button type="button" className="btn ghost" onClick={() => setStatus('ORDERED')}>
                        Show ORDERED orders
                      </button>
                    ) : (
                      <button
                        type="button"
                        className="btn ghost"
                        onClick={() => qc.invalidateQueries({ queryKey: ['rad-orders'] })}
                      >
                        Refresh orders
                      </button>
                    )}
                  </div>
                ) : (
                  <div className="t-wrap">
                    <table className="t">
                      <thead>
                        <tr>
                          <th>ID</th>
                          <th>Modality</th>
                          <th>Study</th>
                          <th>Priority</th>
                          <th>Status</th>
                          <th className="text-right">Actions</th>
                        </tr>
                      </thead>
                      <tbody>
                        {orders.map((o) => {
                          const st = o.status ?? status;
                          return (
                            <tr key={o.id}>
                              <td className="font-mono whitespace-nowrap" style={{ color: 'var(--muted)' }}>
                                #{o.id}
                              </td>
                              <td className="whitespace-nowrap">{o.modality ?? o.studyCode ?? '—'}</td>
                              <td className="whitespace-nowrap" style={{ color: 'var(--muted)' }}>
                                {o.studyDescription ?? o.bodyPart ?? '—'}
                              </td>
                              <td className="whitespace-nowrap">
                                <span className={getPriorityChip(o.priority)}>{o.priority ?? 'ROUTINE'}</span>
                              </td>
                              <td className="whitespace-nowrap">
                                <span className={getStatusChip(st)}>{st}</span>
                              </td>
                              <td className="text-right whitespace-nowrap">
                                <div className="inline-flex gap-1 justify-end">
                                  {st === 'ORDERED' && (
                                    <button type="button" className="btn ghost text-xs px-2" onClick={() => workflowMut.mutate({ id: o.id, action: 'schedule' })}>
                                      Schedule
                                    </button>
                                  )}
                                  {st === 'SCHEDULED' && (
                                    <button type="button" className="btn ghost text-xs px-2" onClick={() => workflowMut.mutate({ id: o.id, action: 'safety' })}>
                                      Safety Check
                                    </button>
                                  )}
                                  {st === 'SAFETY_CHECKED' && (
                                    <button type="button" className="btn ghost text-xs px-2" onClick={() => workflowMut.mutate({ id: o.id, action: 'acquire' })}>
                                      Acquire
                                    </button>
                                  )}
                                  {st === 'ACQUIRED' && (
                                    <button type="button" className="btn text-xs px-2" onClick={() => setReportOrderId(o.id)}>
                                      Report &amp; Release
                                    </button>
                                  )}
                                </div>
                              </td>
                            </tr>
                          );
                        })}
                      </tbody>
                    </table>
                  </div>
                )}
              </section>

              <form className="card space-y-3" onSubmit={(e) => orderScanMut.mutate(e)}>
                <div
                  className="flex items-center justify-between gap-2 pb-3"
                  style={{ borderBottom: '1px solid var(--line)' }}
                >
                  <h2 className="text-[17px] font-medium m-0 flex items-center gap-2">
                    <Plus size={16} strokeWidth={1.75} style={{ color: 'var(--green-700)' }} />
                    Order imaging scan
                  </h2>
                  <span className="tag">Order Entry</span>
                </div>

                <div className="field">
                  <label htmlFor="rad-patient-uhid">Find patient by UHID / Name (auto-fills Patient ID)</label>
                  <div className="flex gap-2">
                    <input
                      id="rad-patient-uhid"
                      placeholder="e.g. MUM2026000001"
                      value={patientLookup}
                      onChange={(e) => setPatientLookup(e.target.value)}
                    />
                    <button type="button" className="btn ghost shrink-0" onClick={() => void lookupPatient()}>
                      <Search size={14} strokeWidth={1.75} />
                    </button>
                  </div>
                </div>

                <div className="grid grid-cols-2 gap-3">
                  <div className="field">
                    <label htmlFor="rad-enc-id">Encounter ID *</label>
                    <input
                      id="rad-enc-id"
                      type="number"
                      min={1}
                      placeholder="Encounter ID *"
                      value={scanForm.encounterId}
                      onChange={(e) => setScanForm({ ...scanForm, encounterId: e.target.value })}
                      required
                    />
                  </div>
                  <div className="field">
                    <label htmlFor="rad-patient-id">Patient ID *</label>
                    <input
                      id="rad-patient-id"
                      type="number"
                      min={1}
                      placeholder="Patient ID *"
                      value={scanForm.patientId}
                      onChange={(e) => setScanForm({ ...scanForm, patientId: e.target.value })}
                      required
                    />
                  </div>
                </div>

                <div className="grid grid-cols-2 gap-3">
                  <div className="field">
                    <label htmlFor="rad-modality">Modality</label>
                    <select
                      id="rad-modality"
                      value={scanForm.modality}
                      onChange={(e) => setScanForm({ ...scanForm, modality: e.target.value })}
                    >
                      {['X_RAY', 'CT', 'MRI', 'USG', 'MAMMOGRAPHY', 'PET', 'FLUOROSCOPY', 'DEXA', 'ECHO', 'ECG', 'EEG'].map((m) => (
                        <option key={m} value={m}>
                          {m}
                        </option>
                      ))}
                    </select>
                  </div>
                  <div className="field">
                    <label htmlFor="rad-priority">Priority</label>
                    <select
                      id="rad-priority"
                      value={scanForm.priority}
                      onChange={(e) => setScanForm({ ...scanForm, priority: e.target.value })}
                    >
                      {['ROUTINE', 'URGENT', 'STAT'].map((p) => (
                        <option key={p} value={p}>
                          {p}
                        </option>
                      ))}
                    </select>
                  </div>
                </div>

                <div className="field">
                  <label htmlFor="rad-study">Study description *</label>
                  <input
                    id="rad-study"
                    placeholder="Study Description (e.g. Chest PA) *"
                    value={scanForm.studyDescription}
                    onChange={(e) => setScanForm({ ...scanForm, studyDescription: e.target.value })}
                    required
                  />
                </div>

                <div className="field">
                  <label htmlFor="rad-indication">Clinical indication</label>
                  <textarea
                    id="rad-indication"
                    rows={2}
                    placeholder="Clinical indication"
                    value={scanForm.indication}
                    onChange={(e) => setScanForm({ ...scanForm, indication: e.target.value })}
                  />
                </div>

                <button type="submit" className="btn w-full" disabled={orderScanMut.isPending}>
                  {orderScanMut.isPending ? 'Ordering scan…' : 'Order scan'}
                </button>
              </form>
            </div>

            {reportOrderId && (
              <form className="card space-y-3" onSubmit={(e) => reportMut.mutate(e)}>
                <div className="flex items-center justify-between">
                  <h2 className="text-[17px] font-medium m-0">Radiology Report for Order #{reportOrderId}</h2>
                  <button type="button" className="btn ghost text-xs" onClick={() => setReportOrderId(null)}>Cancel</button>
                </div>
                <div className="grid grid-cols-1 md:grid-cols-2 gap-3">
                  <div className="field">
                    <label htmlFor="rad-findings">Findings *</label>
                    <textarea
                      id="rad-findings"
                      rows={2}
                      value={reportForm.findings}
                      onChange={(e) => setReportForm({ ...reportForm, findings: e.target.value })}
                      required
                    />
                  </div>
                  <div className="field">
                    <label htmlFor="rad-impression">Impression *</label>
                    <textarea
                      id="rad-impression"
                      rows={2}
                      value={reportForm.impression}
                      onChange={(e) => setReportForm({ ...reportForm, impression: e.target.value })}
                      required
                    />
                  </div>
                </div>
                <div className="field">
                  <label htmlFor="rad-rec">Recommendations</label>
                  <input
                    id="rad-rec"
                    value={reportForm.recommendations}
                    onChange={(e) => setReportForm({ ...reportForm, recommendations: e.target.value })}
                  />
                </div>
                <button type="submit" className="btn" disabled={reportMut.isPending}>
                  {reportMut.isPending ? 'Signing & Releasing…' : 'Create, Sign & Release Report'}
                </button>
              </form>
            )}
          </>
        )}
      </div>
    </>
  );
}
