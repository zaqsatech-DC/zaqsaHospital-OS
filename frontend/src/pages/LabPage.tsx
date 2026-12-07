import React, { useEffect, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { labApi } from '../lib/api';
import { resolvePatientByQuery } from '../lib/ids';
import { useAuth } from '../contexts/AuthContext';
import { ServiceOfflineBanner } from '../components/ServiceOfflineBanner';
import { FlaskConical, Search, Plus } from 'lucide-react';

interface WorklistItem {
  orderId?: number;
  id?: number;
  patientUhid?: string;
  testName?: string;
  department?: string;
  priority?: string;
  status?: string;
  barcode?: string;
}

interface LabResultItem {
  id?: number;
  parameterName?: string;
  resultValue?: string;
  unit?: string;
  referenceRange?: string;
  isAbnormal?: boolean;
  isCritical?: boolean;
}

interface ScannedLabOrder {
  id?: number;
  testCode?: string;
  testName?: string;
  department?: string;
  priority?: string;
  status?: string;
  barcode?: string;
  specimen?: string;
  clinicalInfo?: string;
  orderedAt?: string;
  collectionTime?: string;
  results?: LabResultItem[];
}

function getPriorityChip(priority?: string): string {
  if (priority === 'STAT') return 'chip bad';
  if (priority === 'URGENT') return 'chip warn';
  return 'chip ok';
}

function getStatusChip(status?: string): string {
  if (status === 'COMPLETED' || status === 'VERIFIED') return 'chip ok';
  if (status === 'CANCELLED') return 'chip bad';
  return 'chip duty';
}

export default function LabPage() {
  const { user } = useAuth();
  const [searchParams] = useSearchParams();
  const qc = useQueryClient();
  const [department, setDepartment] = useState('');
  const [barcode, setBarcode] = useState('');
  const [lookupBarcode, setLookupBarcode] = useState('');
  const [msg, setMsg] = useState('');
  const [err, setErr] = useState('');
  const [patientLookup, setPatientLookup] = useState(() => searchParams.get('uhid') || '');
  const [orderForm, setOrderForm] = useState({
    encounterId: '1',
    patientId: searchParams.get('patientId') || '1',
    testId: '1',
    priority: 'ROUTINE',
    specimen: 'Blood',
    clinicalInfo: '',
  });
  const [resultOrderId, setResultOrderId] = useState<number | null>(null);
  const [resultForm, setResultForm] = useState({ name: 'Hemoglobin', value: '', unit: 'g/dL', normalRange: '12.0 - 17.5' });

  useEffect(() => {
    const pid = searchParams.get('patientId');
    const uhid = searchParams.get('uhid');
    if (pid) setOrderForm((prev) => ({ ...prev, patientId: pid }));
    if (uhid) setPatientLookup(uhid);
  }, [searchParams]);

  const lookupPatient = async () => {
    if (!patientLookup.trim()) return;
    try {
      const p = await resolvePatientByQuery(patientLookup);
      setOrderForm((prev) => ({ ...prev, patientId: String(p.numericId) }));
      setMsg(`Resolved ${p.firstName} ${p.lastName} (${p.uhid}) → LIMS Patient ID #${p.numericId}`);
      setErr('');
    } catch (e: unknown) {
      setErr(e instanceof Error ? e.message : 'Patient lookup failed');
    }
  };

  const { data: worklist = [], isLoading, error } = useQuery<WorklistItem[]>({
    queryKey: ['lab-worklist', department],
    queryFn: () => labApi.getWorklist(department || undefined),
    refetchInterval: 15_000,
    retry: false,
  });

  const collectMut = useMutation({
    mutationFn: (orderId: number) =>
      labApi.collectSample(orderId, { specimenType: 'Blood' }),
    onSuccess: (updated: { id?: number; barcode?: string }) => {
      setErr('');
      setMsg(`Sample collected for Order #${updated.id ?? 'OK'} (Barcode: ${updated.barcode ?? 'generated'}).`);
      if (updated.barcode) {
        setBarcode(updated.barcode);
        setLookupBarcode(updated.barcode);
      }
      qc.invalidateQueries({ queryKey: ['lab-worklist'] });
    },
    onError: (e: unknown) => {
      const ex = e as { response?: { data?: { message?: string; detail?: string; error?: string } } };
      setErr(ex?.response?.data?.message ?? ex?.response?.data?.detail ?? ex?.response?.data?.error ?? 'Sample collection failed');
    },
  });

  const enterAndReleaseMut = useMutation({
    mutationFn: async (e: React.FormEvent) => {
      e.preventDefault();
      if (!resultOrderId) throw new Error('Select a lab order first');
      const actorId = user?.id ?? 1;
      const entered: { id: number }[] = await labApi.enterResults(resultOrderId, {
        enteredBy: actorId,
        parameters: [
          {
            name: resultForm.name.trim(),
            value: resultForm.value.trim(),
            unit: resultForm.unit.trim() || undefined,
            normalRange: resultForm.normalRange.trim() || undefined,
          },
        ],
      });
      const firstId = entered?.[0]?.id;
      if (firstId) {
        await labApi.verifyResult(firstId, { verifiedBy: actorId });
        await labApi.approveResult(firstId, { approvedBy: actorId });
        await labApi.releaseResult(firstId, actorId);
      }
      return entered;
    },
    onSuccess: () => {
      setErr('');
      setMsg(`Lab result entered, verified, approved, and released for Order #${resultOrderId}.`);
      setResultOrderId(null);
      setResultForm({ ...resultForm, value: '' });
      qc.invalidateQueries({ queryKey: ['lab-worklist'] });
      if (lookupBarcode) qc.invalidateQueries({ queryKey: ['lab-barcode', lookupBarcode] });
    },
    onError: (e: unknown) => {
      const ex = e as { response?: { data?: { message?: string; detail?: string; error?: string } } };
      setErr(ex?.response?.data?.message ?? ex?.response?.data?.detail ?? ex?.response?.data?.error ?? 'Result release failed');
    },
  });

  const { data: scannedOrder, error: scanErr } = useQuery<ScannedLabOrder>({
    queryKey: ['lab-barcode', lookupBarcode],
    queryFn: () => labApi.getByBarcode(lookupBarcode),
    enabled: lookupBarcode.length > 0 && !error,
    retry: false,
  });

  const orderMut = useMutation({
    mutationFn: (e: React.FormEvent) => {
      e.preventDefault();
      return labApi.createOrder({
        encounterId: Number(orderForm.encounterId),
        patientId: Number(orderForm.patientId),
        testId: Number(orderForm.testId),
        priority: orderForm.priority,
        orderedBy: user?.id ?? 1,
        specimen: orderForm.specimen || undefined,
        clinicalInfo: orderForm.clinicalInfo || undefined,
      });
    },
    onSuccess: (created: { id?: number }) => {
      setErr('');
      setMsg(`Lab order #${created.id ?? 'OK'} created.`);
      setOrderForm({ ...orderForm, clinicalInfo: '' });
      qc.invalidateQueries({ queryKey: ['lab-worklist'] });
    },
    onError: (e: unknown) => {
      const ex = e as { response?: { data?: { message?: string; detail?: string; error?: string } } };
      setErr(ex?.response?.data?.message ?? ex?.response?.data?.detail ?? ex?.response?.data?.error ?? 'Failed to create lab order');
      setMsg('');
    },
  });

  return (
    <>
      <section className="hero">
        <div className="hero-inner">
          <div className="crumb">Home / Lab</div>
          <div className="eyebrow">Diagnostics &amp; LIMS</div>
          <h1>Laboratory Information System</h1>
          <p>Pending specimen worklist, barcode lookup and lab test ordering.</p>
        </div>
      </section>

      <div className="page space-y-6">
        <ServiceOfflineBanner error={error} serviceName="Lab Service" profileHint="clinical-extended" />

        {!error && (
          <form
            className="flex flex-wrap items-end gap-3"
            onSubmit={(e) => {
              e.preventDefault();
              setLookupBarcode(barcode.trim());
            }}
          >
            <div className="field flex-1 min-w-[240px] max-w-[420px]">
              <label htmlFor="lab-barcode-input">Specimen barcode lookup</label>
              <div className="relative">
                <Search
                  size={16}
                  strokeWidth={1.75}
                  className="pointer-events-none absolute left-3 top-1/2 -translate-y-1/2"
                  style={{ color: 'var(--muted)' }}
                />
                <input
                  id="lab-barcode-input"
                  aria-label="Scan or enter barcode"
                  style={{ paddingLeft: '36px' }}
                  placeholder="Scan / enter barcode..."
                  value={barcode}
                  onChange={(e) => setBarcode(e.target.value)}
                />
              </div>
            </div>
            <button className="btn" type="submit">
              Lookup
            </button>
            {lookupBarcode && (
              <button
                type="button"
                className="btn ghost"
                onClick={() => {
                  setBarcode('');
                  setLookupBarcode('');
                }}
              >
                Clear
              </button>
            )}
          </form>
        )}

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

        {scannedOrder && (
          <section className="card space-y-4">
            <div
              className="flex flex-wrap items-center justify-between gap-2 pb-3"
              style={{ borderBottom: '1px solid var(--line)' }}
            >
              <div className="flex flex-wrap items-center gap-2">
                <h2 className="text-[17px] font-medium m-0">
                  Barcode lookup result ({lookupBarcode})
                </h2>
                <span className={getPriorityChip(scannedOrder.priority)}>{scannedOrder.priority ?? 'ROUTINE'}</span>
                <span className={getStatusChip(scannedOrder.status)}>{scannedOrder.status ?? 'PENDING'}</span>
              </div>
              <span className="tag">Order #{scannedOrder.id ?? '—'}</span>
            </div>

            <div className="panel-mint grid grid-cols-1 sm:grid-cols-3 gap-4 text-sm">
              <div>
                <div className="text-xs font-medium" style={{ color: 'var(--muted)' }}>
                  Test
                </div>
                <div className="font-medium mt-0.5" style={{ color: 'var(--ink)' }}>
                  {scannedOrder.testName ?? '—'}
                  {scannedOrder.testCode ? ` (${scannedOrder.testCode})` : ''}
                </div>
              </div>
              <div>
                <div className="text-xs font-medium" style={{ color: 'var(--muted)' }}>
                  Department / Specimen
                </div>
                <div className="mt-0.5" style={{ color: 'var(--ink)' }}>
                  {scannedOrder.department ?? '—'} · {scannedOrder.specimen ?? '—'}
                </div>
              </div>
              <div>
                <div className="text-xs font-medium" style={{ color: 'var(--muted)' }}>
                  Clinical info
                </div>
                <div className="mt-0.5" style={{ color: 'var(--ink)' }}>
                  {scannedOrder.clinicalInfo || 'None recorded'}
                </div>
              </div>
            </div>

            {scannedOrder.results && scannedOrder.results.length > 0 && (
              <div className="t-wrap">
                <table className="t">
                  <thead>
                    <tr>
                      <th>Parameter</th>
                      <th>Result</th>
                      <th>Unit</th>
                      <th>Reference range</th>
                      <th>Flag</th>
                    </tr>
                  </thead>
                  <tbody>
                    {scannedOrder.results.map((r, idx) => (
                      <tr key={r.id ?? idx}>
                        <td>{r.parameterName ?? '—'}</td>
                        <td className="tabular-nums font-medium">{r.resultValue ?? '—'}</td>
                        <td>{r.unit ?? '—'}</td>
                        <td style={{ color: 'var(--muted)' }}>{r.referenceRange ?? '—'}</td>
                        <td>
                          {r.isCritical ? (
                            <span className="chip bad">CRITICAL</span>
                          ) : r.isAbnormal ? (
                            <span className="chip warn">Abnormal</span>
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
        )}

        {scanErr && !error && (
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
            No lab order found for barcode {lookupBarcode}.
          </div>
        )}

        {!error && (
          <div className="harbor-split items-start">
            <section className="card space-y-4 min-w-0">
              <div
                className="flex flex-wrap items-end justify-between gap-3 pb-3"
                style={{ borderBottom: '1px solid var(--line)' }}
              >
                <div className="flex items-center gap-2">
                  <FlaskConical size={16} strokeWidth={1.75} style={{ color: 'var(--green-700)' }} />
                  <h2 className="text-[17px] font-medium m-0">Pending worklist ({worklist.length})</h2>
                </div>
                <div className="field w-full sm:w-56">
                  <label htmlFor="lab-dept-filter">Filter department</label>
                  <input
                    id="lab-dept-filter"
                    aria-label="Filter department"
                    placeholder="All sections..."
                    value={department}
                    onChange={(e) => setDepartment(e.target.value)}
                  />
                </div>
              </div>

              {isLoading ? (
                <div className="space-y-2" aria-label="Loading lab worklist">
                  {[0, 1, 2].map((i) => (
                    <div key={i} className="skeleton-mint h-[48px] w-full" />
                  ))}
                </div>
              ) : worklist.length === 0 ? (
                <div className="empty-mint space-y-3">
                  <p className="text-sm m-0" style={{ color: 'var(--muted)' }}>
                    No pending lab orders in worklist.
                  </p>
                  {department ? (
                    <button type="button" className="btn ghost" onClick={() => setDepartment('')}>
                      Clear department filter
                    </button>
                  ) : (
                    <button
                      type="button"
                      className="btn ghost"
                      onClick={() => qc.invalidateQueries({ queryKey: ['lab-worklist'] })}
                    >
                      Refresh worklist
                    </button>
                  )}
                </div>
              ) : (
                <div className="t-wrap">
                  <table className="t">
                    <thead>
                      <tr>
                        <th>Order</th>
                        <th>Test</th>
                        <th>Section</th>
                        <th>Priority</th>
                        <th>Status</th>
                        <th className="text-right">Actions</th>
                      </tr>
                    </thead>
                    <tbody>
                      {worklist.map((w, i) => {
                        const oid = w.orderId ?? w.id;
                        return (
                          <tr key={oid ?? i}>
                            <td className="font-mono whitespace-nowrap" style={{ color: 'var(--muted)' }}>
                              #{oid}
                            </td>
                            <td className="min-w-[140px]">{w.testName ?? '—'}</td>
                            <td style={{ color: 'var(--muted)' }}>
                              {w.department ?? '—'}
                            </td>
                            <td className="whitespace-nowrap">
                              <span className={getPriorityChip(w.priority)}>{w.priority ?? 'ROUTINE'}</span>
                            </td>
                            <td className="whitespace-nowrap">
                              <span className={getStatusChip(w.status)}>{w.status ?? 'PENDING'}</span>
                            </td>
                            <td className="text-right whitespace-nowrap">
                              {oid && (
                                <div className="inline-flex gap-1 justify-end">
                                  {(w.status === 'ORDERED' || w.status === 'PENDING' || !w.status) && (
                                    <button
                                      type="button"
                                      className="btn ghost text-xs px-2"
                                      onClick={() => collectMut.mutate(oid)}
                                      disabled={collectMut.isPending}
                                    >
                                      Collect
                                    </button>
                                  )}
                                  <button
                                    type="button"
                                    className="btn text-xs px-2"
                                    onClick={() => setResultOrderId(oid)}
                                  >
                                    Result
                                  </button>
                                </div>
                              )}
                            </td>
                          </tr>
                        );
                      })}
                    </tbody>
                  </table>
                </div>
              )}
            </section>

            <form className="card space-y-3" onSubmit={(e) => orderMut.mutate(e)}>
              <div
                className="flex items-center justify-between gap-2 pb-3"
                style={{ borderBottom: '1px solid var(--line)' }}
              >
                <h2 className="text-[17px] font-medium m-0 flex items-center gap-2">
                  <Plus size={16} strokeWidth={1.75} style={{ color: 'var(--green-700)' }} />
                  Order lab test
                </h2>
                <span className="tag">Order Entry</span>
              </div>

              <div className="field">
                <label htmlFor="lab-patient-uhid">Find patient by UHID / Name (auto-fills Patient ID)</label>
                <div className="flex gap-2">
                  <input
                    id="lab-patient-uhid"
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
                  <label htmlFor="lab-enc-id">Encounter ID *</label>
                  <input
                    id="lab-enc-id"
                    type="number"
                    min={1}
                    placeholder="Encounter ID *"
                    value={orderForm.encounterId}
                    onChange={(e) => setOrderForm({ ...orderForm, encounterId: e.target.value })}
                    required
                  />
                </div>
                <div className="field">
                  <label htmlFor="lab-patient-id">Patient ID *</label>
                  <input
                    id="lab-patient-id"
                    type="number"
                    min={1}
                    placeholder="Patient ID *"
                    value={orderForm.patientId}
                    onChange={(e) => setOrderForm({ ...orderForm, patientId: e.target.value })}
                    required
                  />
                </div>
              </div>

              <div className="field">
                <label htmlFor="lab-test-id">Lab Test ID *</label>
                <input
                  id="lab-test-id"
                  type="number"
                  min={1}
                  placeholder="Lab Test ID *"
                  value={orderForm.testId}
                  onChange={(e) => setOrderForm({ ...orderForm, testId: e.target.value })}
                  required
                />
              </div>

              <div className="grid grid-cols-2 gap-3">
                <div className="field">
                  <label htmlFor="lab-priority">Priority</label>
                  <select
                    id="lab-priority"
                    value={orderForm.priority}
                    onChange={(e) => setOrderForm({ ...orderForm, priority: e.target.value })}
                  >
                    {['ROUTINE', 'URGENT', 'STAT'].map((p) => (
                      <option key={p} value={p}>
                        {p}
                      </option>
                    ))}
                  </select>
                </div>
                <div className="field">
                  <label htmlFor="lab-specimen">Specimen</label>
                  <input
                    id="lab-specimen"
                    placeholder="Specimen"
                    value={orderForm.specimen}
                    onChange={(e) => setOrderForm({ ...orderForm, specimen: e.target.value })}
                  />
                </div>
              </div>

              <div className="field">
                <label htmlFor="lab-clinical-info">Clinical info</label>
                <textarea
                  id="lab-clinical-info"
                  rows={2}
                  placeholder="Clinical info"
                  value={orderForm.clinicalInfo}
                  onChange={(e) => setOrderForm({ ...orderForm, clinicalInfo: e.target.value })}
                />
              </div>

              <button type="submit" className="btn w-full" disabled={orderMut.isPending}>
                {orderMut.isPending ? 'Creating order…' : 'Create lab order'}
              </button>
            </form>
          </div>
        )}

        {resultOrderId && !error && (
          <form className="card space-y-3" onSubmit={(e) => enterAndReleaseMut.mutate(e)}>
            <div className="flex items-center justify-between">
              <h2 className="text-[17px] font-medium m-0">Enter &amp; Release Lab Result (Order #{resultOrderId})</h2>
              <button type="button" className="btn ghost text-xs" onClick={() => setResultOrderId(null)}>Cancel</button>
            </div>
            <div className="grid grid-cols-2 sm:grid-cols-4 gap-3">
              <div className="field">
                <label htmlFor="res-param">Parameter *</label>
                <input id="res-param" value={resultForm.name} onChange={(e) => setResultForm({ ...resultForm, name: e.target.value })} required />
              </div>
              <div className="field">
                <label htmlFor="res-val">Value *</label>
                <input id="res-val" value={resultForm.value} onChange={(e) => setResultForm({ ...resultForm, value: e.target.value })} required />
              </div>
              <div className="field">
                <label htmlFor="res-unit">Unit</label>
                <input id="res-unit" value={resultForm.unit} onChange={(e) => setResultForm({ ...resultForm, unit: e.target.value })} />
              </div>
              <div className="field">
                <label htmlFor="res-ref">Reference range</label>
                <input id="res-ref" value={resultForm.normalRange} onChange={(e) => setResultForm({ ...resultForm, normalRange: e.target.value })} />
              </div>
            </div>
            <button type="submit" className="btn" disabled={enterAndReleaseMut.isPending}>
              {enterAndReleaseMut.isPending ? 'Releasing…' : 'Enter, Verify, Approve & Release'}
            </button>
          </form>
        )}
      </div>
    </>
  );
}
