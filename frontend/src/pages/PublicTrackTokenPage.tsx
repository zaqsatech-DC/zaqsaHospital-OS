import React, { useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { publicApi } from '../lib/api';
import PublicShell from '../components/PublicShell';
import { type PublicTrackResponse, type PublicTrackedToken, usePublicHospital, usePublicHref } from '../public/usePublicData';
import {
  formatTimeShort,
  publicSessionStatusMeta,
  publicTokenStatusMeta,
} from '../components/queue/publicQueueHelpers';
import { extractApiError } from '../components/queue/types';
import { AlertCircle, ArrowRight, RefreshCw, Ticket, XCircle } from 'lucide-react';

export default function PublicTrackTokenPage() {
  const qc = useQueryClient();
  const [searchParams] = useSearchParams();
  const pubHref = usePublicHref();
  const prefillUhid = searchParams.get('uhid') ?? '';

  const { data: hospitalData, isLoading: loadingHospital } = usePublicHospital();
  const queueMode = Boolean(hospitalData?.hospital?.queueMode);

  const [uhidInput, setUhidInput] = useState(prefillUhid);
  const [last4Input, setLast4Input] = useState('');
  const [websiteHp, setWebsiteHp] = useState('');
  const [formErr, setFormErr] = useState('');
  const [confirmCancelId, setConfirmCancelId] = useState<number | null>(null);

  const [activeCreds, setActiveCreds] = useState<{ uhid: string; phoneLast4: string } | null>(null);

  const {
    data: trackData,
    isLoading: loadingTrack,
    isFetching,
    error: trackError,
    refetch,
  } = useQuery<PublicTrackResponse>({
    queryKey: ['public-track-token', activeCreds?.uhid, activeCreds?.phoneLast4],
    queryFn: () =>
      publicApi.trackTokens({
        uhid: activeCreds!.uhid,
        phoneLast4: activeCreds!.phoneLast4,
        website: websiteHp,
      }),
    enabled: Boolean(queueMode && activeCreds),
    refetchInterval: 5000,
    retry: false,
  });

  const cancelMut = useMutation({
    mutationFn: (tokenId: number) =>
      publicApi.cancelToken({
        tokenId,
        uhid: activeCreds!.uhid,
        phoneLast4: activeCreds!.phoneLast4,
        website: websiteHp,
      }),
    onSuccess: () => {
      setConfirmCancelId(null);
      qc.invalidateQueries({ queryKey: ['public-track-token', activeCreds?.uhid, activeCreds?.phoneLast4] });
    },
    onError: (e: unknown) => {
      setFormErr(extractApiError(e, 'Unable to cancel token right now.'));
    },
  });

  const handleTrackSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    const cleanedUhid = uhidInput.trim().toUpperCase();
    const cleanedLast4 = last4Input.trim();
    if (!cleanedUhid || !/^\d{4}$/.test(cleanedLast4)) {
      setFormErr('Please enter your UHID and the last 4 digits of your registered phone number.');
      return;
    }
    setFormErr('');
    setConfirmCancelId(null);
    setActiveCreds({ uhid: cleanedUhid, phoneLast4: cleanedLast4 });
  };

  const resetSearch = () => {
    setActiveCreds(null);
    setConfirmCancelId(null);
    setFormErr('');
  };

  const tokens: PublicTrackedToken[] = trackData?.tokens ?? [];
  const queryErrMsg = trackError ? extractApiError(trackError, 'We could not find a matching patient') : '';
  const shownError = formErr || queryErrMsg;

  return (
    <PublicShell>
      <section className="hero">
        <div className="hero-inner">
          <div className="crumb">
            <Link to={pubHref('/')}>Home</Link> / Track My Token
          </div>
          <div className="eyebrow">Live Queue Tracker</div>
          <h1>Track your OPD token</h1>
          <p>
            Enter your UHID and the last 4 digits of your phone number to see live chamber progress (refreshes every 5 seconds).
          </p>
        </div>
      </section>

      <div className="page space-y-6">
        {!loadingHospital && !queueMode ? (
          <div className="card max-w-xl mx-auto space-y-4">
            <h2 className="text-[18px] font-medium m-0">Token tracker not active</h2>
            <p className="text-sm m-0" style={{ color: 'var(--muted)' }}>
              OPD token queues are currently turned off for this hospital.
            </p>
            <Link to={pubHref('/doctors')} className="btn inline-flex items-center gap-2">
              <span>View doctors</span>
              <ArrowRight size={15} />
            </Link>
          </div>
        ) : (
          <div className="max-w-3xl mx-auto space-y-6">
            <form onSubmit={handleTrackSubmit} className="card space-y-4">
              <div
                aria-hidden="true"
                style={{ position: 'absolute', left: '-9999px', width: '1px', height: '1px', overflow: 'hidden' }}
              >
                <label htmlFor="pub-track-website">Website</label>
                <input
                  id="pub-track-website"
                  name="website"
                  type="text"
                  tabIndex={-1}
                  autoComplete="off"
                  value={websiteHp}
                  onChange={(e) => setWebsiteHp(e.target.value)}
                />
              </div>

              <div className="flex flex-wrap items-center justify-between gap-2">
                <h2 className="text-[17px] font-medium m-0">Verify your token</h2>
                <Link to={pubHref('/token')} className="link text-xs">
                  Need a new token? Get one here <ArrowRight size={13} />
                </Link>
              </div>

              {shownError && (
                <div className="alert err flex items-start gap-2" role="alert">
                  <AlertCircle size={18} className="shrink-0 mt-0.5" />
                  <span>{shownError}</span>
                </div>
              )}

              <div className="grid grid-cols-1 sm:grid-cols-3 gap-4 items-end">
                <div className="field">
                  <label htmlFor="track-uhid">Patient UHID *</label>
                  <input
                    id="track-uhid"
                    required
                    placeholder="e.g. MUM2026000001"
                    value={uhidInput}
                    onChange={(e) => setUhidInput(e.target.value)}
                  />
                </div>
                <div className="field">
                  <label htmlFor="track-last4">Last 4 digits of phone *</label>
                  <input
                    id="track-last4"
                    required
                    inputMode="numeric"
                    maxLength={4}
                    pattern="[0-9]{4}"
                    placeholder="e.g. 4321"
                    value={last4Input}
                    onChange={(e) => setLast4Input(e.target.value.replace(/\D/g, '').slice(0, 4))}
                  />
                </div>
                <div className="flex gap-2">
                  <button type="submit" className="btn flex-1">
                    <Ticket size={16} />
                    <span>Track token</span>
                  </button>
                  {activeCreds && (
                    <button type="button" className="btn ghost" onClick={resetSearch}>
                      Clear
                    </button>
                  )}
                </div>
              </div>
            </form>

            {activeCreds && !trackError && (
              <>
                {loadingTrack ? (
                  <div className="skeleton-mint h-[200px]" />
                ) : tokens.length === 0 ? (
                  <div className="empty-mint space-y-3">
                    <p className="text-sm m-0" style={{ color: 'var(--muted)' }}>
                      No OPD tokens found today for UHID <span className="font-mono font-semibold">{activeCreds.uhid}</span>.
                    </p>
                    <Link to={pubHref('/token')} className="btn inline-flex items-center gap-2">
                      <Ticket size={15} />
                      <span>Get an OPD token</span>
                    </Link>
                  </div>
                ) : (
                  <div className="space-y-4">
                    <div className="flex flex-wrap items-center justify-between gap-2 text-xs" style={{ color: 'var(--muted)' }}>
                      <span>
                        Showing today&apos;s tokens for <strong className="font-mono">{trackData?.uhid}</strong> · Auto-refreshes every 5s
                      </span>
                      <button
                        type="button"
                        className="btn ghost py-1 px-2.5 text-xs"
                        onClick={() => refetch()}
                        disabled={isFetching}
                      >
                        <RefreshCw size={13} className={isFetching ? 'animate-spin' : ''} />
                        <span>Refresh</span>
                      </button>
                    </div>

                    {tokens.map((tok) => {
                      const tokMeta = publicTokenStatusMeta(tok.status);
                      const sessMeta = publicSessionStatusMeta(tok.sessionStatus);
                      return (
                        <div key={tok.tokenId} className="card space-y-4">
                          <div className="flex flex-wrap items-start justify-between gap-3">
                            <div>
                              <h3 className="text-[18px] font-semibold m-0">{tok.doctorName}</h3>
                              <div className="text-xs mt-0.5" style={{ color: 'var(--muted)' }}>
                                {tok.departmentName ? `${tok.departmentName} · ` : ''}
                                {tok.sessionLabel || 'OPD Session'}
                                {tok.sessionStartTime && tok.sessionEndTime
                                  ? ` (${formatTimeShort(tok.sessionStartTime)} – ${formatTimeShort(tok.sessionEndTime)})`
                                  : ''}
                                {' · '}
                                {tok.queueDate}
                              </div>
                            </div>
                            <span className={`chip ${tokMeta.chipClass}`}>{tokMeta.label}</span>
                          </div>

                          {tok.sessionStatus && tok.sessionStatus !== 'RUNNING' && tok.status !== 'COMPLETED' && tok.status !== 'CANCELLED' && (
                            <div
                              className="rounded-xl px-3.5 py-2.5 text-xs font-medium"
                              style={{ background: 'var(--mint-50)', border: '1px solid var(--line)', color: 'var(--green-800)' }}
                            >
                              Session status: {sessMeta.label}
                            </div>
                          )}

                          <div className="grid grid-cols-2 sm:grid-cols-4 gap-3">
                            <div
                              className="p-3.5 rounded-xl text-center"
                              style={{ background: 'var(--mint-50)', border: '1px solid var(--line)' }}
                            >
                              <div className="text-[11px] font-medium" style={{ color: 'var(--green-700)' }}>
                                Your Token
                              </div>
                              <div
                                className="text-3xl font-bold tabular-nums mt-0.5"
                                style={{ color: 'var(--green-700)' }}
                              >
                                {tok.formattedToken}
                              </div>
                            </div>

                            <div className="p-3.5 rounded-xl text-center" style={{ border: '1px solid var(--line)' }}>
                              <div className="text-[11px]" style={{ color: 'var(--muted)' }}>Now in Chamber</div>
                              <div className="text-2xl font-bold tabular-nums mt-0.5">
                                {tok.nowInChamberToken || '—'}
                              </div>
                            </div>

                            <div className="p-3.5 rounded-xl text-center" style={{ border: '1px solid var(--line)' }}>
                              <div className="text-[11px]" style={{ color: 'var(--muted)' }}>Next / Get Ready</div>
                              <div className="text-lg font-semibold tabular-nums mt-1">
                                {tok.nextToken || '—'}
                                {tok.getReadyToken ? ` / ${tok.getReadyToken}` : ''}
                              </div>
                            </div>

                            <div className="p-3.5 rounded-xl text-center" style={{ border: '1px solid var(--line)' }}>
                              <div className="text-[11px]" style={{ color: 'var(--muted)' }}>
                                {tok.status === 'IN_CONSULTATION' ? 'Turn Status' : 'Patients Ahead'}
                              </div>
                              {tok.status === 'IN_CONSULTATION' ? (
                                <div className="text-sm font-semibold mt-1.5" style={{ color: 'var(--green-700)' }}>
                                  Please enter chamber
                                </div>
                              ) : (
                                <>
                                  <div className="text-2xl font-bold tabular-nums mt-0.5">
                                    {tok.status === 'WAITING' ? tok.patientsAhead : '—'}
                                  </div>
                                  {tok.status === 'WAITING' && tok.patientsAhead > 0 && (
                                    <div className="text-[11px]" style={{ color: 'var(--muted)' }}>
                                      ~{tok.estimatedWaitMinutes} min wait
                                    </div>
                                  )}
                                </>
                              )}
                            </div>
                          </div>

                          {tok.canCancel && (
                            <div className="pt-2 border-t flex flex-wrap items-center justify-between gap-3" style={{ borderColor: 'var(--line)' }}>
                              {confirmCancelId === tok.tokenId ? (
                                <div className="flex flex-wrap items-center gap-2 w-full justify-between">
                                  <span className="text-xs font-medium">
                                    Cancel token #{tok.formattedToken} for {tok.doctorName}?
                                  </span>
                                  <div className="flex gap-2">
                                    <button
                                      type="button"
                                      className="btn ghost text-xs"
                                      onClick={() => setConfirmCancelId(null)}
                                      disabled={cancelMut.isPending}
                                    >
                                      Keep token
                                    </button>
                                    <button
                                      type="button"
                                      className="btn text-xs"
                                      disabled={cancelMut.isPending}
                                      onClick={() => cancelMut.mutate(tok.tokenId)}
                                    >
                                      <XCircle size={14} />
                                      <span>{cancelMut.isPending ? 'Cancelling…' : 'Confirm cancel'}</span>
                                    </button>
                                  </div>
                                </div>
                              ) : (
                                <button
                                  type="button"
                                  className="btn ghost text-xs"
                                  onClick={() => setConfirmCancelId(tok.tokenId)}
                                >
                                  <XCircle size={14} />
                                  <span>Cancel my token</span>
                                </button>
                              )}
                            </div>
                          )}
                        </div>
                      );
                    })}
                  </div>
                )}
              </>
            )}
          </div>
        )}
      </div>
    </PublicShell>
  );
}
