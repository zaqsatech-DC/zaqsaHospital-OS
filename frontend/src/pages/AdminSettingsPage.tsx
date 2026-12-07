import React, { useEffect, useState } from 'react';
import { useMutation, useQuery } from '@tanstack/react-query';
import { aiApi, authApi, orgApi } from '../lib/api';
import { useAuth } from '../contexts/AuthContext';
import { Clock, ShieldCheck, Sparkles } from 'lucide-react';

export default function AdminSettingsPage() {
  const { user, refreshEntitlements } = useAuth();
  const tenantId = user?.tenantId ?? 1;

  // OPD Queue Mode Settings
  const [queueMode, setQueueMode] = useState(Boolean(user?.queueMode));
  const [openingMin, setOpeningMin] = useState(String(user?.queueOpeningMinutesBefore ?? 60));
  const [timezone, setTimezone] = useState(user?.timezone ?? 'Asia/Kolkata');
  const [qMsg, setQMsg] = useState('');
  const [qErr, setQErr] = useState('');

  const { data: queueSettings } = useQuery<{
    queueMode: boolean;
    queueOpeningMinutesBefore: number;
    timezone: string;
  }>({
    queryKey: ['admin-queue-settings', tenantId],
    queryFn: () => orgApi.getQueueSettings(tenantId),
    retry: false,
  });

  useEffect(() => {
    if (!queueSettings) return;
    setQueueMode(Boolean(queueSettings.queueMode));
    setOpeningMin(String(queueSettings.queueOpeningMinutesBefore ?? 60));
    setTimezone(queueSettings.timezone || 'Asia/Kolkata');
  }, [queueSettings]);

  const queueSettingsMut = useMutation({
    mutationFn: (e: React.FormEvent) => {
      e.preventDefault();
      return orgApi.updateQueueSettings(tenantId, {
        queueMode,
        queueOpeningMinutesBefore: Math.max(0, Number(openingMin || 60)),
        timezone: timezone.trim() || 'Asia/Kolkata',
      });
    },
    onSuccess: async () => {
      setQErr('');
      setQMsg(queueMode ? 'OPD Token Queue mode enabled for this hospital.' : 'Switched back to slot-based appointment mode.');
      await refreshEntitlements();
    },
    onError: (e: unknown) => {
      const ex = e as { response?: { data?: { detail?: string; error?: string; message?: string } } };
      setQMsg('');
      setQErr(ex?.response?.data?.detail ?? ex?.response?.data?.error ?? ex?.response?.data?.message ?? 'Failed to save queue settings');
    },
  });

  // MFA Setup
  const [mfaSecret, setMfaSecret] = useState<{ secret: string; qrCodeUri: string } | null>(null);
  const [mfaCode, setMfaCode] = useState('');
  const [mfaMsg, setMfaMsg] = useState('');
  const [mfaErr, setMfaErr] = useState('');

  // AI Drug Interaction Checker
  const [medsInput, setMedsInput] = useState('Warfarin, Aspirin');
  const [aiResult, setAiResult] = useState('');
  const [aiErr, setAiErr] = useState('');

  const setupMfaMut = useMutation({
    mutationFn: () => authApi.setupMfa(),
    onSuccess: (res: { secret: string; qrCodeUri: string }) => {
      setMfaErr('');
      setMfaMsg('');
      setMfaSecret(res);
    },
    onError: (e: unknown) => {
      const ex = e as { response?: { data?: { message?: string; error?: string } } };
      setMfaErr(ex?.response?.data?.message ?? ex?.response?.data?.error ?? 'Failed to initialize MFA setup');
    },
  });

  const verifyMfaMut = useMutation({
    mutationFn: (e: React.FormEvent) => {
      e.preventDefault();
      return authApi.verifyMfa(mfaCode.trim());
    },
    onSuccess: (res: { message?: string }) => {
      setMfaErr('');
      setMfaMsg(res?.message ?? 'MFA enabled successfully');
      setMfaSecret(null);
      setMfaCode('');
    },
    onError: (e: unknown) => {
      const ex = e as { response?: { data?: { message?: string; error?: string } } };
      setMfaErr(ex?.response?.data?.message ?? ex?.response?.data?.error ?? 'Invalid TOTP verification code');
    },
  });

  const aiMut = useMutation({
    mutationFn: (e: React.FormEvent) => {
      e.preventDefault();
      const meds = medsInput.split(',').map((s) => s.trim()).filter(Boolean);
      return aiApi.checkDrugInteractions(meds);
    },
    onSuccess: (res: { interactions_draft?: string }) => {
      setAiErr('');
      setAiResult(res?.interactions_draft ?? JSON.stringify(res));
    },
    onError: (e: unknown) => {
      const ex = e as { response?: { data?: { detail?: string; error?: string } } };
      setAiErr(ex?.response?.data?.detail ?? ex?.response?.data?.error ?? 'AI service unavailable (check LLM API key config)');
    },
  });

  return (
    <div className="page">
      <header className="page-head">
        <div>
          <h1>Admin Settings &amp; Clinical AI Tools</h1>
          <p>Account two-factor security and AI advisory tools.</p>
        </div>
      </header>

      <div className="dash-grid">
        {/* OPD Token Queue Mode */}
        <section className="panel span-12 space-y-4">
          <div className="panel-head mb-0">
            <h2 className="flex items-center gap-2">
              <Clock size={18} strokeWidth={1.5} style={{ color: 'var(--green-deep)' }} />
              OPD Token Queue &amp; Timing Settings
            </h2>
          </div>

          <p className="text-xs m-0" style={{ color: 'var(--muted)' }}>
            Switch outpatient scheduling between legacy appointment slots and live session-based token queues without losing existing data.
          </p>

          {qErr && (
            <div role="alert" className="px-4 py-3 text-sm" style={{ border: '1px solid var(--alert)', background: 'var(--alert-bg)', color: 'var(--alert)' }}>
              {qErr}
            </div>
          )}
          {qMsg && (
            <div role="status" className="px-4 py-3 text-sm" style={{ border: '1px solid var(--green-700)', background: 'var(--green-tint)', color: 'var(--ink)' }}>
              {qMsg}
            </div>
          )}

          <form onSubmit={(e) => queueSettingsMut.mutate(e)} className="grid grid-cols-1 md:grid-cols-4 gap-4 items-end">
            <label className="flex items-center gap-2.5 text-sm font-medium cursor-pointer pb-2">
              <input
                type="checkbox"
                checked={queueMode}
                onChange={(e) => setQueueMode(e.target.checked)}
                className="w-4 h-4 accent-[var(--green-700)]"
              />
              <span>Enable OPD Token Queue Mode</span>
            </label>

            <div className="field">
              <label htmlFor="q-open-min">Opens before session (min)</label>
              <input
                id="q-open-min"
                type="number"
                min={0}
                max={720}
                value={openingMin}
                onChange={(e) => setOpeningMin(e.target.value)}
              />
            </div>

            <div className="field">
              <label htmlFor="q-tz">Hospital Time Zone</label>
              <input
                id="q-tz"
                value={timezone}
                onChange={(e) => setTimezone(e.target.value)}
                placeholder="Asia/Kolkata"
              />
            </div>

            <button type="submit" className="btn" disabled={queueSettingsMut.isPending}>
              {queueSettingsMut.isPending ? 'Saving…' : 'Save queue settings'}
            </button>
          </form>
        </section>

        {/* 2FA MFA Setup */}
        <section className="panel span-6 space-y-4">
          <div className="panel-head mb-0">
            <h2 className="flex items-center gap-2">
              <ShieldCheck size={18} strokeWidth={1.5} style={{ color: 'var(--green-deep)' }} />
              Two-factor authentication (TOTP MFA)
            </h2>
          </div>

          <p className="text-sm flex flex-wrap items-center gap-2" style={{ color: 'var(--muted)' }}>
            <span>
              Account: <b style={{ color: 'var(--ink)' }}>{user?.username}</b> · Current MFA status:
            </span>
            <span className={user?.mfaEnabled ? 'chip ok' : 'chip warn'}>
              {user?.mfaEnabled ? 'Enabled' : 'Disabled'}
            </span>
          </p>

          {mfaErr && (
            <div
              role="alert"
              className="px-4 py-3 text-sm"
              style={{ border: '1px solid var(--alert)', background: 'var(--alert-bg)', color: 'var(--alert)' }}
            >
              {mfaErr}
            </div>
          )}
          {mfaMsg && (
            <div
              role="status"
              className="px-4 py-3 text-sm"
              style={{ border: '1px solid var(--ink)', background: 'var(--green-tint)', color: 'var(--ink)' }}
            >
              {mfaMsg}
            </div>
          )}

          {!mfaSecret ? (
            <button
              type="button"
              className="btn"
              onClick={() => setupMfaMut.mutate()}
              disabled={setupMfaMut.isPending}
            >
              {setupMfaMut.isPending ? 'Generating…' : 'Generate TOTP secret'}
            </button>
          ) : (
            <form className="space-y-3" onSubmit={(e) => verifyMfaMut.mutate(e)}>
              <div
                className="p-4 text-xs space-y-1.5"
                style={{ background: 'var(--bg)', border: '1px solid var(--line)', color: 'var(--ink)' }}
              >
                <div>
                  <b>Secret Key:</b> <code className="font-mono">{mfaSecret.secret}</code>
                </div>
                <div className="break-all" style={{ color: 'var(--muted)' }}>
                  <b>otpauth URI:</b> {mfaSecret.qrCodeUri}
                </div>
              </div>
              <div className="flex flex-wrap sm:flex-nowrap gap-2">
                <input
                  aria-label="6-digit authenticator code"
                  className="input flex-1"
                  placeholder="Enter 6-digit authenticator code"
                  value={mfaCode}
                  onChange={(e) => setMfaCode(e.target.value)}
                  maxLength={6}
                  required
                />
                <button type="submit" className="btn shrink-0" disabled={verifyMfaMut.isPending}>
                  {verifyMfaMut.isPending ? 'Verifying…' : 'Verify'}
                </button>
              </div>
            </form>
          )}
        </section>

        {/* AI Drug Interaction Check */}
        <section className="panel span-6 space-y-4">
          <div className="panel-head mb-0">
            <h2 className="flex items-center gap-2">
              <Sparkles size={18} strokeWidth={1.5} style={{ color: 'var(--green-deep)' }} />
              AI drug interaction checker (Advisory)
            </h2>
          </div>

          <p className="text-xs" style={{ color: 'var(--muted)' }}>
            Non-autonomous draft analysis via <code className="font-mono">ai-service</code> (
            <code className="font-mono">/ai/drug-interactions</code>) — pharmacist review required.
          </p>

          <form className="space-y-3" onSubmit={(e) => aiMut.mutate(e)}>
            <div>
              <label htmlFor="ai-meds-input" className="text-xs block mb-1" style={{ color: 'var(--muted)' }}>
                Medications (comma-separated, min 2)
              </label>
              <input
                id="ai-meds-input"
                className="input"
                placeholder="Comma-separated medications (min 2)"
                value={medsInput}
                onChange={(e) => setMedsInput(e.target.value)}
                required
              />
            </div>
            <button type="submit" className="btn" disabled={aiMut.isPending}>
              {aiMut.isPending ? 'Checking interactions…' : 'Check interactions'}
            </button>
          </form>

          {aiErr && (
            <div
              role="alert"
              className="px-4 py-3 text-sm"
              style={{ border: '1px solid var(--warn)', background: 'var(--warn-bg)', color: 'var(--ink)' }}
            >
              {aiErr}
            </div>
          )}
          {aiResult && (
            <pre
              className="p-4 text-xs whitespace-pre-wrap"
              style={{ background: 'var(--bg)', border: '1px solid var(--line)', color: 'var(--ink)' }}
            >
              {aiResult}
            </pre>
          )}
        </section>
      </div>
    </div>
  );
}
