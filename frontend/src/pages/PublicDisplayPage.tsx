import { useEffect, useState } from 'react';
import { Link, useParams, useSearchParams } from 'react-router-dom';
import { usePublicDoctorDisplay, usePublicHref, type PublicSessionStatus } from '../public/usePublicData';
import { withHospitalParam } from '../public/publicUrl';
import { formatTimeShort, publicSessionStatusMeta } from '../components/queue/publicQueueHelpers';
import QrCodeSvg from '../components/queue/QrCodeSvg';
import { ZaqsaLogo } from '../components/ZaqsaLogo';
import { Clock, Maximize2, Minimize2, RefreshCw } from 'lucide-react';
import clsx from 'clsx';
import '../public/public.css';

function pickActiveSession(sessions: PublicSessionStatus[], requestedId?: string | null): PublicSessionStatus | null {
  if (sessions.length === 0) return null;
  if (requestedId) {
    const matched = sessions.find((s) => String(s.id) === requestedId);
    if (matched) return matched;
  }
  return (
    sessions.find((s) => s.status === 'RUNNING')
    ?? sessions.find((s) => s.status === 'PAUSED')
    ?? sessions.find((s) => s.status === 'NOT_STARTED')
    ?? sessions[0]
  );
}

export default function PublicDisplayPage() {
  const { doctorId } = useParams<{ doctorId: string }>();
  const [searchParams, setSearchParams] = useSearchParams();
  const docIdNum = Number(doctorId || 0);
  const requestedSessionId = searchParams.get('sessionId');

  const { data, isLoading, error, isFetching, refetch } = usePublicDoctorDisplay(docIdNum);
  const [nowClock, setNowClock] = useState<string>('');
  const [isFullscreen, setIsFullscreen] = useState(false);

  const tz = data?.timezone || 'Asia/Kolkata';

  useEffect(() => {
    const updateClock = () => {
      try {
        setNowClock(
          new Intl.DateTimeFormat('en-IN', {
            timeZone: tz,
            hour: '2-digit',
            minute: '2-digit',
            second: '2-digit',
            hour12: true,
          }).format(new Date()),
        );
      } catch {
        setNowClock(new Date().toLocaleTimeString());
      }
    };
    updateClock();
    const t = setInterval(updateClock, 1000);
    return () => clearInterval(t);
  }, [tz]);

  useEffect(() => {
    const onFsChange = () => setIsFullscreen(Boolean(document.fullscreenElement));
    document.addEventListener('fullscreenchange', onFsChange);
    return () => document.removeEventListener('fullscreenchange', onFsChange);
  }, []);

  const toggleFullscreen = async () => {
    try {
      if (document.fullscreenElement) {
        await document.exitFullscreen();
      } else {
        await document.documentElement.requestFullscreen();
      }
    } catch {
      /* ignore browser fullscreen restriction */
    }
  };

  const pubHref = usePublicHref();
  const sessions = data?.sessions ?? [];
  const activeSession = pickActiveSession(sessions, requestedSessionId);
  const statusMeta = publicSessionStatusMeta(activeSession?.status);
  const trackPath = withHospitalParam('/track');
  const trackUrl =
    typeof window !== 'undefined' ? `${window.location.origin}${trackPath}` : trackPath;

  return (
    <div className="public-theme min-h-screen flex flex-col" style={{ background: '#fdf6f8' }}>
      {/* Top Waiting Room Header Bar */}
      <header
        className="px-6 py-4 flex flex-wrap items-center justify-between gap-4"
        style={{ background: '#8c173c', color: '#ffffff' }}
      >
        <div className="flex items-center gap-4 min-w-0">
          <div className="bg-white rounded-xl px-3 py-1.5 shrink-0">
            <ZaqsaLogo subtitle={data?.hospital?.name || 'ZAQSA Hospital'} size="sm" />
          </div>
          <div className="min-w-0">
            <h1 className="text-xl sm:text-2xl font-semibold m-0 truncate text-white">
              {data?.doctor?.fullName || `Doctor #${docIdNum}`}
            </h1>
            <div className="text-xs sm:text-sm text-white/85 truncate">
              {[data?.doctor?.departmentName, data?.doctor?.branchName].filter(Boolean).join(' · ') || 'OPD Waiting Room Display'}
            </div>
          </div>
        </div>

        <div className="flex items-center gap-4">
          <div className="text-right">
            <div className="text-xl sm:text-2xl font-bold tabular-nums leading-tight">{nowClock}</div>
            <div className="text-xs text-white/80 tabular-nums">{data?.date || 'Today'}</div>
          </div>

          <button
            type="button"
            onClick={() => refetch()}
            disabled={isFetching}
            title="Refresh display"
            className="p-2 rounded-lg border border-white/25 bg-white/10 text-white hover:bg-white/20 cursor-pointer"
          >
            <RefreshCw size={18} className={isFetching ? 'animate-spin' : ''} />
          </button>

          <button
            type="button"
            onClick={toggleFullscreen}
            title={isFullscreen ? 'Exit fullscreen' : 'Enter fullscreen'}
            className="p-2 rounded-lg border border-white/25 bg-white/10 text-white hover:bg-white/20 cursor-pointer"
          >
            {isFullscreen ? <Minimize2 size={18} /> : <Maximize2 size={18} />}
          </button>
        </div>
      </header>

      {/* Main Waiting Room Board */}
      <main className="flex-1 max-w-6xl w-full mx-auto p-6 flex flex-col justify-between gap-6">
        {isLoading ? (
          <div className="skeleton-mint h-[420px] rounded-2xl" />
        ) : error || !data ? (
          <div className="card p-10 text-center space-y-3 max-w-xl mx-auto my-auto">
            <h2 className="text-2xl font-semibold m-0">Waiting room display unavailable</h2>
            <p className="text-sm m-0" style={{ color: 'var(--muted)' }}>
              OPD token queue display is not available for this doctor right now.
            </p>
            <Link to={pubHref('/doctors')} className="btn inline-flex">
              Back to directory
            </Link>
          </div>
        ) : sessions.length === 0 ? (
          <div className="card p-12 text-center space-y-3 max-w-2xl mx-auto my-auto">
            <div className="text-2xl font-semibold">No OPD sessions scheduled today</div>
            <p className="text-base m-0" style={{ color: 'var(--muted)' }}>
              {data.doctor.fullName} has no active outpatient session on {data.date}.
            </p>
          </div>
        ) : activeSession ? (
          <>
            {/* Session Bar */}
            <div className="flex flex-wrap items-center justify-between gap-3">
              <div className="flex flex-wrap items-center gap-2">
                {sessions.map((s) => {
                  const selected = s.id === activeSession.id;
                  return (
                    <button
                      key={s.id}
                      type="button"
                      onClick={() => setSearchParams({ sessionId: String(s.id) })}
                      className={clsx(
                        'px-4 py-2 rounded-full text-sm font-semibold cursor-pointer transition-colors',
                      )}
                      style={{
                        background: selected ? '#8c173c' : '#ffffff',
                        color: selected ? '#ffffff' : '#1a1618',
                        border: `1px solid ${selected ? '#8c173c' : '#eadce0'}`,
                      }}
                    >
                      {s.label || 'OPD'} ({formatTimeShort(s.startTime)} – {formatTimeShort(s.endTime)})
                    </button>
                  );
                })}
              </div>

              <span className={`chip ${statusMeta.chipClass} text-sm px-3.5 py-1.5`}>
                {statusMeta.label}
              </span>
            </div>

            {activeSession.status !== 'RUNNING' && (
              <div
                className="rounded-2xl px-6 py-4 text-center text-lg font-semibold"
                style={{ background: '#fdeef2', color: '#6e102d', border: '1px solid #f8c4d2' }}
              >
                {statusMeta.label}
              </div>
            )}

            {/* Giant Token Hero Grid */}
            <div className="grid grid-cols-1 lg:grid-cols-12 gap-6 items-stretch">
              {/* Now in Chamber (7 cols) */}
              <div
                className="lg:col-span-7 rounded-3xl p-8 flex flex-col items-center justify-center text-center shadow-sm"
                style={{ background: '#8c173c', color: '#ffffff', minHeight: '300px' }}
              >
                <div className="text-lg sm:text-xl uppercase tracking-[0.18em] font-semibold text-white/85">
                  Now in Chamber
                </div>
                <div
                  className="font-bold tabular-nums leading-none my-4"
                  style={{ fontSize: 'clamp(96px, 14vw, 176px)' }}
                >
                  {activeSession.nowInChamberToken || '—'}
                </div>
                <div className="text-sm text-white/80 flex items-center gap-2">
                  <Clock size={16} />
                  <span>
                    {activeSession.label || 'OPD Session'} · {formatTimeShort(activeSession.startTime)} – {formatTimeShort(activeSession.endTime)}
                  </span>
                </div>
              </div>

              {/* Next & Get Ready (5 cols) */}
              <div className="lg:col-span-5 flex flex-col gap-6">
                <div
                  className="flex-1 rounded-3xl p-6 bg-white flex flex-col items-center justify-center text-center"
                  style={{ border: '2px solid #8c173c' }}
                >
                  <div className="text-base uppercase tracking-[0.14em] font-semibold" style={{ color: '#8c173c' }}>
                    Next
                  </div>
                  <div
                    className="font-bold tabular-nums leading-none mt-2"
                    style={{ fontSize: 'clamp(56px, 7vw, 88px)', color: '#1a1618' }}
                  >
                    {activeSession.nextToken || '—'}
                  </div>
                </div>

                <div
                  className="flex-1 rounded-3xl p-6 bg-white flex flex-col items-center justify-center text-center"
                  style={{ border: '1px solid #eadce0' }}
                >
                  <div className="text-base uppercase tracking-[0.14em] font-semibold" style={{ color: '#5a4f54' }}>
                    Get Ready
                  </div>
                  <div
                    className="font-bold tabular-nums leading-none mt-2"
                    style={{ fontSize: 'clamp(52px, 6.5vw, 80px)', color: '#1a1618' }}
                  >
                    {activeSession.getReadyToken || '—'}
                  </div>
                </div>
              </div>
            </div>

            {/* Bottom Summary + Phone QR Strip */}
            <div className="grid grid-cols-1 md:grid-cols-4 gap-4 items-center">
              <div className="card text-center py-4">
                <div className="text-xs uppercase tracking-wider" style={{ color: 'var(--muted)' }}>
                  Patients Waiting
                </div>
                <div className="text-3xl font-bold tabular-nums mt-1" style={{ color: '#8c173c' }}>
                  {activeSession.waitingCount}
                </div>
              </div>

              <div className="card text-center py-4">
                <div className="text-xs uppercase tracking-wider" style={{ color: 'var(--muted)' }}>
                  Completed Today
                </div>
                <div className="text-3xl font-bold tabular-nums mt-1">
                  {activeSession.completedCount}
                </div>
              </div>

              <div className="card text-center py-4">
                <div className="text-xs uppercase tracking-wider" style={{ color: 'var(--muted)' }}>
                  Est. Time / Patient
                </div>
                <div className="text-3xl font-bold tabular-nums mt-1">
                  ~{activeSession.estimatedAvgMinutes}m
                </div>
              </div>

              <div className="card py-3 px-4 flex items-center gap-3">
                <div className="shrink-0">
                  <QrCodeSvg value={trackUrl} size={68} label="Scan to track your OPD token on your phone" />
                </div>
                <div className="text-left min-w-0">
                  <div className="text-xs font-semibold" style={{ color: '#8c173c' }}>
                    Track on your phone
                  </div>
                  <div className="text-[11px] mt-0.5 break-all" style={{ color: 'var(--muted)' }}>
                    Scan QR or visit /track with your UHID
                  </div>
                </div>
              </div>
            </div>
          </>
        ) : null}
      </main>
    </div>
  );
}
