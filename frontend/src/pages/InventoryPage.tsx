import React, { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { inventoryApi } from '../lib/api';
import { useAuth } from '../contexts/AuthContext';
import { ServiceOfflineBanner } from '../components/ServiceOfflineBanner';
import { ShoppingCart, Plus } from 'lucide-react';

type InvTab = 'biomedical' | 'vendors' | 'requests' | 'orders';

const TABS: { id: InvTab; label: string }[] = [
  { id: 'biomedical', label: 'Biomedical Assets' },
  { id: 'vendors',    label: 'Vendors' },
  { id: 'requests',   label: 'Purchase Requests' },
  { id: 'orders',     label: 'Purchase Orders' },
];

export default function InventoryPage() {
  const { user } = useAuth();
  const qc = useQueryClient();
  const branchId = user?.branchId ?? 1;
  const [tab, setTab] = useState<InvTab>('biomedical');
  const [msg, setMsg] = useState('');
  const [err, setErr] = useState('');
  const [assetForm, setAssetForm] = useState({
    assetName: '',
    assetCode: '',
    make: '',
    model: '',
    serialNumber: '',
    location: '',
  });

  const { data: bioAssets = [], isLoading: loadingBio, error: bioErr } = useQuery<unknown[]>({
    queryKey: ['inv-bio', branchId],
    queryFn: () => inventoryApi.listBiomedicalAssets(branchId),
    enabled: tab === 'biomedical',
    retry: false,
  });

  const { data: vendors = [], isLoading: loadingVendors, error: vendErr } = useQuery<unknown[]>({
    queryKey: ['inv-vendors'],
    queryFn: () => inventoryApi.listVendors(),
    enabled: tab === 'vendors',
    retry: false,
  });

  const { data: prs = [], isLoading: loadingPrs, error: prErr } = useQuery<unknown[]>({
    queryKey: ['inv-prs'],
    queryFn: () => inventoryApi.listPurchaseRequests(),
    enabled: tab === 'requests',
    retry: false,
  });

  const { data: pos = [], isLoading: loadingPos, error: poErr } = useQuery<unknown[]>({
    queryKey: ['inv-pos'],
    queryFn: () => inventoryApi.listPurchaseOrders(),
    enabled: tab === 'orders',
    retry: false,
  });

  const registerAssetMut = useMutation({
    mutationFn: (e: React.FormEvent) => {
      e.preventDefault();
      return inventoryApi.registerBiomedicalAsset({
        branchId,
        assetName: assetForm.assetName.trim(),
        assetCode: assetForm.assetCode.trim().toUpperCase(),
        make: assetForm.make || undefined,
        model: assetForm.model || undefined,
        serialNumber: assetForm.serialNumber || undefined,
        location: assetForm.location || undefined,
      });
    },
    onSuccess: (created: { assetCode?: string }) => {
      setErr('');
      setMsg(`Registered biomedical asset ${created.assetCode ?? 'OK'}.`);
      setAssetForm({ assetName: '', assetCode: '', make: '', model: '', serialNumber: '', location: '' });
      qc.invalidateQueries({ queryKey: ['inv-bio', branchId] });
    },
    onError: (e: unknown) => {
      const ex = e as { response?: { data?: { message?: string; detail?: string; error?: string } } };
      setErr(ex?.response?.data?.message ?? ex?.response?.data?.detail ?? ex?.response?.data?.error ?? 'Asset registration failed');
      setMsg('');
    },
  });

  const activeError = bioErr ?? vendErr ?? prErr ?? poErr;
  const activeLoading = loadingBio || loadingVendors || loadingPrs || loadingPos;
  const activeData =
    tab === 'biomedical' ? bioAssets :
    tab === 'vendors'    ? vendors :
    tab === 'requests'   ? prs : pos;
  const activeTabLabel = TABS.find((t) => t.id === tab)?.label ?? tab;

  return (
    <div className="page">
      <header className="page-head">
        <div>
          <h1>Inventory, Procurement &amp; Assets</h1>
          <p>Vendors, purchase workflows and biomedical asset registry.</p>
        </div>
      </header>

      <ServiceOfflineBanner error={activeError} serviceName="Inventory Service" profileHint="erp" />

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
          aria-label="Inventory sections"
        >
          {TABS.map((t, idx) => (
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
              {t.id === 'biomedical' && <ShoppingCart size={18} strokeWidth={1.5} />}
              {t.label}
            </button>
          ))}
        </div>
      </div>

      {!activeError && (
        <div className="dash-grid">
          <section className={tab === 'biomedical' ? 'panel span-8 space-y-4' : 'panel span-12 space-y-4'}>
            <div className="panel-head mb-0">
              <h2>
                {activeTabLabel} ({activeData.length})
              </h2>
            </div>

            {activeLoading ? (
              <div className="space-y-2" aria-label={`Loading ${activeTabLabel}`}>
                {[0, 1, 2].map((i) => (
                  <div key={i} className="skeleton-box h-[56px] w-full" />
                ))}
              </div>
            ) : activeData.length === 0 ? (
              <div
                className="p-8 text-center space-y-3"
                style={{ border: '1px solid var(--line)', background: 'var(--bg)' }}
              >
                <p className="text-sm" style={{ color: 'var(--muted)' }}>
                  No records found in {activeTabLabel}.
                </p>
                <button
                  type="button"
                  className="btn ghost"
                  onClick={() => qc.invalidateQueries({ queryKey: ['inv-bio'] })}
                >
                  Refresh {activeTabLabel.toLowerCase()}
                </button>
              </div>
            ) : (
              <pre
                className="p-4 text-xs overflow-x-auto"
                style={{ background: 'var(--bg)', border: '1px solid var(--line)', color: 'var(--ink)' }}
              >
                {JSON.stringify(activeData, null, 2)}
              </pre>
            )}
          </section>

          {tab === 'biomedical' && (
            <form className="panel span-4 h-fit flex flex-col gap-3" onSubmit={(e) => registerAssetMut.mutate(e)}>
              <div className="panel-head mb-2">
                <h2 className="flex items-center gap-2">
                  <Plus size={18} strokeWidth={1.5} style={{ color: 'var(--green-deep)' }} />
                  Register asset
                </h2>
              </div>

              <div>
                <label htmlFor="inv-asset-name" className="text-xs block mb-1" style={{ color: 'var(--muted)' }}>
                  Asset name *
                </label>
                <input
                  id="inv-asset-name"
                  className="input"
                  placeholder="Asset Name (e.g. Ventilator) *"
                  value={assetForm.assetName}
                  onChange={(e) => setAssetForm({ ...assetForm, assetName: e.target.value })}
                  required
                />
              </div>

              <div>
                <label htmlFor="inv-asset-code" className="text-xs block mb-1" style={{ color: 'var(--muted)' }}>
                  Asset code *
                </label>
                <input
                  id="inv-asset-code"
                  className="input"
                  placeholder="Asset Code (e.g. BIO-001) *"
                  value={assetForm.assetCode}
                  onChange={(e) => setAssetForm({ ...assetForm, assetCode: e.target.value.toUpperCase() })}
                  required
                />
              </div>

              <div className="grid grid-cols-2 gap-2">
                <div>
                  <label htmlFor="inv-make" className="text-xs block mb-1" style={{ color: 'var(--muted)' }}>
                    Make
                  </label>
                  <input
                    id="inv-make"
                    className="input"
                    placeholder="Make"
                    value={assetForm.make}
                    onChange={(e) => setAssetForm({ ...assetForm, make: e.target.value })}
                  />
                </div>
                <div>
                  <label htmlFor="inv-model" className="text-xs block mb-1" style={{ color: 'var(--muted)' }}>
                    Model
                  </label>
                  <input
                    id="inv-model"
                    className="input"
                    placeholder="Model"
                    value={assetForm.model}
                    onChange={(e) => setAssetForm({ ...assetForm, model: e.target.value })}
                  />
                </div>
              </div>

              <div>
                <label htmlFor="inv-serial" className="text-xs block mb-1" style={{ color: 'var(--muted)' }}>
                  Serial number
                </label>
                <input
                  id="inv-serial"
                  className="input"
                  placeholder="Serial Number"
                  value={assetForm.serialNumber}
                  onChange={(e) => setAssetForm({ ...assetForm, serialNumber: e.target.value })}
                />
              </div>

              <div>
                <label htmlFor="inv-location" className="text-xs block mb-1" style={{ color: 'var(--muted)' }}>
                  Location
                </label>
                <input
                  id="inv-location"
                  className="input"
                  placeholder="Location (e.g. Medical ICU)"
                  value={assetForm.location}
                  onChange={(e) => setAssetForm({ ...assetForm, location: e.target.value })}
                />
              </div>

              <button type="submit" className="btn w-full mt-1" disabled={registerAssetMut.isPending}>
                {registerAssetMut.isPending ? 'Registering…' : 'Register asset'}
              </button>
            </form>
          )}
        </div>
      )}
    </div>
  );
}
