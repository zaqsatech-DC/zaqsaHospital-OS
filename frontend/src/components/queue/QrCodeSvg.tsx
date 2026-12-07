import { useEffect, useState } from 'react';
import QRCode from 'qrcode';

interface Props {
  value: string;
  size?: number;
  label?: string;
}

export default function QrCodeSvg({ value, size = 112, label = 'QR code to track live token' }: Props) {
  const [dataUrl, setDataUrl] = useState<string>('');

  useEffect(() => {
    let cancelled = false;
    if (!value) {
      setDataUrl('');
      return;
    }
    QRCode.toDataURL(value, {
      width: Math.max(size * 2, 220),
      margin: 1,
      errorCorrectionLevel: 'M',
      color: { dark: '#1a1618', light: '#ffffff' },
    })
      .then((url) => {
        if (!cancelled) setDataUrl(url);
      })
      .catch(() => {
        if (!cancelled) setDataUrl('');
      });
    return () => {
      cancelled = true;
    };
  }, [value, size]);

  if (!dataUrl) {
    return (
      <div
        className="inline-flex items-center justify-center text-[10px] rounded"
        style={{ width: size, height: size, border: '1px solid var(--line)', color: 'var(--muted)' }}
      >
        QR
      </div>
    );
  }

  return (
    <img
      src={dataUrl}
      alt={label}
      width={size}
      height={size}
      style={{ width: size, height: size, display: 'block', margin: '0 auto', borderRadius: 4 }}
    />
  );
}
