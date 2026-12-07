import { Printer } from 'lucide-react';
import QrCodeSvg from './QrCodeSvg';
import { formatTimeShort } from './publicQueueHelpers';
import { withHospitalParam } from '../../public/publicUrl';

interface TokenPrintSlipProps {
  hospitalName?: string | null;
  branchName?: string | null;
  doctorName: string;
  departmentName?: string | null;
  sessionLabel?: string | null;
  sessionStartTime?: string | null;
  sessionEndTime?: string | null;
  queueDate: string;
  formattedToken: string;
  patientName?: string | null;
  patientUhid: string;
  isNewPatient?: boolean;
}

export default function TokenPrintSlip({
  hospitalName,
  branchName,
  doctorName,
  departmentName,
  sessionLabel,
  sessionStartTime,
  sessionEndTime,
  queueDate,
  formattedToken,
  patientName,
  patientUhid,
  isNewPatient,
}: TokenPrintSlipProps) {
  const trackPath = withHospitalParam(`/track?uhid=${encodeURIComponent(patientUhid)}`);
  const trackUrl =
    typeof window !== 'undefined'
      ? `${window.location.origin}${trackPath}`
      : trackPath;

  return (
    <div className="space-y-3">
      <div
        className="token-print-area bg-white mx-auto p-4 text-center space-y-2.5"
        style={{
          maxWidth: '300px',
          border: '1px dashed var(--line)',
          borderRadius: 'var(--radius)',
        }}
      >
        <div>
          <div className="font-semibold text-sm">{hospitalName || 'ZAQSA Hospital'}</div>
          {branchName && (
            <div className="text-[11px]" style={{ color: 'var(--muted)' }}>
              {branchName}
            </div>
          )}
        </div>

        <div style={{ borderTop: '1px dashed var(--line)', paddingTop: '10px' }}>
          <div className="text-[11px] uppercase tracking-wider font-semibold" style={{ color: 'var(--muted)' }}>
            OPD Queue Token
          </div>
          <div
            className="font-bold tabular-nums leading-none py-1.5"
            style={{ fontSize: '56px', color: 'var(--green-700)' }}
          >
            {formattedToken}
          </div>
        </div>

        <div className="space-y-0.5 text-xs" style={{ borderTop: '1px dashed var(--line)', paddingTop: '8px' }}>
          <div className="font-semibold text-sm">{doctorName}</div>
          {departmentName && <div style={{ color: 'var(--muted)' }}>{departmentName}</div>}
          <div className="tabular-nums" style={{ color: 'var(--muted)' }}>
            {sessionLabel || 'OPD Session'}
            {sessionStartTime && sessionEndTime
              ? ` · ${formatTimeShort(sessionStartTime)} – ${formatTimeShort(sessionEndTime)}`
              : ''}
          </div>
          <div className="tabular-nums" style={{ color: 'var(--muted)' }}>
            Date: {queueDate}
          </div>
        </div>

        <div className="space-y-0.5 text-xs" style={{ borderTop: '1px dashed var(--line)', paddingTop: '8px' }}>
          {patientName && (
            <div>
              <span style={{ color: 'var(--muted)' }}>Patient: </span>
              <strong>{patientName}</strong>
            </div>
          )}
          <div>
            <span style={{ color: 'var(--muted)' }}>UHID: </span>
            <span className="font-mono font-semibold" style={{ color: 'var(--green-700)' }}>
              {patientUhid}
            </span>
          </div>
          {isNewPatient && (
            <div className="text-[10px]" style={{ color: 'var(--muted)' }}>
              New UHID generated — keep for tracking
            </div>
          )}
        </div>

        <div style={{ borderTop: '1px dashed var(--line)', paddingTop: '8px' }} className="space-y-1">
          <QrCodeSvg value={trackUrl} size={96} label={`Track token for UHID ${patientUhid}`} />
          <div className="text-[10px]" style={{ color: 'var(--muted)' }}>
            Scan QR to track live turn at /track
          </div>
        </div>
      </div>

      <button
        type="button"
        onClick={() => window.print()}
        className="btn ghost w-full no-print"
      >
        <Printer size={15} />
        <span>Print receipt slip</span>
      </button>
    </div>
  );
}
