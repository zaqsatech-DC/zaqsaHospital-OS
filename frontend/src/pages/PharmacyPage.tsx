import React, { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { pharmacyApi } from '../lib/api';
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

const PHARM_TABS: { id: PharmTab; label: string }[] = [
  { id: 'drugs', label: 'Drugs' },
  { id: 'stock', label: 'Stock' },
  { id: 'queue', label: 'Queue' },
  { id: 'alerts', label: 'Alerts' },
];

export default function PharmacyPage() {
  const qc = useQueryClient();
  const [tab, setTab] = useState<PharmTab>('drugs');
  const [search, setSearch] = useState('');
  const [msg, setMsg] = useState('');
  const [err, setErr] = useState('');
  const [drugForm, setDrugForm] = useState({ name: '', genericName: '', form: 'Tablet', strength: '500mg', reorderLevel: '20' });

  const { data: drugsPage, isLoading: loadingDrugs, error: pharmErr } = useQuery<{ content?: DrugRow[] }>({
    queryKey: ['pharm-drugs', search],
    queryFn: () => pharmacyApi.listDrugs(search || undefined),
    retry: false,
  });

  const { data: stockPage, isLoading: loadingStock } = useQuery({
    queryKey: ['pharm-stock'],
    queryFn: () => pharmacyApi.listStock(),
    enabled: tab === 'stock' && !pharmErr,
    retry: false,
  });

  const { data: queuePage, isLoading: loadingQueue } = useQuery({
    queryKey: ['pharm-queue'],
    queryFn: () => pharmacyApi.getDispenseQueue(),
    enabled: tab === 'queue' && !pharmErr,
    retry: false,
  });

  const { data: alerts = [], isLoading: loadingAlerts } = useQuery<unknown[]>({
    queryKey: ['pharm-alerts'],
    queryFn: () => pharmacyApi.getAlerts(),
    enabled: tab === 'alerts' && !pharmErr,
    retry: false,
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

  const drugsList = drugsPage?.content ?? [];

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
                background: tab === t.id ? 'var(--green)' : 'var(--surface)',
                color: 'var(--ink)',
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

      {tab !== 'drugs' && !pharmErr && (
        <section className="panel space-y-3">
          <div className="panel-head mb-0">
            <h2 className="capitalize">{tab}</h2>
          </div>
          {loadingStock || loadingQueue || loadingAlerts ? (
            <div className="space-y-2" aria-label={`Loading ${tab}`}>
              <div className="skeleton-box h-[120px] w-full" />
            </div>
          ) : (
            <pre
              className="p-4 text-xs overflow-x-auto"
              style={{ background: 'var(--bg)', border: '1px solid var(--line)', color: 'var(--ink)' }}
            >
              {JSON.stringify(tab === 'stock' ? stockPage : tab === 'queue' ? queuePage : alerts, null, 2)}
            </pre>
          )}
        </section>
      )}
    </div>
  );
}
