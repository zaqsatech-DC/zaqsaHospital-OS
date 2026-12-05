import { AlertTriangle } from 'lucide-react';

export function ServiceOfflineBanner({
  error,
  serviceName,
  profileHint,
}: {
  error: unknown;
  serviceName: string;
  profileHint: string;
}) {
  if (!error) return null;
  const status = (error as { response?: { status?: number } })?.response?.status;
  const msg =
    status === 502 || status === 503
      ? `${serviceName} is not currently running (optional Compose profile). Start it with: docker compose --profile ${profileHint} up -d`
      : (error as { response?: { data?: { detail?: string; error?: string; message?: string } } })?.response?.data
          ?.detail ??
        (error as { response?: { data?: { error?: string } } })?.response?.data?.error ??
        `Unable to load data from ${serviceName}.`;

  return (
    <div
      role="status"
      className="flex items-start gap-3 p-4 text-sm"
      style={{
        background: 'var(--warn-bg)',
        border: '1px solid rgba(122, 82, 18, 0.25)',
        borderRadius: 'var(--radius)',
        color: 'var(--warn-fg)',
      }}
    >
      <AlertTriangle size={18} strokeWidth={1.75} className="shrink-0 mt-0.5" style={{ color: 'var(--warn-fg)' }} />
      <div className="min-w-0">
        <div className="font-semibold" style={{ color: 'var(--ink)' }}>
          {serviceName} unavailable
        </div>
        <div className="mt-1 font-mono text-xs break-all" style={{ color: 'var(--warn-fg)' }}>
          {msg}
        </div>
      </div>
    </div>
  );
}
