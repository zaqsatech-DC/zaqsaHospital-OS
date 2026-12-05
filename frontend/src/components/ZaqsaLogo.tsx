import React from 'react';

interface ZaqsaMarkProps {
  size?: number;
  className?: string;
}

/** Geometric ZAQSA Z emblem rendered in the Harbor green + ink palette. */
export function ZaqsaMark({ size = 28, className }: ZaqsaMarkProps) {
  const height = Math.round((size * 32) / 36);
  return (
    <svg
      width={size}
      height={height}
      viewBox="0 0 36 32"
      fill="none"
      xmlns="http://www.w3.org/2000/svg"
      aria-hidden="true"
      className={className}
      style={{ display: 'block', flexShrink: 0 }}
    >
      <rect x="0" y="0" width="36" height="8.5" fill="var(--green-700)" />
      <polygon points="0,20.5 22,11.5 36,11.5 14,20.5" fill="var(--ink)" />
      <rect x="0" y="23.5" width="36" height="8.5" fill="var(--green-700)" />
    </svg>
  );
}

interface ZaqsaLogoProps {
  subtitle?: string;
  size?: 'sm' | 'md' | 'lg';
}

/** Full ZAQSA brand lockup: Z emblem + spaced ZAQSA wordmark with green Q. */
export const ZaqsaLogo: React.FC<ZaqsaLogoProps> = ({ subtitle, size = 'md' }) => {
  const markSize = size === 'lg' ? 38 : size === 'sm' ? 24 : 28;
  const wordSize = size === 'lg' ? '22px' : size === 'sm' ? '13px' : '15px';

  return (
    <span className="inline-flex items-center gap-2.5" style={{ flexShrink: 0 }}>
      <ZaqsaMark size={markSize} />
      <span className="inline-flex flex-col leading-none">
        <span
          style={{
            fontSize: wordSize,
            fontWeight: 600,
            letterSpacing: '0.2em',
            color: 'var(--ink)',
            lineHeight: 1.1,
            display: 'inline-block',
          }}
        >
          ZA<span style={{ color: 'var(--green-700)' }}>Q</span>SA
        </span>
        {subtitle && (
          <span className="brand-sub" style={{ marginTop: size === 'lg' ? '4px' : '2px' }}>
            {subtitle}
          </span>
        )}
      </span>
    </span>
  );
};
