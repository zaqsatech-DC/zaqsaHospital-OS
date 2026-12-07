import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { orgApi } from '../lib/api';
import { useAuth } from '../contexts/AuthContext';
import { Building2, Layers, Shield, Users, Plus, Trash2 } from 'lucide-react';
import type { LucideIcon } from 'lucide-react';

type Tab = 'branches' | 'departments' | 'roles' | 'users';

interface Branch {
  id: number;
  name: string;
  code: string;
  city?: string;
  state?: string;
  bedCapacity: number;
  isActive: boolean;
}

interface Department {
  id: number;
  branchId: number;
  name: string;
  code: string;
  type: string;
  isActive: boolean;
}

interface RoleItem {
  id: number;
  name: string;
  slug: string;
  description?: string;
  isSystem: boolean;
}

interface UserItem {
  id: number;
  username: string;
  fullName: string;
  email?: string;
  phone?: string;
  branchId?: number;
  status: string;
  roles: string[];
}

export default function OrgManagementPage() {
  const { user } = useAuth();
  const tenantId = user?.tenantId ?? 1;
  const qc = useQueryClient();
  const [tab, setTab] = useState<Tab>('branches');
  const [selectedBranchId, setSelectedBranchId] = useState<number>(user?.branchId ?? 1);
  const [errorMsg, setErrorMsg] = useState('');

  // Form states
  const [branchForm, setBranchForm] = useState({ name: '', code: '', city: '', state: '', bedCapacity: '50' });
  const [deptForm, setDeptForm] = useState({ name: '', code: '', type: 'OPD' });
  const [roleForm, setRoleForm] = useState({ name: '', slug: '', description: '' });
  const [userForm, setUserForm] = useState({
    fullName: '', username: '', email: '', phone: '', password: '', roleSlug: 'RECEPTIONIST',
  });

  const { data: branches = [], isLoading: loadingBranches, refetch: refetchBranches } = useQuery<Branch[]>({
    queryKey: ['org-branches', tenantId],
    queryFn: () => orgApi.listBranches(tenantId),
  });

  const { data: departments = [], isLoading: loadingDepts, refetch: refetchDepts } = useQuery<Department[]>({
    queryKey: ['org-departments', selectedBranchId],
    queryFn: () => orgApi.listDepartments(selectedBranchId),
    enabled: tab === 'departments' && selectedBranchId > 0,
  });

  const { data: roles = [], isLoading: loadingRoles, refetch: refetchRoles } = useQuery<RoleItem[]>({
    queryKey: ['org-roles', tenantId],
    queryFn: () => orgApi.listRoles(tenantId),
  });

  const { data: usersPage, isLoading: loadingUsers, refetch: refetchUsers } = useQuery<{ content: UserItem[]; totalElements: number }>({
    queryKey: ['org-users', tenantId],
    queryFn: () => orgApi.listUsers(tenantId, 0, 50),
    enabled: tab === 'users',
  });

  const onErr = (err: unknown) => {
    const e = err as { response?: { data?: { message?: string; error?: string; detail?: string } } };
    setErrorMsg(e?.response?.data?.message ?? e?.response?.data?.detail ?? e?.response?.data?.error ?? 'Action failed');
  };

  const createBranchMut = useMutation({
    mutationFn: (body: Record<string, unknown>) => orgApi.createBranch(body),
    onSuccess: () => {
      setErrorMsg('');
      setBranchForm({ name: '', code: '', city: '', state: '', bedCapacity: '50' });
      qc.invalidateQueries({ queryKey: ['org-branches', tenantId] });
    },
    onError: onErr,
  });

  const createDeptMut = useMutation({
    mutationFn: (body: Record<string, unknown>) => orgApi.createDepartment(body),
    onSuccess: () => {
      setErrorMsg('');
      setDeptForm({ name: '', code: '', type: 'OPD' });
      qc.invalidateQueries({ queryKey: ['org-departments', selectedBranchId] });
      qc.invalidateQueries({ queryKey: ['appt-departments'] });
      qc.invalidateQueries({ queryKey: ['appt-catalog'] });
      qc.invalidateQueries({ queryKey: ['public-catalog'] });
    },
    onError: onErr,
  });

  const createRoleMut = useMutation({
    mutationFn: (body: Record<string, unknown>) => orgApi.createRole(body),
    onSuccess: () => {
      setErrorMsg('');
      setRoleForm({ name: '', slug: '', description: '' });
      qc.invalidateQueries({ queryKey: ['org-roles', tenantId] });
    },
    onError: onErr,
  });

  const createUserMut = useMutation({
    mutationFn: (body: Record<string, unknown>) => orgApi.createUser(body),
    onSuccess: () => {
      setErrorMsg('');
      setUserForm({ fullName: '', username: '', email: '', phone: '', password: '', roleSlug: 'RECEPTIONIST' });
      qc.invalidateQueries({ queryKey: ['org-users', tenantId] });
      qc.invalidateQueries({ queryKey: ['appt-catalog'] });
      qc.invalidateQueries({ queryKey: ['public-catalog'] });
    },
    onError: onErr,
  });

  const deactivateUserMut = useMutation({
    mutationFn: (id: number) => orgApi.deleteUser(id, tenantId),
    onSuccess: () => {
      setErrorMsg('');
      qc.invalidateQueries({ queryKey: ['org-users', tenantId] });
      qc.invalidateQueries({ queryKey: ['appt-catalog'] });
      qc.invalidateQueries({ queryKey: ['public-catalog'] });
    },
    onError: onErr,
  });

  const assignRoleMut = useMutation({
    mutationFn: ({ id, roleSlug }: { id: number; roleSlug: string }) =>
      orgApi.assignRoles(id, tenantId, [roleSlug]),
    onSuccess: () => {
      setErrorMsg('');
      qc.invalidateQueries({ queryKey: ['org-users', tenantId] });
      qc.invalidateQueries({ queryKey: ['appt-catalog'] });
      qc.invalidateQueries({ queryKey: ['public-catalog'] });
    },
    onError: onErr,
  });

  const tabs: { id: Tab; label: string; icon: LucideIcon }[] = [
    { id: 'branches',    label: 'Branches',    icon: Building2 },
    { id: 'departments', label: 'Departments', icon: Layers },
    { id: 'roles',       label: 'Roles',       icon: Shield },
    { id: 'users',       label: 'Users',       icon: Users },
  ];

  const userRows = usersPage?.content ?? [];

  return (
    <div className="page">
      <header className="page-head">
        <div>
          <h1>Organisation Management</h1>
          <p>Manage hospital branches, departments, roles and staff accounts.</p>
        </div>
      </header>

      {/* Segmented Tabs */}
      <div className="mb-5">
        <div
          className="inline-flex max-w-full overflow-x-auto"
          style={{ border: '1px solid var(--line)' }}
          role="tablist"
          aria-label="Organisation management sections"
        >
          {tabs.map((t, idx) => (
            <button
              key={t.id}
              type="button"
              role="tab"
              aria-selected={tab === t.id}
              onClick={() => {
                setTab(t.id);
                setErrorMsg('');
              }}
              className="min-h-[44px] px-4 inline-flex items-center gap-2 text-[14px] cursor-pointer whitespace-nowrap"
              style={{
                borderLeft: idx > 0 ? '1px solid var(--line)' : undefined,
                background: tab === t.id ? 'var(--green-700)' : 'var(--surface)',
                color: tab === t.id ? '#ffffff' : 'var(--ink)',
                fontWeight: tab === t.id ? 600 : 500,
              }}
            >
              <t.icon size={18} strokeWidth={1.5} />
              {t.label}
            </button>
          ))}
        </div>
      </div>

      {errorMsg && (
        <div
          role="alert"
          className="mb-4 px-4 py-3 text-sm"
          style={{ border: '1px solid var(--alert)', background: 'var(--alert-bg)', color: 'var(--alert)' }}
        >
          {errorMsg}
        </div>
      )}

      {/* Branches */}
      {tab === 'branches' && (
        <div className="dash-grid">
          <section className="panel span-8">
            <div className="panel-head">
              <h2>Branches ({branches.length})</h2>
            </div>

            {loadingBranches ? (
              <div className="space-y-2" aria-label="Loading branches">
                {[0, 1, 2].map((i) => (
                  <div key={i} className="skeleton-box h-[56px] w-full" />
                ))}
              </div>
            ) : branches.length === 0 ? (
              <div
                className="p-8 text-center space-y-3"
                style={{ border: '1px solid var(--line)', background: 'var(--bg)' }}
              >
                <p className="text-sm" style={{ color: 'var(--muted)' }}>
                  No hospital branches configured yet.
                </p>
                <button type="button" className="btn ghost" onClick={() => refetchBranches()}>
                  Refresh branches
                </button>
              </div>
            ) : (
              <div className="overflow-x-auto">
                <table className="w-full text-[14px] border-collapse">
                  <thead>
                    <tr className="text-left text-[12px] uppercase tracking-wider" style={{ color: 'var(--muted)' }}>
                      <th className="py-3 pr-4 font-medium">Code</th>
                      <th className="py-3 pr-4 font-medium">Name</th>
                      <th className="py-3 pr-4 font-medium">Location</th>
                      <th className="py-3 pr-4 text-right font-medium">Beds</th>
                      <th className="py-3 text-right font-medium">Status</th>
                    </tr>
                  </thead>
                  <tbody>
                    {branches.map((b) => (
                      <tr
                        key={b.id}
                        className="transition-colors hover:bg-[var(--bg)]"
                        style={{ height: '56px', borderTop: '1px solid var(--line)' }}
                      >
                        <td className="py-2 pr-4 font-mono text-[13px] font-medium whitespace-nowrap" style={{ color: 'var(--green-deep)' }}>
                          {b.code}
                        </td>
                        <td className="py-2 pr-4 font-medium whitespace-nowrap" style={{ color: 'var(--ink)' }}>
                          {b.name}
                        </td>
                        <td className="py-2 pr-4 whitespace-nowrap" style={{ color: 'var(--muted)' }}>
                          {[b.city, b.state].filter(Boolean).join(', ') || '—'}
                        </td>
                        <td className="py-2 pr-4 text-right tabular-nums whitespace-nowrap">{b.bedCapacity}</td>
                        <td className="py-2 text-right whitespace-nowrap">
                          <span className={b.isActive ? 'chip ok' : 'chip off'}>
                            {b.isActive ? 'Active' : 'Inactive'}
                          </span>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </section>

          <form
            className="panel span-4 h-fit flex flex-col gap-3"
            onSubmit={(e) => {
              e.preventDefault();
              createBranchMut.mutate({
                tenantId,
                name: branchForm.name,
                code: branchForm.code,
                city: branchForm.city || undefined,
                state: branchForm.state || undefined,
                bedCapacity: Number(branchForm.bedCapacity) || 0,
              });
            }}
          >
            <div className="panel-head mb-2">
              <h2 className="flex items-center gap-2">
                <Plus size={18} strokeWidth={1.5} style={{ color: 'var(--green-deep)' }} />
                Add branch
              </h2>
            </div>

            <div>
              <label htmlFor="br-name" className="text-xs block mb-1" style={{ color: 'var(--muted)' }}>
                Branch name *
              </label>
              <input
                id="br-name"
                className="input"
                placeholder="Branch Name"
                value={branchForm.name}
                onChange={(e) => setBranchForm({ ...branchForm, name: e.target.value })}
                required
              />
            </div>

            <div>
              <label htmlFor="br-code" className="text-xs block mb-1" style={{ color: 'var(--muted)' }}>
                Code *
              </label>
              <input
                id="br-code"
                className="input"
                placeholder="Code (e.g. PUN)"
                value={branchForm.code}
                onChange={(e) => setBranchForm({ ...branchForm, code: e.target.value.toUpperCase() })}
                required
              />
            </div>

            <div className="grid grid-cols-2 gap-2">
              <div>
                <label htmlFor="br-city" className="text-xs block mb-1" style={{ color: 'var(--muted)' }}>
                  City
                </label>
                <input
                  id="br-city"
                  className="input"
                  placeholder="City"
                  value={branchForm.city}
                  onChange={(e) => setBranchForm({ ...branchForm, city: e.target.value })}
                />
              </div>
              <div>
                <label htmlFor="br-state" className="text-xs block mb-1" style={{ color: 'var(--muted)' }}>
                  State
                </label>
                <input
                  id="br-state"
                  className="input"
                  placeholder="State"
                  value={branchForm.state}
                  onChange={(e) => setBranchForm({ ...branchForm, state: e.target.value })}
                />
              </div>
            </div>

            <div>
              <label htmlFor="br-beds" className="text-xs block mb-1" style={{ color: 'var(--muted)' }}>
                Bed capacity
              </label>
              <input
                id="br-beds"
                className="input"
                type="number"
                min={0}
                placeholder="Bed Capacity"
                value={branchForm.bedCapacity}
                onChange={(e) => setBranchForm({ ...branchForm, bedCapacity: e.target.value })}
              />
            </div>

            <button type="submit" className="btn w-full mt-1" disabled={createBranchMut.isPending}>
              {createBranchMut.isPending ? 'Creating…' : 'Create branch'}
            </button>
          </form>
        </div>
      )}

      {/* Departments */}
      {tab === 'departments' && (
        <div className="dash-grid">
          <section className="panel span-8 space-y-4">
            <div className="panel-head flex-wrap mb-0">
              <h2>Departments ({departments.length})</h2>
              <select
                aria-label="Filter by branch"
                className="input w-full sm:w-auto min-w-[180px]"
                value={selectedBranchId}
                onChange={(e) => setSelectedBranchId(Number(e.target.value))}
              >
                {branches.map((b) => (
                  <option key={b.id} value={b.id}>
                    {b.name} ({b.code})
                  </option>
                ))}
              </select>
            </div>

            {loadingDepts ? (
              <div className="space-y-2" aria-label="Loading departments">
                {[0, 1, 2, 3].map((i) => (
                  <div key={i} className="skeleton-box h-[56px] w-full" />
                ))}
              </div>
            ) : departments.length === 0 ? (
              <div
                className="p-8 text-center space-y-3"
                style={{ border: '1px solid var(--line)', background: 'var(--bg)' }}
              >
                <p className="text-sm" style={{ color: 'var(--muted)' }}>
                  No departments found for this branch.
                </p>
                <button type="button" className="btn ghost" onClick={() => refetchDepts()}>
                  Refresh departments
                </button>
              </div>
            ) : (
              <div className="overflow-x-auto">
                <table className="w-full text-[14px] border-collapse">
                  <thead>
                    <tr className="text-left text-[12px] uppercase tracking-wider" style={{ color: 'var(--muted)' }}>
                      <th className="py-3 pr-4 font-medium">Code</th>
                      <th className="py-3 pr-4 font-medium">Name</th>
                      <th className="py-3 pr-4 font-medium">Type</th>
                      <th className="py-3 text-right font-medium">Status</th>
                    </tr>
                  </thead>
                  <tbody>
                    {departments.map((d) => (
                      <tr
                        key={d.id}
                        className="transition-colors hover:bg-[var(--bg)]"
                        style={{ height: '56px', borderTop: '1px solid var(--line)' }}
                      >
                        <td className="py-2 pr-4 font-mono text-[13px] font-medium whitespace-nowrap" style={{ color: 'var(--green-deep)' }}>
                          {d.code}
                        </td>
                        <td className="py-2 pr-4 font-medium whitespace-nowrap" style={{ color: 'var(--ink)' }}>
                          {d.name}
                        </td>
                        <td className="py-2 pr-4 whitespace-nowrap">
                          <span className="chip duty">{d.type}</span>
                        </td>
                        <td className="py-2 text-right whitespace-nowrap">
                          <span className={d.isActive ? 'chip ok' : 'chip off'}>
                            {d.isActive ? 'Active' : 'Inactive'}
                          </span>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </section>

          <form
            className="panel span-4 h-fit flex flex-col gap-3"
            onSubmit={(e) => {
              e.preventDefault();
              createDeptMut.mutate({ branchId: selectedBranchId, ...deptForm });
            }}
          >
            <div className="panel-head mb-2">
              <h2 className="flex items-center gap-2">
                <Plus size={18} strokeWidth={1.5} style={{ color: 'var(--green-deep)' }} />
                Add department
              </h2>
            </div>

            <div>
              <label htmlFor="dept-name" className="text-xs block mb-1" style={{ color: 'var(--muted)' }}>
                Department name *
              </label>
              <input
                id="dept-name"
                className="input"
                placeholder="Department Name"
                value={deptForm.name}
                onChange={(e) => setDeptForm({ ...deptForm, name: e.target.value })}
                required
              />
            </div>

            <div>
              <label htmlFor="dept-code" className="text-xs block mb-1" style={{ color: 'var(--muted)' }}>
                Code *
              </label>
              <input
                id="dept-code"
                className="input"
                placeholder="Code (e.g. NEURO)"
                value={deptForm.code}
                onChange={(e) => setDeptForm({ ...deptForm, code: e.target.value.toUpperCase() })}
                required
              />
            </div>

            <div>
              <label htmlFor="dept-type" className="text-xs block mb-1" style={{ color: 'var(--muted)' }}>
                Type
              </label>
              <select
                id="dept-type"
                className="input"
                value={deptForm.type}
                onChange={(e) => setDeptForm({ ...deptForm, type: e.target.value })}
              >
                {['OPD', 'IPD', 'EMERGENCY', 'LAB', 'RADIOLOGY', 'PHARMACY', 'OT', 'ICU', 'ADMIN', 'SUPPORT'].map((t) => (
                  <option key={t} value={t}>
                    {t}
                  </option>
                ))}
              </select>
            </div>

            <button type="submit" className="btn w-full mt-1" disabled={createDeptMut.isPending}>
              {createDeptMut.isPending ? 'Creating…' : 'Create department'}
            </button>
          </form>
        </div>
      )}

      {/* Roles */}
      {tab === 'roles' && (
        <div className="dash-grid">
          <section className="panel span-8">
            <div className="panel-head">
              <h2>Roles ({roles.length})</h2>
            </div>

            {loadingRoles ? (
              <div className="space-y-2" aria-label="Loading roles">
                {[0, 1, 2, 3].map((i) => (
                  <div key={i} className="skeleton-box h-[56px] w-full" />
                ))}
              </div>
            ) : roles.length === 0 ? (
              <div
                className="p-8 text-center space-y-3"
                style={{ border: '1px solid var(--line)', background: 'var(--bg)' }}
              >
                <p className="text-sm" style={{ color: 'var(--muted)' }}>
                  No roles found.
                </p>
                <button type="button" className="btn ghost" onClick={() => refetchRoles()}>
                  Refresh roles
                </button>
              </div>
            ) : (
              <div className="overflow-x-auto">
                <table className="w-full text-[14px] border-collapse">
                  <thead>
                    <tr className="text-left text-[12px] uppercase tracking-wider" style={{ color: 'var(--muted)' }}>
                      <th className="py-3 pr-4 font-medium">Slug</th>
                      <th className="py-3 pr-4 font-medium">Name</th>
                      <th className="py-3 pr-4 font-medium">Description</th>
                      <th className="py-3 text-right font-medium">Type</th>
                    </tr>
                  </thead>
                  <tbody>
                    {roles.map((r) => (
                      <tr
                        key={r.id}
                        className="transition-colors hover:bg-[var(--bg)]"
                        style={{ height: '56px', borderTop: '1px solid var(--line)' }}
                      >
                        <td className="py-2 pr-4 font-mono text-[13px] font-medium whitespace-nowrap" style={{ color: 'var(--green-deep)' }}>
                          {r.slug}
                        </td>
                        <td className="py-2 pr-4 font-medium whitespace-nowrap" style={{ color: 'var(--ink)' }}>
                          {r.name}
                        </td>
                        <td className="py-2 pr-4" style={{ color: 'var(--muted)' }}>
                          {r.description || '—'}
                        </td>
                        <td className="py-2 text-right whitespace-nowrap">
                          <span className={r.isSystem ? 'chip duty' : 'chip ok'}>
                            {r.isSystem ? 'System' : 'Custom'}
                          </span>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </section>

          <form
            className="panel span-4 h-fit flex flex-col gap-3"
            onSubmit={(e) => {
              e.preventDefault();
              createRoleMut.mutate({ tenantId, ...roleForm });
            }}
          >
            <div className="panel-head mb-2">
              <h2 className="flex items-center gap-2">
                <Plus size={18} strokeWidth={1.5} style={{ color: 'var(--green-deep)' }} />
                Add custom role
              </h2>
            </div>

            <div>
              <label htmlFor="role-name" className="text-xs block mb-1" style={{ color: 'var(--muted)' }}>
                Role name *
              </label>
              <input
                id="role-name"
                className="input"
                placeholder="Role Name"
                value={roleForm.name}
                onChange={(e) => setRoleForm({ ...roleForm, name: e.target.value })}
                required
              />
            </div>

            <div>
              <label htmlFor="role-slug" className="text-xs block mb-1" style={{ color: 'var(--muted)' }}>
                Slug *
              </label>
              <input
                id="role-slug"
                className="input"
                placeholder="Slug (e.g. OT_NURSE)"
                value={roleForm.slug}
                onChange={(e) => setRoleForm({ ...roleForm, slug: e.target.value.toUpperCase() })}
                required
              />
            </div>

            <div>
              <label htmlFor="role-desc" className="text-xs block mb-1" style={{ color: 'var(--muted)' }}>
                Description
              </label>
              <textarea
                id="role-desc"
                className="input min-h-[76px]"
                rows={2}
                placeholder="Description"
                value={roleForm.description}
                onChange={(e) => setRoleForm({ ...roleForm, description: e.target.value })}
              />
            </div>

            <button type="submit" className="btn w-full mt-1" disabled={createRoleMut.isPending}>
              {createRoleMut.isPending ? 'Creating…' : 'Create role'}
            </button>
          </form>
        </div>
      )}

      {/* Users */}
      {tab === 'users' && (
        <div className="dash-grid">
          <section className="panel span-8">
            <div className="panel-head">
              <h2>Users ({usersPage?.totalElements ?? 0})</h2>
            </div>

            {loadingUsers ? (
              <div className="space-y-2" aria-label="Loading users">
                {[0, 1, 2, 3].map((i) => (
                  <div key={i} className="skeleton-box h-[56px] w-full" />
                ))}
              </div>
            ) : userRows.length === 0 ? (
              <div
                className="p-8 text-center space-y-3"
                style={{ border: '1px solid var(--line)', background: 'var(--bg)' }}
              >
                <p className="text-sm" style={{ color: 'var(--muted)' }}>
                  No staff user accounts found.
                </p>
                <button type="button" className="btn ghost" onClick={() => refetchUsers()}>
                  Refresh users
                </button>
              </div>
            ) : (
              <div className="overflow-x-auto">
                <table className="w-full text-[14px] border-collapse">
                  <thead>
                    <tr className="text-left text-[12px] uppercase tracking-wider" style={{ color: 'var(--muted)' }}>
                      <th className="py-3 pr-2 font-medium">User</th>
                      <th className="py-3 pr-2 font-medium">Username</th>
                      <th className="py-3 pr-2 font-medium">Roles</th>
                      <th className="py-3 pr-2 font-medium">Status</th>
                      <th className="py-3 text-right font-medium">Actions</th>
                    </tr>
                  </thead>
                  <tbody>
                    {userRows.map((u) => (
                      <tr
                        key={u.id}
                        className="transition-colors hover:bg-[var(--bg)]"
                        style={{ minHeight: '56px', borderTop: '1px solid var(--line)' }}
                      >
                        <td className="py-2 pr-2 max-w-[180px]">
                          <div className="font-medium truncate" style={{ color: 'var(--ink)' }}>
                            {u.fullName}
                          </div>
                          <div className="text-xs truncate" style={{ color: 'var(--muted)' }}>
                            {u.email || u.phone || '—'}
                          </div>
                        </td>
                        <td className="py-2 pr-2 font-mono text-[12px]" style={{ color: 'var(--ink)' }}>
                          {u.username}
                        </td>
                        <td className="py-2 pr-2">
                          <div className="inline-flex flex-wrap gap-1">
                            {u.roles.map((r) => (
                              <span key={r} className="chip duty">
                                {r}
                              </span>
                            ))}
                          </div>
                        </td>
                        <td className="py-2 pr-2 whitespace-nowrap">
                          <span className={u.status === 'ACTIVE' ? 'chip ok' : 'chip off'}>{u.status}</span>
                        </td>
                        <td className="py-2 text-right whitespace-nowrap">
                          {!u.roles.includes('SUPER_ADMIN') && (
                            <div className="inline-flex items-center justify-end gap-1.5">
                              <select
                                aria-label={`Change role for ${u.username}`}
                                className="input w-28 text-xs px-2"
                                value={u.roles[0] ?? ''}
                                onChange={(e) => assignRoleMut.mutate({ id: u.id, roleSlug: e.target.value })}
                                title="Change user role"
                              >
                                {roles.map((r) => (
                                  <option key={r.id} value={r.slug}>
                                    {r.slug}
                                  </option>
                                ))}
                              </select>
                              <button
                                type="button"
                                onClick={() => deactivateUserMut.mutate(u.id)}
                                className="min-w-[44px] min-h-[44px] inline-flex items-center justify-center cursor-pointer"
                                style={{ color: 'var(--muted)', border: '1px solid var(--line)', borderRadius: '2px' }}
                                aria-label={`Deactivate ${u.username}`}
                                title="Deactivate user"
                              >
                                <Trash2 size={18} strokeWidth={1.5} />
                              </button>
                            </div>
                          )}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </section>

          <form
            className="panel span-4 h-fit flex flex-col gap-3"
            onSubmit={(e) => {
              e.preventDefault();
              createUserMut.mutate({
                tenantId,
                branchId: selectedBranchId,
                fullName: userForm.fullName,
                username: userForm.username,
                email: userForm.email || undefined,
                phone: userForm.phone || undefined,
                password: userForm.password,
                roleSlugs: [userForm.roleSlug],
              });
            }}
          >
            <div className="panel-head mb-2">
              <h2 className="flex items-center gap-2">
                <Plus size={18} strokeWidth={1.5} style={{ color: 'var(--green-deep)' }} />
                Add staff user
              </h2>
            </div>

            <div>
              <label htmlFor="usr-fullname" className="text-xs block mb-1" style={{ color: 'var(--muted)' }}>
                Full name *
              </label>
              <input
                id="usr-fullname"
                className="input"
                placeholder="Full Name"
                value={userForm.fullName}
                onChange={(e) => setUserForm({ ...userForm, fullName: e.target.value })}
                required
              />
            </div>

            <div>
              <label htmlFor="usr-username" className="text-xs block mb-1" style={{ color: 'var(--muted)' }}>
                Username *
              </label>
              <input
                id="usr-username"
                className="input"
                placeholder="Username"
                value={userForm.username}
                onChange={(e) => setUserForm({ ...userForm, username: e.target.value })}
                required
                minLength={3}
              />
            </div>

            <div className="grid grid-cols-2 gap-2">
              <div>
                <label htmlFor="usr-email" className="text-xs block mb-1" style={{ color: 'var(--muted)' }}>
                  Email
                </label>
                <input
                  id="usr-email"
                  className="input"
                  type="email"
                  placeholder="Email"
                  value={userForm.email}
                  onChange={(e) => setUserForm({ ...userForm, email: e.target.value })}
                />
              </div>
              <div>
                <label htmlFor="usr-phone" className="text-xs block mb-1" style={{ color: 'var(--muted)' }}>
                  Phone
                </label>
                <input
                  id="usr-phone"
                  className="input"
                  placeholder="Phone (+91...)"
                  value={userForm.phone}
                  onChange={(e) => setUserForm({ ...userForm, phone: e.target.value })}
                />
              </div>
            </div>

            <div>
              <label htmlFor="usr-password" className="text-xs block mb-1" style={{ color: 'var(--muted)' }}>
                Password (min 8 chars) *
              </label>
              <input
                id="usr-password"
                className="input"
                type="password"
                placeholder="Password (min 8 chars)"
                value={userForm.password}
                onChange={(e) => setUserForm({ ...userForm, password: e.target.value })}
                required
                minLength={8}
              />
            </div>

            <div>
              <label htmlFor="usr-role" className="text-xs block mb-1" style={{ color: 'var(--muted)' }}>
                Role
              </label>
              <select
                id="usr-role"
                className="input"
                value={userForm.roleSlug}
                onChange={(e) => setUserForm({ ...userForm, roleSlug: e.target.value })}
              >
                {roles.map((r) => (
                  <option key={r.id} value={r.slug}>
                    {r.name} ({r.slug})
                  </option>
                ))}
              </select>
            </div>

            <button type="submit" className="btn w-full mt-1" disabled={createUserMut.isPending}>
              {createUserMut.isPending ? 'Creating…' : 'Create user'}
            </button>
          </form>
        </div>
      )}
    </div>
  );
}
