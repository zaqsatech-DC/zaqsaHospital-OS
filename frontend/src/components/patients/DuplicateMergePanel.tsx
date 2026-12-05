import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { patientApi } from '../../lib/api';
import { useAuth } from '../../contexts/AuthContext';
import { GitMerge, RefreshCw, AlertTriangle } from 'lucide-react';
import { formatDobOrAge, formatPatientName } from './types';
import type { DuplicateGroup, MergeResponse, PatientRow } from './types';

interface Props {
  patients: PatientRow[];
  canWrite: boolean;
  onMerged: (targetId: string, message: string) => void;
}

export function DuplicateMergePanel({ patients, canWrite, onMerged }: Props) {
  const { user } = useAuth();
  const qc = useQueryClient();
  const [sourceId, setSourceId] = useState('');
  const [targetId, setTargetId] = useState('');
  const [reason, setReason] = useState('Duplicate registration resolved');
  const [preferSource, setPreferSource] = useState(false);
  const [err, setErr] = useState('');
  const [lastResult, setLastResult] = useState<MergeResponse | null>(null);

  const { data: clusters = [], isLoading: loadingClusters, refetch } = useQuery<DuplicateGroup[]>({
    queryKey: ['patient-duplicates'],
    queryFn: () => patientApi.listDuplicateClusters(),
  });

  const mergeMut = useMutation({
    mutationFn: () =>
      patientApi.mergePatients({
        sourcePatientId: sourceId,
        targetPatientId: targetId,
        reason: reason.trim() || undefined,
        mergedBy: user?.fullName || user?.username || 'Staff',
        preferSourceDemographics: preferSource,
      }),
    onSuccess: (res: MergeResponse) => {
      setErr('');
      setLastResult(res);
      setSourceId('');
      qc.invalidateQueries({ queryKey: ['patients-search'] });
      qc.invalidateQueries({ queryKey: ['patient-duplicates'] });
      qc.invalidateQueries({ queryKey: ['patient-detail', res.targetPatientId] });
      onMerged(
        res.targetPatientId,
        `Merged ${res.sourceUhid} into ${res.targetUhid} (${res.transferredAllergies} allergies, ${res.transferredConsents} consents, ${res.transferredDocuments} documents transferred).`,
      );
    },
    onError: (e: unknown) => {
      const ex = e as { response?: { data?: { detail?: string; message?: string } } };
      setErr(ex?.response?.data?.detail ?? ex?.response?.data?.message ?? 'Patient merge failed');
    },
  });

  const srcPatient = patients.find((p) => p.id === sourceId);
  const tgtPatient = patients.find((p) => p.id === targetId);

  return (
    <div className="space-y-6">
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

      {lastResult && (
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
          Merge complete: <strong>{lastResult.sourceUhid}</strong> → <strong>{lastResult.targetUhid}</strong> (Audit #
          {lastResult.auditId.slice(0, 8)}).
        </div>
      )}

      {/* Detected Duplicate Clusters */}
      <section className="card space-y-4">
        <div className="flex flex-wrap items-center justify-between gap-2 pb-3" style={{ borderBottom: '1px solid var(--line)' }}>
          <div>
            <h2 className="text-[17px] font-medium m-0 flex items-center gap-2">
              <AlertTriangle size={16} strokeWidth={1.75} style={{ color: 'var(--warn-fg)' }} />
              Detected duplicate clusters ({clusters.length})
            </h2>
            <p className="text-xs m-0 mt-1" style={{ color: 'var(--muted)' }}>
              Records sharing ABHA number, National ID, Name + DOB, or Mobile + First Name.
            </p>
          </div>
          <button type="button" className="btn ghost" onClick={() => refetch()}>
            <RefreshCw size={14} strokeWidth={1.75} />
            Rescan
          </button>
        </div>

        {loadingClusters ? (
          <div className="skeleton-mint h-[80px] w-full" />
        ) : clusters.length === 0 ? (
          <div className="empty-mint">
            <p className="text-sm m-0" style={{ color: 'var(--muted)' }}>
              No duplicate patient clusters detected right now. You can still manually merge two records below.
            </p>
          </div>
        ) : (
          <div className="space-y-3">
            {clusters.map((g, idx) => (
              <div
                key={idx}
                className="p-4 space-y-3"
                style={{
                  borderRadius: 'var(--radius)',
                  background: 'var(--mint-50)',
                  border: '1px solid var(--line)',
                }}
              >
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <span className="chip warn">{g.matchReason}</span>
                  {g.candidates.length >= 2 && (
                    <button
                      type="button"
                      className="btn ghost"
                      onClick={() => {
                        setTargetId(g.candidates[g.candidates.length - 1].id);
                        setSourceId(g.candidates[0].id);
                        setErr('');
                      }}
                    >
                      Load into merge tool
                    </button>
                  )}
                </div>
                <div className="t-wrap">
                  <table className="t">
                    <thead>
                      <tr>
                        <th>UHID</th>
                        <th>Patient Name</th>
                        <th>Sex / Age</th>
                        <th>Mobile / ABHA</th>
                        <th className="text-right">Status</th>
                      </tr>
                    </thead>
                    <tbody>
                      {g.candidates.map((c) => (
                        <tr key={c.id}>
                          <td className="font-mono text-xs">{c.uhid}</td>
                          <td>{formatPatientName(c)}</td>
                          <td style={{ color: 'var(--muted)' }}>
                            {c.gender} · {formatDobOrAge(c)}
                          </td>
                          <td>{c.phone || c.abhaNumber || '—'}</td>
                          <td className="text-right">
                            <span className="chip ok">{c.status}</span>
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              </div>
            ))}
          </div>
        )}
      </section>

      {/* Patient Merge Builder */}
      {canWrite && (
        <section className="card space-y-4">
          <div className="flex items-center justify-between pb-3" style={{ borderBottom: '1px solid var(--line)' }}>
            <h2 className="text-[17px] font-medium m-0 flex items-center gap-2">
              <GitMerge size={16} strokeWidth={1.75} style={{ color: 'var(--green-700)' }} />
              Patient merge tool
            </h2>
            <span className="tag">Source → Master</span>
          </div>

          <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
            <div className="field">
              <label htmlFor="merge-source">Duplicate Source Patient (will be marked MERGED)</label>
              <select
                id="merge-source"
                value={sourceId}
                onChange={(e) => setSourceId(e.target.value)}
              >
                <option value="">-- Select Source Duplicate --</option>
                {patients.map((p) => (
                  <option key={p.id} value={p.id}>
                    {p.uhid} · {formatPatientName(p)} ({p.phone || 'No mobile'})
                  </option>
                ))}
              </select>
            </div>

            <div className="field">
              <label htmlFor="merge-target">Master Target Patient (surviving UHID)</label>
              <select
                id="merge-target"
                value={targetId}
                onChange={(e) => setTargetId(e.target.value)}
              >
                <option value="">-- Select Target Master --</option>
                {patients.map((p) => (
                  <option key={p.id} value={p.id}>
                    {p.uhid} · {formatPatientName(p)} ({p.phone || 'No mobile'})
                  </option>
                ))}
              </select>
            </div>
          </div>

          {srcPatient && tgtPatient && (
            <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
              <div className="panel-mint space-y-1 text-xs">
                <div className="font-semibold" style={{ color: 'var(--warn-fg)' }}>
                  Source (retiring → MERGED): {srcPatient.uhid}
                </div>
                <div>Name: {formatPatientName(srcPatient)}</div>
                <div>
                  Sex / Age: {srcPatient.gender} · {formatDobOrAge(srcPatient)}
                </div>
                <div>Mobile: {srcPatient.phone || 'Unavailable'}</div>
                <div>ABHA: {srcPatient.abhaNumber || '—'}</div>
              </div>
              <div className="panel-mint space-y-1 text-xs">
                <div className="font-semibold" style={{ color: 'var(--green-700)' }}>
                  Target (surviving UHID): {tgtPatient.uhid}
                </div>
                <div>Name: {formatPatientName(tgtPatient)}</div>
                <div>
                  Sex / Age: {tgtPatient.gender} · {formatDobOrAge(tgtPatient)}
                </div>
                <div>Mobile: {tgtPatient.phone || 'Unavailable'}</div>
                <div>ABHA: {tgtPatient.abhaNumber || '—'}</div>
              </div>
            </div>
          )}

          <div className="grid grid-cols-1 md:grid-cols-2 gap-4 items-end">
            <div className="field">
              <label htmlFor="merge-reason">Audit Reason</label>
              <input
                id="merge-reason"
                placeholder="Reason for merge"
                value={reason}
                onChange={(e) => setReason(e.target.value)}
              />
            </div>

            <label className="inline-flex items-center gap-2 text-xs font-medium cursor-pointer pb-2">
              <input
                type="checkbox"
                checked={preferSource}
                onChange={(e) => setPreferSource(e.target.checked)}
              />
              Prefer non-blank source name if master name differs
            </label>
          </div>

          <div className="flex justify-end">
            <button
              type="button"
              className="btn"
              disabled={!sourceId || !targetId || sourceId === targetId || mergeMut.isPending}
              onClick={() => mergeMut.mutate()}
            >
              <GitMerge size={15} strokeWidth={1.75} />
              {mergeMut.isPending ? 'Merging records…' : 'Merge source into master'}
            </button>
          </div>
        </section>
      )}
    </div>
  );
}
