import React, { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { pharmacyApi } from '../lib/api';
import { useAuth } from '../contexts/AuthContext';
import { ServiceOfflineBanner } from '../components/ServiceOfflineBanner';
import { Pill, Search, Plus } from 'lucide-react';

type PharmTab = 'drugs' | 'stock' | 'queue' | 'alerts';

interface DrugRow {
  id: number;
  name?: string;
  genericName?: string;
  brandName?: string;
  form?: string;
  dosageForm?: string;
  strength?: string;
  reorderLevel?: number;
}

interface StockRow {
  id: number;
  locationId?: number;
  locationName?: string;
  drugId?: number;
  drugName?: string;
  itemName?: string;
  batchNumber?: string;
  expiryDate?: string;
  quantity?: number;
  mrp?: number;
}

interface StockLocationRow {
  id: number;
  branchId?: number;
  name: string;
  type: string;
}

interface QueueRow {
  id: number;
  medicationOrderId: number;
  patientId?: number;
  drugName?: string;
  dose?: string;
  frequency?: string;
  requestedQuantity?: number;
  isStat?: boolean;
  status?: string;
}

interface AlertRow {
  itemName?: string;
  batchNumber?: string;
  alertType?: string;
  message?: string;
  quantity?: number;
  expiryDate?: string;
}

const PHARM_TABS: { id: PharmTab; label: string }[] = [
  { id: 'drugs', label: 'Drugs' },
  { id: 'stock', label: 'Stock' },
  { id: 'queue', label: 'Queue' },
  { id: 'alerts', label: 'Alerts' },
];

export default function PharmacyPage() {
  const { user } = useAuth();
  const qc = useQueryClient();
  const [tab, setTab] = useState<PharmTab>('drugs');
  const [search, setSearch] = useState('');
  const [msg, setMsg] = useState('');
  const [err, setErr] = useState('');
  const [drugForm, setDrugForm] = useState({ name: '', genericName: '', form: 'Tablet', strength: '500mg', reorderLevel: '20' });
  const [receiveForm, setReceiveForm] = useState({
    locationId: '',
    drugId: '',
    itemName: '',
    batchNumber: '',
    expiryDate: new Date(Date.now() + 365 * 86400000).toISOString().slice(0, 10),
    quantity: '50',
    mrp: '10',
    manufacturer: '',
  });
  const [dispenseTarget, setDispenseTarget] = useState<QueueRow | null>(null);
  const [dispenseForm, setDispenseForm] = useState({ batchNumber: '', quantity: '1', narcoticAuthCode: '' });

  const { data: drugsPage, isLoading: loadingDrugs, error: pharmErr } = useQuery<{ content?: DrugRow[] }>({
    queryKey: ['pharm-drugs', search],
    queryFn: () => pharmacyApi.listDrugs(search || undefined, 0, 100),
    retry: false,
  });

  const { data: locations = [] } = useQuery<StockLocationRow[]>({
    queryKey: ['pharm-locations'],
    queryFn: () => pharmacyApi.listLocations(),
    enabled: !pharmErr,
    retry: false,
  });

  const { data: stockPage, isLoading: loadingStock } = useQuery<{ content?: StockRow[] }>({
    queryKey: ['pharm-stock'],
    queryFn: () => pharmacyApi.listStock(undefined, 0, 100),
    enabled: (tab === 'stock' || tab === 'queue') && !pharmErr,
    retry: false,
  });

  const { data: queuePage, isLoading: loadingQueue } = useQuery<{ content?: QueueRow[] }>({
    queryKey: ['pharm-queue'],
    queryFn: () => pharmacyApi.getDispenseQueue(),
    enabled: tab === 'queue' && !pharmErr,
    refetchInterval: 15_000,
    retry: false,
  });

  const { data: alerts = [], isLoading: loadingAlerts } = useQuery<AlertRow[]>({
    queryKey: ['pharm-alerts'],
    queryFn: () => pharmacyApi.getAlerts(),
    enabled: tab === 'alerts' && !pharmErr,
    retry: false,
  });

  const dispenseMut = useMutation({
    mutationFn: (e: React.FormEvent) => {
      e.preventDefault();
      if (!dispenseTarget) throw new Error('Select a queue item first');
      return pharmacyApi.dispense({
        medicationOrderId: dispenseTarget.medicationOrderId,
        queueItemId: dispenseTarget.id,
        quantity: Number(dispenseForm.quantity) || 1,
        batchNumber: dispenseForm.batchNumber.trim(),
        narcoticAuthorizationCode: dispenseForm.narcoticAuthCode.trim() || undefined,
        dispensedBy: user?.id ?? 1,
      });
    },
    onSuccess: (resp: { dispenseId?: number; batchNumber?: string }) => {
      setErr('');
      setMsg(`Dispensed #${resp.dispenseId ?? 'OK'} (Batch ${resp.batchNumber ?? dispenseForm.batchNumber}).`);
      setDispenseTarget(null);
      setDispenseForm({ batchNumber: '', quantity: '1', narcoticAuthCode: '' });
      qc.invalidateQueries({ queryKey: ['pharm-queue'] });
      qc.invalidateQueries({ queryKey: ['pharm-stock'] });
      qc.invalidateQueries({ queryKey: ['pharm-alerts'] });
    },
    onError: (e: unknown) => {
      const ex = e as { response?: { data?: { message?: string; detail?: string; error?: string } } };
      setErr(ex?.response?.data?.message ?? ex?.response?.data?.detail ?? ex?.response?.data?.error ?? 'Dispense failed');
      setMsg('');
    },
  });

  const createDrugMut = useMutation({
    mutationFn: (e: React.FormEvent) => {
      e.preventDefault();
      return pharmacyApi.createDrug({
        name: drugForm.name.trim(),
        genericName: drugForm.genericName.trim() || undefined,
        form: drugForm.form.trim() || undefined,
        strength: drugForm.strength.trim() || undefined,
        reorderLevel: Number(drugForm.reorderLevel) || 0,
      });
    },
    onSuccess: (created: DrugRow) => {
      setErr('');
      setMsg(`Added formulary item: ${created.name}`);
      setDrugForm({ name: '', genericName: '', form: 'Tablet', strength: '500mg', reorderLevel: '20' });
      qc.invalidateQueries({ queryKey: ['pharm-drugs'] });
    },
    onError: (e: unknown) => {
      const ex = e as { response?: { data?: { message?: string; detail?: string; error?: string } } };
      setErr(ex?.response?.data?.message ?? ex?.response?.data?.detail ?? ex?.response?.data?.error ?? 'Failed to add drug');
      setMsg('');
    },
  });

  const receiveStockMut = useMutation({
    mutationFn: (e: React.FormEvent) => {
      e.preventDefault();
      const locId = Number(receiveForm.locationId || locations[0]?.id || 0);
      if (!locId) throw new Error('No active pharmacy stock location found');
      const matchedDrug = drugsList.find((d) => String(d.id) === receiveForm.drugId);
      const itemName = (receiveForm.itemName.trim() || matchedDrug?.name || '').trim();
      if (!itemName) throw new Error('Select a formulary drug or enter an item name');
      return pharmacyApi.receiveStock({
        locationId: locId,
        drugId: matchedDrug ? matchedDrug.id : undefined,
        itemName,
        batchNumber: receiveForm.batchNumber.trim(),
        expiryDate: receiveForm.expiryDate,
        quantity: Number(receiveForm.quantity) || 1,
        mrp: receiveForm.mrp ? Number(receiveForm.mrp) : undefined,
        manufacturer: receiveForm.manufacturer.trim() || undefined,
      });
    },
    onSuccess: (saved: StockRow) => {
      setErr('');
      setMsg(`Received ${saved.quantity ?? receiveForm.quantity} units of ${saved.itemName ?? 'stock'} (Batch ${saved.batchNumber}).`);
      setReceiveForm((prev) => ({ ...prev, batchNumber: '', quantity: '50' }));
      qc.invalidateQueries({ queryKey: ['pharm-stock'] });
      qc.invalidateQueries({ queryKey: ['pharm-alerts'] });
    },
    onError: (e: unknown) => {
      const ex = e as { response?: { data?: { message?: string; detail?: string; error?: string } }; message?: string };
      setErr(ex?.response?.data?.message ?? ex?.response?.data?.detail ?? ex?.response?.data?.error ?? ex?.message ?? 'Failed to receive stock');
      setMsg('');
    },
  });

  const drugsList = drugsPage?.content ?? [];
  const stockList = stockPage?.content ?? [];

  return (
    <div className="page">
      <header className="page-head">
        <div>
          <h1>Pharmacy &amp; Formulary</h1>
          <p>Search drug formulary, inspect batch stock, dispense queue and alerts.</p>
        </div>
      </header>

      <ServiceOfflineBanner error={pharmErr} serviceName="Pharmacy Service" profileHint="clinical-extended" />

      {err && (
        <div
          role="alert"
          className="mb-4 px-4 py-3 text-sm"
          style={{ border: '1px solid var(--alert)', background: 'var(--alert-bg)', color: 'var(--alert)' }}
        >
          {err}
        </div>
      )}
      {msg && (
        <div
          role="status"
          className="mb-4 px-4 py-3 text-sm"
          style={{ border: '1px solid var(--ink)', background: 'var(--green-tint)', color: 'var(--ink)' }}
        >
          {msg}
        </div>
      )}

      {/* Segmented Tabs */}
      <div className="mb-5">
        <div
          className="inline-flex max-w-full overflow-x-auto"
          style={{ border: '1px solid var(--line)' }}
          role="tablist"
          aria-label="Pharmacy sections"
        >
          {PHARM_TABS.map((t, idx) => (
            <button
              key={t.id}
              type="button"
              role="tab"
              aria-selected={tab === t.id}
              onClick={() => setTab(t.id)}
              className="min-h-[44px] px-4 inline-flex items-center gap-2 text-[14px] cursor-pointer whitespace-nowrap"
              style={{
                borderLeft: idx > 0 ? '1px solid var(--line)' : undefined,
                background: tab === t.id ? 'var(--green-700)' : 'var(--surface)',
                color: tab === t.id ? '#ffffff' : 'var(--ink)',
                fontWeight: tab === t.id ? 600 : 500,
              }}
            >
              {t.id === 'drugs' && <Pill size={18} strokeWidth={1.5} />}
              {t.label}
            </button>
          ))}
        </div>
      </div>

      {tab === 'drugs' && !pharmErr && (
        <div className="dash-grid">
          <section className="panel span-8 space-y-4">
            <div className="panel-head flex-wrap mb-0">
              <h2>Drug formulary ({drugsList.length})</h2>
              <div className="relative w-full sm:w-72">
                <Search
                  size={18}
                  strokeWidth={1.5}
                  className="pointer-events-none absolute left-3 top-1/2 -translate-y-1/2"
                  style={{ color: 'var(--muted)' }}
                />
                <input
                  aria-label="Filter drugs by name"
                  className="search-input"
                  style={{ borderRight: '1px solid var(--line)', borderRadius: '2px' }}
                  placeholder="Filter drugs by name..."
                  value={search}
                  onChange={(e) => setSearch(e.target.value)}
                />
              </div>
            </div>

            {loadingDrugs ? (
              <div className="space-y-2" aria-label="Loading drugs">
                {[0, 1, 2].map((i) => (
                  <div key={i} className="skeleton-box h-[56px] w-full" />
                ))}
              </div>
            ) : drugsList.length === 0 ? (
              <div
                className="p-8 text-center space-y-3"
                style={{ border: '1px solid var(--line)', background: 'var(--bg)' }}
              >
                <p className="text-sm" style={{ color: 'var(--muted)' }}>
                  {search ? `No formulary drugs matched “${search}”.` : 'No formulary drugs found.'}
                </p>
                {search ? (
                  <button type="button" className="btn ghost" onClick={() => setSearch('')}>
                    Clear filter
                  </button>
                ) : (
                  <button
                    type="button"
                    className="btn ghost"
                    onClick={() => qc.invalidateQueries({ queryKey: ['pharm-drugs'] })}
                  >
                    Refresh formulary
                  </button>
                )}
              </div>
            ) : (
              <div className="overflow-x-auto">
                <table className="w-full text-[14px] border-collapse">
                  <thead>
                    <tr className="text-left text-[12px] uppercase tracking-wider" style={{ color: 'var(--muted)' }}>
                      <th className="py-3 pr-4 font-medium">ID</th>
                      <th className="py-3 pr-4 font-medium">Drug / Generic</th>
                      <th className="py-3 pr-4 font-medium">Form / Strength</th>
                      <th className="py-3 text-right font-medium">Reorder level</th>
                    </tr>
                  </thead>
                  <tbody>
                    {drugsList.map((d) => (
                      <tr
                        key={d.id}
                        className="transition-colors hover:bg-[var(--bg)]"
                        style={{ height: '56px', borderTop: '1px solid var(--line)' }}
                      >
                        <td className="py-2 pr-4 font-mono text-[13px] whitespace-nowrap" style={{ color: 'var(--muted)' }}>
                          {d.id}
                        </td>
                        <td className="py-2 pr-4 font-medium whitespace-nowrap" style={{ color: 'var(--ink)' }}>
                          {d.name ?? d.genericName ?? d.brandName}
                        </td>
                        <td className="py-2 pr-4 whitespace-nowrap" style={{ color: 'var(--muted)' }}>
                          {[d.form ?? d.dosageForm, d.strength].filter(Boolean).join(' · ') || '—'}
                        </td>
                        <td className="py-2 text-right tabular-nums whitespace-nowrap">{d.reorderLevel ?? '—'}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </section>

          <form className="panel span-4 h-fit flex flex-col gap-3" onSubmit={(e) => createDrugMut.mutate(e)}>
            <div className="panel-head mb-2">
              <h2 className="flex items-center gap-2">
                <Plus size={18} strokeWidth={1.5} style={{ color: 'var(--green-deep)' }} />
                Add formulary drug
              </h2>
            </div>

            <div>
              <label htmlFor="pharm-name" className="text-xs block mb-1" style={{ color: 'var(--muted)' }}>
                Drug name *
              </label>
              <input
                id="pharm-name"
                className="input"
                placeholder="Drug Name *"
                value={drugForm.name}
                onChange={(e) => setDrugForm({ ...drugForm, name: e.target.value })}
                required
              />
            </div>

            <div>
              <label htmlFor="pharm-generic" className="text-xs block mb-1" style={{ color: 'var(--muted)' }}>
                Generic name
              </label>
              <input
                id="pharm-generic"
                className="input"
                placeholder="Generic Name"
                value={drugForm.genericName}
                onChange={(e) => setDrugForm({ ...drugForm, genericName: e.target.value })}
              />
            </div>

            <div className="grid grid-cols-2 gap-2">
              <div>
                <label htmlFor="pharm-form" className="text-xs block mb-1" style={{ color: 'var(--muted)' }}>
                  Form
                </label>
                <input
                  id="pharm-form"
                  className="input"
                  placeholder="Form (Tablet)"
                  value={drugForm.form}
                  onChange={(e) => setDrugForm({ ...drugForm, form: e.target.value })}
                />
              </div>
              <div>
                <label htmlFor="pharm-strength" className="text-xs block mb-1" style={{ color: 'var(--muted)' }}>
                  Strength
                </label>
                <input
                  id="pharm-strength"
                  className="input"
                  placeholder="Strength (500mg)"
                  value={drugForm.strength}
                  onChange={(e) => setDrugForm({ ...drugForm, strength: e.target.value })}
                />
              </div>
            </div>

            <div>
              <label htmlFor="pharm-reorder" className="text-xs block mb-1" style={{ color: 'var(--muted)' }}>
                Reorder level
              </label>
              <input
                id="pharm-reorder"
                className="input"
                type="number"
                min={0}
                placeholder="Reorder Level"
                value={drugForm.reorderLevel}
                onChange={(e) => setDrugForm({ ...drugForm, reorderLevel: e.target.value })}
              />
            </div>

            <button type="submit" className="btn w-full mt-1" disabled={createDrugMut.isPending}>
              {createDrugMut.isPending ? 'Adding…' : 'Add drug'}
            </button>
          </form>
        </div>
      )}

      {tab === 'stock' && !pharmErr && (
        <div className="dash-grid">
          <section className="panel span-8 space-y-4">
            <div className="panel-head mb-0">
              <h2>Stock batches ({stockList.length})</h2>
            </div>
            {loadingStock ? (
              <div className="space-y-2" aria-label="Loading stock">
                <div className="skeleton-box h-[120px] w-full" />
              </div>
            ) : stockList.length === 0 ? (
              <p className="text-sm m-0" style={{ color: 'var(--muted)' }}>
                No stock batches recorded. Receive a batch using the form on the right.
              </p>
            ) : (
              <div className="t-wrap">
                <table className="t">
                  <thead>
                    <tr>
                      <th>Item</th>
                      <th>Location</th>
                      <th>Batch</th>
                      <th>Expiry</th>
                      <th className="text-right">Qty</th>
                      <th className="text-right">MRP</th>
                    </tr>
                  </thead>
                  <tbody>
                    {stockList.map((s) => (
                      <tr key={s.id}>
                        <td className="font-medium">{s.itemName ?? '—'}</td>
                        <td className="text-xs" style={{ color: 'var(--muted)' }}>{s.locationName ?? '—'}</td>
                        <td className="font-mono text-xs">{s.batchNumber ?? '—'}</td>
                        <td>{s.expiryDate ?? '—'}</td>
                        <td className="text-right tabular-nums">{s.quantity ?? 0}</td>
                        <td className="text-right tabular-nums">{s.mrp ?? '—'}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </section>

          <form className="panel span-4 h-fit flex flex-col gap-3" onSubmit={(e) => receiveStockMut.mutate(e)}>
            <div className="panel-head mb-2">
              <h2 className="flex items-center gap-2">
                <Plus size={18} strokeWidth={1.5} style={{ color: 'var(--green-deep)' }} />
                Receive stock batch
              </h2>
            </div>

            <div>
              <label htmlFor="recv-loc" className="text-xs block mb-1" style={{ color: 'var(--muted)' }}>
                Stock location *
              </label>
              <select
                id="recv-loc"
                className="input"
                value={receiveForm.locationId || String(locations[0]?.id ?? '')}
                onChange={(e) => setReceiveForm({ ...receiveForm, locationId: e.target.value })}
                required
              >
                {locations.length === 0 ? (
                  <option value="">Main Pharmacy</option>
                ) : (
                  locations.map((loc) => (
                    <option key={loc.id} value={String(loc.id)}>
                      {loc.name}
                    </option>
                  ))
                )}
              </select>
            </div>

            <div>
              <label htmlFor="recv-drug" className="text-xs block mb-1" style={{ color: 'var(--muted)' }}>
                Formulary drug *
              </label>
              <select
                id="recv-drug"
                className="input"
                value={receiveForm.drugId}
                onChange={(e) => {
                  const chosen = drugsList.find((d) => String(d.id) === e.target.value);
                  setReceiveForm({
                    ...receiveForm,
                    drugId: e.target.value,
                    itemName: chosen?.name ?? receiveForm.itemName,
                  });
                }}
                required
              >
                <option value="">Select drug...</option>
                {drugsList.map((d) => (
                  <option key={d.id} value={String(d.id)}>
                    {d.name} {d.strength ? `(${d.strength})` : ''}
                  </option>
                ))}
              </select>
            </div>

            <div className="grid grid-cols-2 gap-2">
              <div>
                <label htmlFor="recv-batch" className="text-xs block mb-1" style={{ color: 'var(--muted)' }}>
                  Batch # *
                </label>
                <input
                  id="recv-batch"
                  className="input"
                  placeholder="e.g. BATCH-2026-01"
                  value={receiveForm.batchNumber}
                  onChange={(e) => setReceiveForm({ ...receiveForm, batchNumber: e.target.value })}
                  required
                />
              </div>
              <div>
                <label htmlFor="recv-exp" className="text-xs block mb-1" style={{ color: 'var(--muted)' }}>
                  Expiry date *
                </label>
                <input
                  id="recv-exp"
                  type="date"
                  className="input"
                  value={receiveForm.expiryDate}
                  onChange={(e) => setReceiveForm({ ...receiveForm, expiryDate: e.target.value })}
                  required
                />
              </div>
            </div>

            <div className="grid grid-cols-2 gap-2">
              <div>
                <label htmlFor="recv-qty" className="text-xs block mb-1" style={{ color: 'var(--muted)' }}>
                  Quantity *
                </label>
                <input
                  id="recv-qty"
                  type="number"
                  min={1}
                  className="input"
                  value={receiveForm.quantity}
                  onChange={(e) => setReceiveForm({ ...receiveForm, quantity: e.target.value })}
                  required
                />
              </div>
              <div>
                <label htmlFor="recv-mrp" className="text-xs block mb-1" style={{ color: 'var(--muted)' }}>
                  MRP (INR)
                </label>
                <input
                  id="recv-mrp"
                  type="number"
                  min={0}
                  step="0.01"
                  className="input"
                  value={receiveForm.mrp}
                  onChange={(e) => setReceiveForm({ ...receiveForm, mrp: e.target.value })}
                />
              </div>
            </div>

            <button type="submit" className="btn w-full mt-1" disabled={receiveStockMut.isPending}>
              {receiveStockMut.isPending ? 'Receiving…' : 'Receive stock'}
            </button>
          </form>
        </div>
      )}

      {(tab === 'queue' || tab === 'alerts') && !pharmErr && (
        <section className="panel space-y-4">
          <div className="panel-head mb-0">
            <h2 className="capitalize">{tab}</h2>
          </div>
          {loadingQueue || loadingAlerts ? (
            <div className="space-y-2" aria-label={`Loading ${tab}`}>
              <div className="skeleton-box h-[120px] w-full" />
            </div>
          ) : tab === 'queue' ? (
            <div className="space-y-4">
              {(queuePage?.content ?? []).length === 0 ? (
                <p className="text-sm m-0" style={{ color: 'var(--muted)' }}>No pending prescriptions in dispense queue.</p>
              ) : (
                <div className="t-wrap">
                  <table className="t">
                    <thead>
                      <tr>
                        <th>Order #</th>
                        <th>Drug</th>
                        <th>Regimen</th>
                        <th>Qty</th>
                        <th>Status</th>
                        <th className="text-right">Action</th>
                      </tr>
                    </thead>
                    <tbody>
                      {(queuePage?.content ?? []).map((q) => (
                        <tr key={q.id}>
                          <td className="font-mono text-xs">#{q.medicationOrderId}</td>
                          <td className="font-medium">{q.drugName ?? '—'} {q.isStat && <span className="chip bad">STAT</span>}</td>
                          <td className="text-xs">{[q.dose, q.frequency].filter(Boolean).join(' · ') || '—'}</td>
                          <td className="tabular-nums">{q.requestedQuantity ?? 1}</td>
                          <td><span className="chip warn">{q.status ?? 'PENDING'}</span></td>
                          <td className="text-right">
                            <button
                              type="button"
                              className="btn text-xs px-2.5"
                              onClick={() => {
                                const key = (q.drugName ?? '').toLowerCase().split(/\s+/)[0];
                                const suggested = stockList.find(
                                  (s) => (s.quantity ?? 0) > 0 && key && (s.itemName ?? '').toLowerCase().includes(key),
                                );
                                setDispenseTarget(q);
                                setDispenseForm({
                                  batchNumber: suggested?.batchNumber ?? '',
                                  quantity: String(q.requestedQuantity ?? 1),
                                  narcoticAuthCode: '',
                                });
                              }}
                            >
                              Dispense
                            </button>
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}

              {dispenseTarget && (
                <form className="panel-mint space-y-3" onSubmit={(e) => dispenseMut.mutate(e)}>
                  <div className="flex items-center justify-between">
                    <b>Dispense Order #{dispenseTarget.medicationOrderId} — {dispenseTarget.drugName}</b>
                    <button type="button" className="btn ghost text-xs" onClick={() => setDispenseTarget(null)}>Cancel</button>
                  </div>
                  <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
                    <div className="field">
                      <label htmlFor="disp-batch">Batch Number *</label>
                      <input
                        id="disp-batch"
                        list="disp-batch-options"
                        placeholder="Select or enter batch..."
                        value={dispenseForm.batchNumber}
                        onChange={(e) => setDispenseForm({ ...dispenseForm, batchNumber: e.target.value })}
                        required
                      />
                      <datalist id="disp-batch-options">
                        {stockList
                          .filter((s) => (s.quantity ?? 0) > 0 && s.batchNumber)
                          .map((s) => (
                            <option key={s.id} value={s.batchNumber}>
                              {s.itemName} (Avail: {s.quantity}, Exp: {s.expiryDate})
                            </option>
                          ))}
                      </datalist>
                    </div>
                    <div className="field">
                      <label htmlFor="disp-qty">Quantity *</label>
                      <input
                        id="disp-qty"
                        type="number"
                        min={1}
                        value={dispenseForm.quantity}
                        onChange={(e) => setDispenseForm({ ...dispenseForm, quantity: e.target.value })}
                        required
                      />
                    </div>
                    <div className="field">
                      <label htmlFor="disp-narc">Narcotic Auth Code (if Schedule X)</label>
                      <input
                        id="disp-narc"
                        value={dispenseForm.narcoticAuthCode}
                        onChange={(e) => setDispenseForm({ ...dispenseForm, narcoticAuthCode: e.target.value })}
                      />
                    </div>
                  </div>
                  <button type="submit" className="btn" disabled={dispenseMut.isPending}>
                    {dispenseMut.isPending ? 'Dispensing…' : 'Confirm Dispense'}
                  </button>
                </form>
              )}
            </div>
          ) : alerts.length === 0 ? (
            <p className="text-sm m-0" style={{ color: 'var(--muted)' }}>No stock or expiry alerts.</p>
          ) : (
            <div className="t-wrap">
              <table className="t">
                <thead>
                  <tr>
                    <th>Alert</th>
                    <th>Item</th>
                    <th>Batch</th>
                    <th>Qty / Expiry</th>
                  </tr>
                </thead>
                <tbody>
                  {alerts.map((a, idx) => (
                    <tr key={idx}>
                      <td><span className="chip warn">{a.alertType ?? 'ALERT'}</span></td>
                      <td>{a.itemName ?? a.message ?? '—'}</td>
                      <td className="font-mono text-xs">{a.batchNumber ?? '—'}</td>
                      <td className="text-xs">{[a.quantity != null ? `Qty ${a.quantity}` : null, a.expiryDate].filter(Boolean).join(' · ') || '—'}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </section>
      )}
    </div>
  );
}
