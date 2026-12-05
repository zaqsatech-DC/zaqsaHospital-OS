import React, { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { orgApi, superAdminApi } from '../lib/api';
import { useAuth } from '../contexts/AuthContext';
import { PLATFORM_ROLE_STRUCTURE } from '../lib/roles';
import {
  Building2,
  Check,
  Crown,
  Layers,
  Plus,
  Shield,
  Sliders,
  Users,
  X,
} from 'lucide-react';

interface FeatureInfo {
  key: string;
  name: string;
  category: string;
  description: string;
  enabled: boolean;
  includedInPlans: string[];
}

interface SubscriptionInfo {
  planCode: string;
  subscriptionStatus: string;
  billingCycle: string;
  monthlyPriceInr: number;
  maxBranches: number;
  maxUsers: number;
  notes?: string;
  updatedBy?: string;
}

interface TenantSummary {
  id: number;
  uuid: string;
  name: string;
  slug: string;
  plan: string;
  status: string;
  contactEmail: string;
  contactPhone?: string;
  address?: string;
  branchCount: number;
  userCount: number;
  subscription: SubscriptionInfo;
  enabledFeatures: string[];
  features: FeatureInfo[];
}

interface RoleStructureRow {
  slug: string;
  displayName: string;
  who: string;
  responsibilities: string;
  platformOnly: boolean;
}

interface BranchRow {
  id: number;
  name: string;
  code: string;
  city?: string;
  bedCapacity: number;
  isActive: boolean;
}

interface UserRow {
  id: number;
  username: string;
  fullName: string;
  email?: string;
  status: string;
  roles: string[];
}

type AdminTab = 'tenants' | 'roles' | 'directory';

const PLAN_OPTIONS = ['STARTER', 'PROFESSIONAL', 'ENTERPRISE', 'CUSTOM'];
const SUB_STATUS_OPTIONS = ['ACTIVE', 'TRIAL', 'PAST_DUE', 'SUSPENDED'];

export default function SuperAdminPage() {
  const { user, refreshEntitlements } = useAuth();
  const qc = useQueryClient();

  const [tab, setTab] = useState<AdminTab>('tenants');
  const [selectedTenantId, setSelectedTenantId] = useState<number>(1);
  const [dirTenantId, setDirTenantId] = useState<number>(1);
  const [showCreate, setShowCreate] = useState(false);
  const [err, setErr] = useState('');
  const [msg, setMsg] = useState('');

  // Create tenant form
  const [createForm, setCreateForm] = useState({
    name: '',
    contactEmail: '',
    contactPhone: '',
    address: '',
    planCode: 'PROFESSIONAL',
    branchName: '',
    branchCode: '',
    branchCity: '',
    adminFullName: '',
    adminUsername: '',
    adminPassword: 'Password@123',
  });

  // Subscription & Feature editor states for selected tenant
  const [subForm, setSubForm] = useState({
    planCode: 'ENTERPRISE',
    subscriptionStatus: 'ACTIVE',
    billingCycle: 'ANNUAL',
    monthlyPriceInr: '25000',
    maxBranches: '10',
    maxUsers: '500',
    notes: '',
    applyPlanDefaults: false,
  });
  const [featureMap, setFeatureMap] = useState<Record<string, boolean>>({});

  // Cross-hospital user creation form
  const [userForm, setUserForm] = useState({
    fullName: '',
    username: '',
    email: '',
    password: 'Password@123',
    roleSlug: 'HOSPITAL_ADMIN',
    branchId: '',
  });

  const { data: tenants = [], isLoading: loadingTenants } = useQuery<TenantSummary[]>({
    queryKey: ['sa-tenants'],
    queryFn: () => superAdminApi.listTenants(),
  });

  const { data: rolesStructure = [] } = useQuery<RoleStructureRow[]>({
    queryKey: ['sa-roles'],
    queryFn: () => superAdminApi.getRoles(),
  });

  const { data: dirBranches = [] } = useQuery<BranchRow[]>({
    queryKey: ['sa-dir-branches', dirTenantId],
    queryFn: () => orgApi.listBranches(dirTenantId),
    enabled: tab === 'directory' && dirTenantId > 0,
  });

  const { data: dirUsersPage } = useQuery<{ content: UserRow[]; totalElements: number }>({
    queryKey: ['sa-dir-users', dirTenantId],
    queryFn: () => orgApi.listUsers(dirTenantId, 0, 50),
    enabled: tab === 'directory' && dirTenantId > 0,
  });

  const selectedTenant = tenants.find((t) => t.id === selectedTenantId) ?? tenants[0];

  useEffect(() => {
    if (!selectedTenant) return;
    setSubForm({
      planCode: selectedTenant.subscription?.planCode ?? selectedTenant.plan ?? 'STARTER',
      subscriptionStatus: selectedTenant.subscription?.subscriptionStatus ?? selectedTenant.status ?? 'ACTIVE',
      billingCycle: selectedTenant.subscription?.billingCycle ?? 'MONTHLY',
      monthlyPriceInr: String(selectedTenant.subscription?.monthlyPriceInr ?? 9999),
      maxBranches: String(selectedTenant.subscription?.maxBranches ?? 1),
      maxUsers: String(selectedTenant.subscription?.maxUsers ?? 25),
      notes: selectedTenant.subscription?.notes ?? '',
      applyPlanDefaults: false,
    });
    const nextMap: Record<string, boolean> = {};
    for (const f of selectedTenant.features ?? []) {
      nextMap[f.key] = f.enabled;
    }
    setFeatureMap(nextMap);
  }, [selectedTenant]);

  const onErr = (e: unknown) => {
    const ex = e as { response?: { data?: { detail?: string; message?: string; error?: string } } };
    setErr(ex?.response?.data?.detail ?? ex?.response?.data?.message ?? ex?.response?.data?.error ?? 'Super Admin action failed');
    setMsg('');
  };

  const createTenantMut = useMutation({
    mutationFn: (e: React.FormEvent) => {
      e.preventDefault();
      return superAdminApi.createTenant({
        name: createForm.name.trim(),
        contactEmail: createForm.contactEmail.trim(),
        contactPhone: createForm.contactPhone.trim() || undefined,
        address: createForm.address.trim() || undefined,
        planCode: createForm.planCode,
        branchName: createForm.branchName.trim() || undefined,
        branchCode: createForm.branchCode.trim() || undefined,
        branchCity: createForm.branchCity.trim() || undefined,
        adminFullName: createForm.adminFullName.trim() || undefined,
        adminUsername: createForm.adminUsername.trim() || undefined,
        adminPassword: createForm.adminPassword || undefined,
      });
    },
    onSuccess: (created: TenantSummary) => {
      setErr('');
      setShowCreate(false);
      setCreateForm({
        name: '',
        contactEmail: '',
        contactPhone: '',
        address: '',
        planCode: 'PROFESSIONAL',
        branchName: '',
        branchCode: '',
        branchCity: '',
        adminFullName: '',
        adminUsername: '',
        adminPassword: 'Password@123',
      });
      setSelectedTenantId(created.id);
      setDirTenantId(created.id);
      setMsg(`Onboarded hospital #${created.id}: ${created.name} (${created.plan}).`);
      qc.invalidateQueries({ queryKey: ['sa-tenants'] });
    },
    onError: onErr,
  });

  const saveSubMut = useMutation({
    mutationFn: (e: React.FormEvent) => {
      e.preventDefault();
      if (!selectedTenant) return Promise.reject(new Error('No hospital selected'));
      return superAdminApi.updateSubscription(selectedTenant.id, {
        planCode: subForm.planCode,
        subscriptionStatus: subForm.subscriptionStatus,
        billingCycle: subForm.billingCycle,
        monthlyPriceInr: Number(subForm.monthlyPriceInr) || 0,
        maxBranches: Number(subForm.maxBranches) || 1,
        maxUsers: Number(subForm.maxUsers) || 25,
        notes: subForm.notes || undefined,
        applyPlanDefaults: subForm.applyPlanDefaults,
        features: subForm.applyPlanDefaults ? undefined : featureMap,
      });
    },
    onSuccess: async (updated: TenantSummary) => {
      setErr('');
      setMsg(`Saved subscription & plan for ${updated.name} (${updated.subscription?.planCode}).`);
      qc.invalidateQueries({ queryKey: ['sa-tenants'] });
      if (user?.tenantId === updated.id) await refreshEntitlements();
    },
    onError: onErr,
  });

  const saveFeaturesMut = useMutation({
    mutationFn: (nextFeatures: Record<string, boolean>) => {
      if (!selectedTenant) return Promise.reject(new Error('No hospital selected'));
      return superAdminApi.updateFeatures(selectedTenant.id, nextFeatures);
    },
    onSuccess: async (updated: TenantSummary) => {
      setErr('');
      setMsg(`Updated ${updated.enabledFeatures.length} enabled features for ${updated.name}.`);
      qc.invalidateQueries({ queryKey: ['sa-tenants'] });
      if (user?.tenantId === updated.id) await refreshEntitlements();
    },
    onError: onErr,
  });

  const toggleStatusMut = useMutation({
    mutationFn: ({ id, status }: { id: number; status: string }) => superAdminApi.updateTenantStatus(id, status),
    onSuccess: async (updated: TenantSummary) => {
      setErr('');
      setMsg(`Hospital ${updated.name} is now ${updated.status}.`);
      qc.invalidateQueries({ queryKey: ['sa-tenants'] });
      if (user?.tenantId === updated.id) await refreshEntitlements();
    },
    onError: onErr,
  });

  const createHospitalUserMut = useMutation({
    mutationFn: (e: React.FormEvent) => {
      e.preventDefault();
      const firstBranchId = dirBranches[0]?.id ?? 1;
      return orgApi.createUser({
        tenantId: dirTenantId,
        branchId: userForm.branchId ? Number(userForm.branchId) : firstBranchId,
        fullName: userForm.fullName.trim(),
        username: userForm.username.trim(),
        email: userForm.email.trim() || `${userForm.username.trim()}@zaqsa.hospital`,
        password: userForm.password,
        roleSlugs: [userForm.roleSlug],
      });
    },
    onSuccess: () => {
      setErr('');
      setMsg(`Created staff account ${userForm.username} on Hospital #${dirTenantId}.`);
      setUserForm({ fullName: '', username: '', email: '', password: 'Password@123', roleSlug: 'DOCTOR', branchId: '' });
      qc.invalidateQueries({ queryKey: ['sa-dir-users', dirTenantId] });
      qc.invalidateQueries({ queryKey: ['sa-tenants'] });
    },
    onError: onErr,
  });

  const activeCount = tenants.filter((t) => t.status === 'ACTIVE').length;
  const highTierCount = tenants.filter((t) => ['ENTERPRISE', 'PROFESSIONAL'].includes(t.plan)).length;
  const suspendedCount = tenants.filter((t) => t.status !== 'ACTIVE').length;

  const groupedFeatures = (selectedTenant?.features ?? []).reduce<Record<string, FeatureInfo[]>>((acc, f) => {
    (acc[f.category] = acc[f.category] || []).push(f);
    return acc;
  }, {});

  const canonicalRoles =
    rolesStructure.length > 0
      ? rolesStructure
      : PLATFORM_ROLE_STRUCTURE.map((r) => ({
          slug: r.slug,
          displayName: r.role,
          who: r.who,
          responsibilities: r.scope,
          platformOnly: Boolean(r.platformOnly),
        }));

  const tabs: { id: AdminTab; label: string; icon: React.ReactNode }[] = [
    { id: 'tenants', label: 'Hospitals & Subscriptions', icon: <Building2 size={15} strokeWidth={1.75} /> },
    { id: 'roles', label: 'Role Hierarchy (13 Roles)', icon: <Shield size={15} strokeWidth={1.75} /> },
    { id: 'directory', label: 'Cross-Hospital Directory', icon: <Users size={15} strokeWidth={1.75} /> },
  ];

  return (
    <>
      <section className="hero">
        <div className="hero-inner flex flex-wrap items-end justify-between gap-4">
          <div className="min-w-0">
            <div className="crumb">
              <Link to="/dashboard">Home</Link> / Super Admin
            </div>
            <div className="eyebrow">ZAQSA Platform Control</div>
            <h1>Super Admin &amp; Subscriptions</h1>
            <p>Manage every hospital tenant, subscription plan, module feature toggles, and the 13-role governance structure.</p>
          </div>
          <button type="button" className="btn" onClick={() => { setShowCreate(!showCreate); setTab('tenants'); }}>
            <Plus size={16} strokeWidth={1.75} />
            {showCreate ? 'Close onboarding' : 'Onboard new hospital'}
          </button>
        </div>
      </section>

      <div className="page space-y-6">
        {/* Platform KPIs */}
        <div className="harbor-grid-4">
          <div className="card stat">
            <span className="tag">Hospitals</span>
            <b className="tabular-nums">{tenants.length}</b>
            <span>Registered hospital tenants</span>
          </div>
          <div className="card stat">
            <span className="tag">Active Plans</span>
            <b className="tabular-nums" style={{ color: 'var(--green-700)' }}>{activeCount}</b>
            <span>Live active subscriptions</span>
          </div>
          <div className="card stat">
            <span className="tag">Pro / Enterprise</span>
            <b className="tabular-nums">{highTierCount}</b>
            <span>Multi-department hospitals</span>
          </div>
          <div className="card stat">
            <span className="tag">Roles / Alerts</span>
            <b className="tabular-nums">{canonicalRoles.length}</b>
            <span>{suspendedCount > 0 ? `${suspendedCount} suspended` : 'All tenants healthy'}</span>
          </div>
        </div>

        {/* Workspace Navigation */}
        <div
          className="inline-flex max-w-full overflow-x-auto"
          style={{ border: '1px solid var(--line)', borderRadius: 'var(--radius)', background: '#ffffff' }}
          role="tablist"
          aria-label="Super Admin sections"
        >
          {tabs.map((t, idx) => {
            const active = tab === t.id;
            return (
              <button
                key={t.id}
                type="button"
                role="tab"
                aria-selected={active}
                onClick={() => { setTab(t.id); setErr(''); }}
                className="min-h-[36px] px-4 inline-flex items-center gap-2 text-[14px] cursor-pointer whitespace-nowrap"
                style={{
                  borderLeft: idx > 0 ? '1px solid var(--line)' : undefined,
                  background: active ? 'var(--green-700)' : 'var(--mint-50)',
                  color: active ? '#fff' : 'var(--ink)',
                  fontWeight: active ? 600 : 500,
                }}
              >
                {t.icon}
                {t.label}
              </button>
            );
          })}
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

        {/* Onboard New Hospital Form */}
        {showCreate && tab === 'tenants' && (
          <form className="card space-y-4" onSubmit={createTenantMut.mutate}>
            <div className="flex items-center justify-between gap-2 pb-3" style={{ borderBottom: '1px solid var(--line)' }}>
              <h2 className="text-[17px] font-medium m-0 flex items-center gap-2">
                <Crown size={16} strokeWidth={1.75} style={{ color: 'var(--green-700)' }} />
                Onboard new hospital tenant
              </h2>
              <button type="button" className="icon-btn" onClick={() => setShowCreate(false)} aria-label="Close">
                <X size={16} strokeWidth={1.75} />
              </button>
            </div>

            <div className="grid grid-cols-1 md:grid-cols-3 gap-3">
              <div className="field">
                <label htmlFor="sa-new-name">Hospital Name *</label>
                <input
                  id="sa-new-name"
                  placeholder="City Care Multispecialty Hospital"
                  value={createForm.name}
                  onChange={(e) => setCreateForm({ ...createForm, name: e.target.value })}
                  required
                />
              </div>
              <div className="field">
                <label htmlFor="sa-new-email">Contact Email *</label>
                <input
                  id="sa-new-email"
                  type="email"
                  placeholder="admin@citycare.in"
                  value={createForm.contactEmail}
                  onChange={(e) => setCreateForm({ ...createForm, contactEmail: e.target.value })}
                  required
                />
              </div>
              <div className="field">
                <label htmlFor="sa-new-plan">Subscription Plan</label>
                <select
                  id="sa-new-plan"
                  value={createForm.planCode}
                  onChange={(e) => setCreateForm({ ...createForm, planCode: e.target.value })}
                >
                  <option value="STARTER">Starter (Core OPD, EMR, Billing, Pharmacy)</option>
                  <option value="PROFESSIONAL">Professional (+ IPD, Lab, Radiology, HR)</option>
                  <option value="ENTERPRISE">Enterprise (Full OS + OT, ICU, Inventory, AI)</option>
                </select>
              </div>
              <div className="field">
                <label htmlFor="sa-new-phone">Contact Phone</label>
                <input
                  id="sa-new-phone"
                  placeholder="+919820012345"
                  value={createForm.contactPhone}
                  onChange={(e) => setCreateForm({ ...createForm, contactPhone: e.target.value })}
                />
              </div>
              <div className="field">
                <label htmlFor="sa-new-bcity">Primary City</label>
                <input
                  id="sa-new-bcity"
                  placeholder="Mumbai / Bengaluru"
                  value={createForm.branchCity}
                  onChange={(e) => setCreateForm({ ...createForm, branchCity: e.target.value })}
                />
              </div>
              <div className="field">
                <label htmlFor="sa-new-bcode">Branch Code</label>
                <input
                  id="sa-new-bcode"
                  placeholder="MAIN"
                  value={createForm.branchCode}
                  onChange={(e) => setCreateForm({ ...createForm, branchCode: e.target.value.toUpperCase() })}
                />
              </div>
              <div className="field">
                <label htmlFor="sa-new-afull">Starter Admin Name</label>
                <input
                  id="sa-new-afull"
                  placeholder="Hospital Administrator"
                  value={createForm.adminFullName}
                  onChange={(e) => setCreateForm({ ...createForm, adminFullName: e.target.value })}
                />
              </div>
              <div className="field">
                <label htmlFor="sa-new-auser">Starter Admin Username</label>
                <input
                  id="sa-new-auser"
                  placeholder="city_admin"
                  value={createForm.adminUsername}
                  onChange={(e) => setCreateForm({ ...createForm, adminUsername: e.target.value })}
                />
              </div>
              <div className="field">
                <label htmlFor="sa-new-apass">Starter Admin Password</label>
                <input
                  id="sa-new-apass"
                  type="password"
                  value={createForm.adminPassword}
                  onChange={(e) => setCreateForm({ ...createForm, adminPassword: e.target.value })}
                />
              </div>
            </div>

            <div className="flex justify-end gap-2">
              <button type="button" className="btn ghost" onClick={() => setShowCreate(false)}>Cancel</button>
              <button type="submit" className="btn" disabled={createTenantMut.isPending}>
                {createTenantMut.isPending ? 'Provisioning hospital…' : 'Create hospital tenant'}
              </button>
            </div>
          </form>
        )}

        {/* TAB 1: Hospitals, Subscriptions & Feature Controls */}
        {tab === 'tenants' && (
          <div className="space-y-6">
            <section className="card space-y-4">
              <div className="flex flex-wrap items-center justify-between gap-2 pb-3" style={{ borderBottom: '1px solid var(--line)' }}>
                <h2 className="text-[17px] font-medium m-0">All hospital tenants ({tenants.length})</h2>
                <span className="tag">Click a Hospital to Control Features</span>
              </div>

              {loadingTenants ? (
                <div className="space-y-2">
                  {[0, 1].map((i) => <div key={i} className="skeleton-mint h-[48px]" />)}
                </div>
              ) : (
                <div className="t-wrap">
                  <table className="t">
                    <thead>
                      <tr>
                        <th>ID</th>
                        <th>Hospital &amp; Contact</th>
                        <th>Plan &amp; Price</th>
                        <th>Scale</th>
                        <th>Enabled Modules</th>
                        <th>Status</th>
                        <th className="text-right">Control</th>
                      </tr>
                    </thead>
                    <tbody>
                      {tenants.map((t) => {
                        const isSel = selectedTenant?.id === t.id;
                        return (
                          <tr
                            key={t.id}
                            onClick={() => setSelectedTenantId(t.id)}
                            className="cursor-pointer"
                            style={{ background: isSel ? 'var(--mint-100)' : undefined }}
                          >
                            <td className="font-mono text-xs">#{t.id}</td>
                            <td>
                              <div className="font-medium">{t.name}</div>
                              <div className="text-xs font-normal" style={{ color: 'var(--muted)' }}>
                                {t.slug} · {t.contactEmail}
                              </div>
                            </td>
                            <td>
                              <span className="tag">{t.subscription?.planCode ?? t.plan}</span>
                              <div className="text-xs mt-0.5 font-normal" style={{ color: 'var(--muted)' }}>
                                ₹{t.subscription?.monthlyPriceInr ?? 0}/mo ({t.subscription?.billingCycle ?? 'ANNUAL'})
                              </div>
                            </td>
                            <td className="text-xs" style={{ color: 'var(--muted)' }}>
                              {t.branchCount} branch(es) · {t.userCount} staff
                            </td>
                            <td className="tabular-nums text-xs">
                              <strong>{t.enabledFeatures.length}</strong> / {t.features.length} active
                            </td>
                            <td>
                              <span className={t.status === 'ACTIVE' ? 'chip ok' : 'chip bad'}>
                                {t.status}
                              </span>
                            </td>
                            <td className="text-right whitespace-nowrap">
                              <button
                                type="button"
                                className="btn ghost"
                                onClick={(e) => {
                                  e.stopPropagation();
                                  setSelectedTenantId(t.id);
                                }}
                              >
                                <Sliders size={14} strokeWidth={1.75} />
                                Configure
                              </button>
                            </td>
                          </tr>
                        );
                      })}
                    </tbody>
                  </table>
                </div>
              )}
            </section>

            {selectedTenant && (
              <div className="harbor-split items-start">
                {/* Left 2 cols: Feature Entitlements Matrix */}
                <section className="card space-y-4 min-w-0">
                  <div className="flex flex-wrap items-center justify-between gap-2 pb-3" style={{ borderBottom: '1px solid var(--line)' }}>
                    <div>
                      <span className="tag">Hospital #{selectedTenant.id}</span>
                      <h3 className="text-[17px] font-medium mt-1.5 mb-0">
                        Feature entitlements — {selectedTenant.name}
                      </h3>
                    </div>
                    <div className="flex flex-wrap items-center gap-2">
                      <button
                        type="button"
                        className="btn ghost"
                        onClick={() => {
                          const allOn: Record<string, boolean> = {};
                          for (const f of selectedTenant.features) allOn[f.key] = true;
                          setFeatureMap(allOn);
                        }}
                      >
                        Enable all
                      </button>
                      <button
                        type="button"
                        className="btn"
                        disabled={saveFeaturesMut.isPending}
                        onClick={() => saveFeaturesMut.mutate(featureMap)}
                      >
                        <Check size={15} strokeWidth={1.75} />
                        {saveFeaturesMut.isPending ? 'Saving…' : 'Save feature toggles'}
                      </button>
                    </div>
                  </div>

                  <div className="space-y-4">
                    {Object.entries(groupedFeatures).map(([category, list]) => (
                      <div key={category} className="space-y-2">
                        <div className="text-xs font-semibold uppercase tracking-wider" style={{ color: 'var(--green-700)' }}>
                          {category}
                        </div>
                        <div className="grid grid-cols-1 md:grid-cols-2 gap-2.5">
                          {list.map((f) => {
                            const checked = Boolean(featureMap[f.key]);
                            return (
                              <label
                                key={f.key}
                                className="flex items-start justify-between gap-3 p-3 cursor-pointer transition-colors"
                                style={{
                                  borderRadius: 'var(--radius)',
                                  border: `1px solid ${checked ? 'var(--green-700)' : 'var(--line)'}`,
                                  background: checked ? 'var(--mint-50)' : '#ffffff',
                                }}
                              >
                                <div className="min-w-0">
                                  <div className="text-sm font-medium" style={{ color: 'var(--ink)' }}>
                                    {f.name}
                                  </div>
                                  <div className="text-xs mt-0.5" style={{ color: 'var(--muted)' }}>
                                    {f.description}
                                  </div>
                                  <div className="text-[11px] font-mono mt-1" style={{ color: 'var(--muted)' }}>
                                    {f.key} · Plans: {f.includedInPlans.join(', ')}
                                  </div>
                                </div>
                                <input
                                  type="checkbox"
                                  className="mt-1 shrink-0"
                                  aria-label={`Toggle ${f.name}`}
                                  checked={checked}
                                  onChange={(e) => setFeatureMap({ ...featureMap, [f.key]: e.target.checked })}
                                />
                              </label>
                            );
                          })}
                        </div>
                      </div>
                    ))}
                  </div>
                </section>

                {/* Right col: Subscription Plan & Status Control */}
                <form className="card space-y-4" onSubmit={saveSubMut.mutate}>
                  <div className="flex items-center justify-between gap-2 pb-3" style={{ borderBottom: '1px solid var(--line)' }}>
                    <h3 className="text-[17px] font-medium m-0">Subscription &amp; limits</h3>
                    <span className={selectedTenant.status === 'ACTIVE' ? 'chip ok' : 'chip bad'}>
                      {selectedTenant.status}
                    </span>
                  </div>

                  <div className="field">
                    <label htmlFor="sub-plan">Subscription Plan</label>
                    <select
                      id="sub-plan"
                      value={subForm.planCode}
                      onChange={(e) => setSubForm({ ...subForm, planCode: e.target.value })}
                    >
                      {PLAN_OPTIONS.map((p) => (
                        <option key={p} value={p}>{p}</option>
                      ))}
                    </select>
                  </div>

                  <div className="grid grid-cols-2 gap-3">
                    <div className="field">
                      <label htmlFor="sub-status">Billing Status</label>
                      <select
                        id="sub-status"
                        value={subForm.subscriptionStatus}
                        onChange={(e) => setSubForm({ ...subForm, subscriptionStatus: e.target.value })}
                      >
                        {SUB_STATUS_OPTIONS.map((s) => (
                          <option key={s} value={s}>{s}</option>
                        ))}
                      </select>
                    </div>
                    <div className="field">
                      <label htmlFor="sub-cycle">Billing Cycle</label>
                      <select
                        id="sub-cycle"
                        value={subForm.billingCycle}
                        onChange={(e) => setSubForm({ ...subForm, billingCycle: e.target.value })}
                      >
                        <option value="MONTHLY">MONTHLY</option>
                        <option value="ANNUAL">ANNUAL</option>
                      </select>
                    </div>
                  </div>

                  <div className="grid grid-cols-3 gap-2">
                    <div className="field">
                      <label htmlFor="sub-price">INR / mo</label>
                      <input
                        id="sub-price"
                        type="number"
                        value={subForm.monthlyPriceInr}
                        onChange={(e) => setSubForm({ ...subForm, monthlyPriceInr: e.target.value })}
                      />
                    </div>
                    <div className="field">
                      <label htmlFor="sub-branches">Max Branches</label>
                      <input
                        id="sub-branches"
                        type="number"
                        min={1}
                        value={subForm.maxBranches}
                        onChange={(e) => setSubForm({ ...subForm, maxBranches: e.target.value })}
                      />
                    </div>
                    <div className="field">
                      <label htmlFor="sub-users">Max Staff</label>
                      <input
                        id="sub-users"
                        type="number"
                        min={1}
                        value={subForm.maxUsers}
                        onChange={(e) => setSubForm({ ...subForm, maxUsers: e.target.value })}
                      />
                    </div>
                  </div>

                  <label className="flex items-center gap-2 text-xs font-medium cursor-pointer">
                    <input
                      type="checkbox"
                      checked={subForm.applyPlanDefaults}
                      onChange={(e) => setSubForm({ ...subForm, applyPlanDefaults: e.target.checked })}
                    />
                    Reset feature toggles to selected plan preset defaults
                  </label>

                  <div className="field">
                    <label htmlFor="sub-notes">Account Notes</label>
                    <input
                      id="sub-notes"
                      placeholder="Contract / SLA notes"
                      value={subForm.notes}
                      onChange={(e) => setSubForm({ ...subForm, notes: e.target.value })}
                    />
                  </div>

                  <button type="submit" className="btn w-full" disabled={saveSubMut.isPending}>
                    {saveSubMut.isPending ? 'Saving…' : 'Update subscription'}
                  </button>

                  {selectedTenant.id !== 1 && (
                    <button
                      type="button"
                      className="btn ghost w-full"
                      onClick={() =>
                        toggleStatusMut.mutate({
                          id: selectedTenant.id,
                          status: selectedTenant.status === 'ACTIVE' ? 'SUSPENDED' : 'ACTIVE',
                        })
                      }
                    >
                      {selectedTenant.status === 'ACTIVE' ? 'Suspend hospital access' : 'Reactivate hospital access'}
                    </button>
                  )}
                </form>
              </div>
            )}
          </div>
        )}

        {/* TAB 2: Canonical 13-Role Hierarchy */}
        {tab === 'roles' && (
          <section className="card space-y-4">
            <div className="flex flex-wrap items-center justify-between gap-2 pb-3" style={{ borderBottom: '1px solid var(--line)' }}>
              <div>
                <h2 className="text-[17px] font-medium m-0">ZAQSA Hospital OS — 13-Role Governance Structure</h2>
                <p className="text-xs m-0 mt-1" style={{ color: 'var(--muted)' }}>
                  Provisioned across hospital tenants; ZAQSA Super Admin spans all hospitals while operational roles are tenant-scoped.
                </p>
              </div>
              <span className="tag">{canonicalRoles.length} Roles</span>
            </div>

            <div className="t-wrap">
              <table className="t">
                <thead>
                  <tr>
                    <th>Role</th>
                    <th>Who</th>
                    <th>Scope &amp; Responsibilities</th>
                    <th>Role Slug</th>
                    <th className="text-right">Scope Level</th>
                  </tr>
                </thead>
                <tbody>
                  {canonicalRoles.map((r) => (
                    <tr key={r.slug}>
                      <td className="font-medium whitespace-nowrap">{r.displayName}</td>
                      <td style={{ color: 'var(--muted)' }} className="whitespace-nowrap">{r.who}</td>
                      <td>{r.responsibilities}</td>
                      <td className="font-mono text-xs">{r.slug}</td>
                      <td className="text-right whitespace-nowrap">
                        <span className={r.platformOnly ? 'chip warn' : 'chip ok'}>
                          {r.platformOnly ? 'Platform Global' : 'Per Hospital'}
                        </span>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </section>
        )}

        {/* TAB 3: Cross-Hospital Directory (Branches & Users across ANY hospital) */}
        {tab === 'directory' && (
          <div className="space-y-6">
            <div className="flex flex-wrap items-end justify-between gap-4">
              <div className="field w-full sm:w-80">
                <label htmlFor="dir-tenant-select">Inspect Hospital Tenant</label>
                <select
                  id="dir-tenant-select"
                  value={dirTenantId}
                  onChange={(e) => setDirTenantId(Number(e.target.value))}
                >
                  {tenants.map((t) => (
                    <option key={t.id} value={t.id}>
                      #{t.id} — {t.name} ({t.plan})
                    </option>
                  ))}
                </select>
              </div>
              <div className="flex items-center gap-2 text-xs" style={{ color: 'var(--muted)' }}>
                <Layers size={15} />
                <span>{dirBranches.length} branch(es) · {dirUsersPage?.totalElements ?? 0} user(s)</span>
              </div>
            </div>

            <div className="harbor-split items-start">
              <section className="card space-y-4 min-w-0">
                <div className="flex items-center justify-between pb-2" style={{ borderBottom: '1px solid var(--line)' }}>
                  <h3 className="text-[17px] font-medium m-0">Staff accounts on Hospital #{dirTenantId}</h3>
                  <span className="tag">Users</span>
                </div>
                <div className="t-wrap">
                  <table className="t">
                    <thead>
                      <tr>
                        <th>Name</th>
                        <th>Username</th>
                        <th>Role</th>
                        <th className="text-right">Status</th>
                      </tr>
                    </thead>
                    <tbody>
                      {(dirUsersPage?.content ?? []).map((u) => (
                        <tr key={u.id}>
                          <td className="font-medium">{u.fullName}</td>
                          <td className="font-mono text-xs">{u.username}</td>
                          <td>
                            <div className="flex flex-wrap gap-1">
                              {u.roles.map((r) => (
                                <span key={r} className="chip duty">{r}</span>
                              ))}
                            </div>
                          </td>
                          <td className="text-right">
                            <span className={u.status === 'ACTIVE' ? 'chip ok' : 'chip bad'}>{u.status}</span>
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              </section>

              <form className="card space-y-3" onSubmit={createHospitalUserMut.mutate}>
                <div className="flex items-center justify-between pb-2" style={{ borderBottom: '1px solid var(--line)' }}>
                  <h3 className="text-[17px] font-medium m-0">Add user to Hospital #{dirTenantId}</h3>
                  <span className="tag">Provision</span>
                </div>
                <div className="field">
                  <label htmlFor="dir-ufull">Full Name *</label>
                  <input
                    id="dir-ufull"
                    placeholder="Dr. Rajesh Mehta"
                    value={userForm.fullName}
                    onChange={(e) => setUserForm({ ...userForm, fullName: e.target.value })}
                    required
                  />
                </div>
                <div className="grid grid-cols-2 gap-2">
                  <div className="field">
                    <label htmlFor="dir-uuser">Username *</label>
                    <input
                      id="dir-uuser"
                      placeholder="owner_rajesh"
                      value={userForm.username}
                      onChange={(e) => setUserForm({ ...userForm, username: e.target.value })}
                      required
                    />
                  </div>
                  <div className="field">
                    <label htmlFor="dir-urole">Role</label>
                    <select
                      id="dir-urole"
                      value={userForm.roleSlug}
                      onChange={(e) => setUserForm({ ...userForm, roleSlug: e.target.value })}
                    >
                      {canonicalRoles
                        .filter((r) => !r.platformOnly || dirTenantId === 1)
                        .map((r) => (
                          <option key={r.slug} value={r.slug}>
                            {r.displayName} ({r.slug})
                          </option>
                        ))}
                    </select>
                  </div>
                </div>
                <div className="field">
                  <label htmlFor="dir-uemail">Email</label>
                  <input
                    id="dir-uemail"
                    type="email"
                    placeholder="user@hospital.in"
                    value={userForm.email}
                    onChange={(e) => setUserForm({ ...userForm, email: e.target.value })}
                  />
                </div>
                <div className="field">
                  <label htmlFor="dir-upass">Initial Password *</label>
                  <input
                    id="dir-upass"
                    type="password"
                    value={userForm.password}
                    onChange={(e) => setUserForm({ ...userForm, password: e.target.value })}
                    required
                  />
                </div>
                <button type="submit" className="btn w-full" disabled={createHospitalUserMut.isPending}>
                  {createHospitalUserMut.isPending ? 'Creating user…' : 'Create hospital user'}
                </button>
              </form>
            </div>
          </div>
        )}
      </div>
    </>
  );
}
