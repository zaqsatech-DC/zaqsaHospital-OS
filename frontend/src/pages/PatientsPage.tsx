import React, { useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { patientApi } from '../lib/api';
import { useAuth } from '../contexts/AuthContext';
import { canWritePatients } from '../lib/roles';
import { GitMerge, Search, Settings, UserPlus, Users } from 'lucide-react';
import {
  formatAllergyStatusLabel,
  formatDobOrAge,
  formatPatientName,
} from '../components/patients/types';
import type { PatientRow, RegistrationConfig } from '../components/patients/types';
import { PatientRegistrationForm } from '../components/patients/PatientRegistrationForm';
import { PatientProfilePanel } from '../components/patients/PatientProfilePanel';
import { DuplicateMergePanel } from '../components/patients/DuplicateMergePanel';
import { RegistrationConfigPanel } from '../components/patients/RegistrationConfigPanel';

type WorkspaceTab = 'list' | 'register' | 'duplicates' | 'config';

export default function PatientsPage() {
  const { user } = useAuth();
  const [searchParams] = useSearchParams();
  const canWrite = canWritePatients(user?.roles);
  const initialUhid = searchParams.get('uhid') || '';
  const initialPatientId = searchParams.get('id') || null;

  const [workspaceTab, setWorkspaceTab] = useState<WorkspaceTab>('list');
  const [query, setQuery] = useState(initialUhid);
  const [searchInput, setSearchInput] = useState(initialUhid);
  const [genderFilter, setGenderFilter] = useState('ALL');
  const [statusFilter, setStatusFilter] = useState('ALL');
  const [selectedId, setSelectedId] = useState<string | null>(initialPatientId);
  const [bannerMsg, setBannerMsg] = useState('');

  useEffect(() => {
    const pid = searchParams.get('id');
    const uhid = searchParams.get('uhid');
    if (pid) setSelectedId(pid);
    if (uhid) {
      setSearchInput(uhid);
      setQuery(uhid);
    }
  }, [searchParams]);

  const { data: config } = useQuery<RegistrationConfig>({
    queryKey: ['patient-reg-config'],
    queryFn: () => patientApi.getConfig(),
    retry: false,
  });

  const { data, isLoading } = useQuery<{ content: PatientRow[]; totalElements: number }>({
    queryKey: ['patients-search', query],
    queryFn: () => patientApi.search(query, 0, 50),
  });

  const { data: selectedPatient, isLoading: loadingDetail } = useQuery<PatientRow>({
    queryKey: ['patient-detail', selectedId],
    queryFn: () => patientApi.get(selectedId!),
    enabled: !!selectedId,
  });

  const handleSearch = (e: React.FormEvent) => {
    e.preventDefault();
    setQuery(searchInput.trim());
    setWorkspaceTab('list');
  };

  const resetAllFilters = () => {
    setSearchInput('');
    setQuery('');
    setGenderFilter('ALL');
    setStatusFilter('ALL');
  };

  const allPatients = data?.content ?? [];
  const rows = allPatients.filter((p) => {
    const matchGender = genderFilter === 'ALL' || p.gender === genderFilter;
    const matchStatus =
      statusFilter === 'ALL' ||
      (statusFilter === 'TEMP_EMERGENCY' ? Boolean(p.temporaryEmergency) : p.status === statusFilter);
    return matchGender && matchStatus;
  });

  const hasFilters = Boolean(query || genderFilter !== 'ALL' || statusFilter !== 'ALL');

  const navTabs: { id: WorkspaceTab; label: string; icon: React.ReactNode }[] = [
    { id: 'list', label: 'Patient List & Search', icon: <Users size={15} strokeWidth={1.75} /> },
    ...(canWrite
      ? [{ id: 'register' as WorkspaceTab, label: 'New Registration', icon: <UserPlus size={15} strokeWidth={1.75} /> }]
      : []),
    { id: 'duplicates', label: 'Duplicate Review & Merge', icon: <GitMerge size={15} strokeWidth={1.75} /> },
    { id: 'config', label: 'Registration Config', icon: <Settings size={15} strokeWidth={1.75} /> },
  ];

  return (
    <>
      <section className="hero">
        <div className="hero-inner">
          <div className="crumb">
            <Link to="/app/dashboard">Home</Link> / Patients
          </div>
          <div className="eyebrow">Patient Registration &amp; MPI</div>
          <h1>Patient registry</h1>
          <p>
            Patient search, intake registration, profile &amp; blood verification, documents, purpose-specific consents, and duplicate merge ({data?.totalElements ?? 0} active).
          </p>
        </div>
      </section>

      <div className="page space-y-6">
        {/* Workspace Screens Tabs */}
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div
            className="inline-flex max-w-full overflow-x-auto"
            style={{ border: '1px solid var(--line)', borderRadius: 'var(--radius)', background: '#ffffff' }}
            role="tablist"
            aria-label="Patient registration screens"
          >
            {navTabs.map((t, idx) => {
              const active = workspaceTab === t.id;
              return (
                <button
                  key={t.id}
                  type="button"
                  role="tab"
                  aria-selected={active}
                  onClick={() => {
                    setWorkspaceTab(t.id);
                    setBannerMsg('');
                  }}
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
        </div>

        {bannerMsg && (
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
            {bannerMsg}
          </div>
        )}

        {workspaceTab === 'list' && (
          <div className="space-y-6">
            {/* Search & Filter Strip */}
            <div className="grid grid-cols-1 md:grid-cols-[2fr_1fr_1fr_auto] gap-3 items-end">
              <form onSubmit={handleSearch} className="flex gap-2 items-end">
                <div className="field flex-1">
                  <label htmlFor="patient-search">Search existing patients</label>
                  <div className="relative">
                    <Search
                      size={16}
                      strokeWidth={1.75}
                      className="pointer-events-none absolute left-3 top-1/2 -translate-y-1/2"
                      style={{ color: 'var(--muted)' }}
                    />
                    <input
                      id="patient-search"
                      style={{ paddingLeft: '36px' }}
                      placeholder="Name, UHID, mobile, ABHA or emergency ref"
                      value={searchInput}
                      onChange={(e) => setSearchInput(e.target.value)}
                    />
                  </div>
                </div>
                <button type="submit" className="btn ghost">
                  Search
                </button>
              </form>

              <div className="field">
                <label htmlFor="patient-gender-filter">Sex</label>
                <select
                  id="patient-gender-filter"
                  value={genderFilter}
                  onChange={(e) => setGenderFilter(e.target.value)}
                >
                  <option value="ALL">All</option>
                  <option value="MALE">Male</option>
                  <option value="FEMALE">Female</option>
                  <option value="OTHER">Other</option>
                  <option value="UNKNOWN">Unknown</option>
                </select>
              </div>

              <div className="field">
                <label htmlFor="patient-status-filter">Status / Type</label>
                <select
                  id="patient-status-filter"
                  value={statusFilter}
                  onChange={(e) => setStatusFilter(e.target.value)}
                >
                  <option value="ALL">All</option>
                  <option value="ACTIVE">Active</option>
                  <option value="INACTIVE">Inactive</option>
                  <option value="TEMP_EMERGENCY">Temporary Emergency</option>
                </select>
              </div>

              {canWrite && (
                <button
                  type="button"
                  className="btn"
                  onClick={() => {
                    setWorkspaceTab('register');
                    setBannerMsg('');
                  }}
                >
                  <UserPlus size={16} strokeWidth={1.75} />
                  Register patient
                </button>
              )}
            </div>

            {/* Patient List */}
            <div>
              <div className="flex items-baseline justify-between gap-4 mb-3">
                <h2 className="sec-title" style={{ margin: 0 }}>
                  All patients ({rows.length})
                </h2>
                {hasFilters && (
                  <button type="button" className="btn ghost" onClick={resetAllFilters}>
                    Show all
                  </button>
                )}
              </div>

              {isLoading ? (
                <div className="space-y-2" aria-label="Loading patients">
                  {[0, 1, 2, 3].map((i) => (
                    <div key={i} className="skeleton-mint h-[46px]" />
                  ))}
                </div>
              ) : rows.length === 0 ? (
                <div className="empty-mint space-y-3">
                  <p className="text-sm m-0" style={{ color: 'var(--muted)' }}>
                    No patients matched your search.
                  </p>
                  <div className="flex flex-wrap justify-center gap-2">
                    {hasFilters && (
                      <button type="button" className="btn ghost" onClick={resetAllFilters}>
                        Show all patients
                      </button>
                    )}
                    {canWrite && (
                      <button type="button" className="btn" onClick={() => setWorkspaceTab('register')}>
                        Register new patient
                      </button>
                    )}
                  </div>
                </div>
              ) : (
                <div className="t-wrap">
                  <table className="t">
                    <thead>
                      <tr>
                        <th>UHID</th>
                        <th>Patient</th>
                        <th>Sex &amp; DOB / Age</th>
                        <th>Mobile / ABHA</th>
                        <th>Blood / Allergies</th>
                        <th className="text-right">Status</th>
                      </tr>
                    </thead>
                    <tbody>
                      {rows.map((p) => {
                        const isSelected = selectedId === p.id;
                        return (
                          <tr
                            key={p.id}
                            onClick={() => setSelectedId(p.id)}
                            className="cursor-pointer"
                            style={{ background: isSelected ? 'var(--mint-100)' : undefined }}
                          >
                            <td className="font-mono text-xs whitespace-nowrap">{p.uhid}</td>
                            <td className="font-medium whitespace-nowrap">
                              <span>{formatPatientName(p)}</span>
                              {p.temporaryEmergency && (
                                <span className="ml-2 chip warn">Temp EMG</span>
                              )}
                            </td>
                            <td style={{ color: 'var(--muted)' }} className="whitespace-nowrap">
                              {p.gender} · {formatDobOrAge(p)}
                            </td>
                            <td className="whitespace-nowrap">
                              <div>{p.phoneUnavailable || !p.phone ? 'Unavailable' : p.phone}</div>
                              {p.abhaNumber && (
                                <div className="text-[11px]" style={{ color: 'var(--muted)' }}>
                                  ABHA: {p.abhaNumber}
                                </div>
                              )}
                            </td>
                            <td className="whitespace-nowrap text-xs">
                              {p.bloodGroup ? (
                                <span className={p.bloodGroupVerified ? 'chip ok mr-1.5' : 'chip warn mr-1.5'}>
                                  {p.bloodGroup} {p.bloodGroupVerified ? '✓' : 'Unverified'}
                                </span>
                              ) : null}
                              <span style={{ color: 'var(--muted)' }}>{formatAllergyStatusLabel(p.allergyStatus)}</span>
                            </td>
                            <td className="text-right whitespace-nowrap">
                              <span className={p.status === 'ACTIVE' ? 'chip ok' : p.status === 'INACTIVE' ? 'chip warn' : 'chip bad'}>
                                {p.status === 'ACTIVE' ? 'Active' : p.status}
                              </span>
                            </td>
                          </tr>
                        );
                      })}
                    </tbody>
                  </table>
                </div>
              )}
            </div>

            {selectedId && loadingDetail && (
              <div className="grid grid-cols-1 lg:grid-cols-2 gap-4">
                <div className="skeleton-mint h-[180px]" />
                <div className="skeleton-mint h-[180px]" />
              </div>
            )}

            {selectedId && selectedPatient && (
              <PatientProfilePanel
                patient={selectedPatient}
                canWrite={canWrite}
                config={config}
                onClose={() => setSelectedId(null)}
                onUpdated={(m) => setBannerMsg(m)}
              />
            )}
          </div>
        )}

        {workspaceTab === 'register' && (
          <PatientRegistrationForm
            config={config}
            onCancel={() => setWorkspaceTab('list')}
            onOpenExisting={(existingId) => {
              setSelectedId(existingId);
              setWorkspaceTab('list');
            }}
            onSuccess={(created, msg) => {
              setBannerMsg(msg);
              setSelectedId(created.id);
              setSearchInput('');
              setQuery('');
              setWorkspaceTab('list');
            }}
          />
        )}

        {workspaceTab === 'duplicates' && (
          <DuplicateMergePanel
            patients={allPatients}
            canWrite={canWrite}
            onMerged={(targetId, message) => {
              setBannerMsg(message);
              setSelectedId(targetId);
            }}
          />
        )}

        {workspaceTab === 'config' && (
          <RegistrationConfigPanel
            config={config}
            canWrite={canWrite}
            onSaved={(message) => setBannerMsg(message)}
          />
        )}
      </div>
    </>
  );
}
