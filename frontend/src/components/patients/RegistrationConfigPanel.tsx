import React, { useEffect, useState } from 'react';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { patientApi } from '../../lib/api';
import { Settings } from 'lucide-react';
import type { AddressMode, AgeUnit, RegistrationConfig } from './types';

interface Props {
  config?: RegistrationConfig;
  canWrite: boolean;
  onSaved: (msg: string) => void;
}

export function RegistrationConfigPanel({ config, canWrite, onSaved }: Props) {
  const qc = useQueryClient();
  const [allowEstimatedAge, setAllowEstimatedAge] = useState(config?.allowEstimatedAge ?? true);
  const [defaultAgeUnit, setDefaultAgeUnit] = useState<AgeUnit>(config?.defaultAgeUnit ?? 'YEARS');
  const [addressMode, setAddressMode] = useState<AddressMode>(config?.addressMode ?? 'OPTIONAL');
  const [defaultCountry, setDefaultCountry] = useState(config?.defaultCountry ?? 'India');
  const [langsText, setLangsText] = useState(
    (config?.supportedLanguages ?? ['English', 'Hindi', 'Marathi', 'Tamil', 'Telugu', 'Bengali', 'Urdu']).join(', '),
  );
  const [defaultLanguage, setDefaultLanguage] = useState(config?.defaultLanguage ?? 'English');
  const [requirePhotoConsent, setRequirePhotoConsent] = useState(config?.requirePhotoConsent ?? true);
  const [err, setErr] = useState('');

  useEffect(() => {
    if (!config) return;
    setAllowEstimatedAge(config.allowEstimatedAge);
    setDefaultAgeUnit(config.defaultAgeUnit);
    setAddressMode(config.addressMode);
    setDefaultCountry(config.defaultCountry);
    setLangsText(config.supportedLanguages.join(', '));
    setDefaultLanguage(config.defaultLanguage);
    setRequirePhotoConsent(config.requirePhotoConsent);
  }, [config]);

  const saveMut = useMutation({
    mutationFn: (e: React.FormEvent) => {
      e.preventDefault();
      const supportedLanguages = langsText
        .split(',')
        .map((s) => s.trim())
        .filter(Boolean);
      return patientApi.updateConfig({
        allowEstimatedAge,
        defaultAgeUnit,
        addressMode,
        defaultCountry: defaultCountry.trim() || 'India',
        supportedLanguages,
        defaultLanguage: defaultLanguage.trim() || supportedLanguages[0] || 'English',
        requirePhotoConsent,
      });
    },
    onSuccess: () => {
      setErr('');
      qc.invalidateQueries({ queryKey: ['patient-reg-config'] });
      onSaved('Saved configurable patient registration policy.');
    },
    onError: () => setErr('Failed to update registration configuration.'),
  });

  return (
    <form className="card space-y-5" onSubmit={saveMut.mutate}>
      <div className="flex items-center justify-between gap-2 pb-3" style={{ borderBottom: '1px solid var(--line)' }}>
        <h2 className="text-[17px] font-medium m-0 flex items-center gap-2">
          <Settings size={16} strokeWidth={1.75} style={{ color: 'var(--green-700)' }} />
          Configurable registration rules
        </h2>
        <span className="tag">Tenant Policy</span>
      </div>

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

      <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
        <div className="panel-mint space-y-3">
          <div className="text-xs font-semibold uppercase tracking-wider" style={{ color: 'var(--green-700)' }}>
            DOB / Estimated Age &amp; Photo Consent
          </div>
          <label className="flex items-center gap-2 text-sm cursor-pointer">
            <input
              type="checkbox"
              checked={allowEstimatedAge}
              onChange={(e) => setAllowEstimatedAge(e.target.checked)}
              disabled={!canWrite}
            />
            Allow estimated age when exact DOB is unavailable
          </label>
          <div className="field">
            <label htmlFor="cfg-age-unit">Default Estimated Age Unit</label>
            <select
              id="cfg-age-unit"
              value={defaultAgeUnit}
              onChange={(e) => setDefaultAgeUnit(e.target.value as AgeUnit)}
              disabled={!canWrite}
            >
              {(['YEARS', 'MONTHS', 'WEEKS', 'DAYS'] as AgeUnit[]).map((u) => (
                <option key={u} value={u}>
                  {u}
                </option>
              ))}
            </select>
          </div>
          <label className="flex items-center gap-2 text-sm cursor-pointer pt-1">
            <input
              type="checkbox"
              checked={requirePhotoConsent}
              onChange={(e) => setRequirePhotoConsent(e.target.checked)}
              disabled={!canWrite}
            />
            Require active PATIENT_PHOTO consent before uploading photograph
          </label>
        </div>

        <div className="panel-mint space-y-3">
          <div className="text-xs font-semibold uppercase tracking-wider" style={{ color: 'var(--green-700)' }}>
            Address &amp; Preferred Language
          </div>
          <div className="field">
            <label htmlFor="cfg-addr-mode">Address Requirement Mode</label>
            <select
              id="cfg-addr-mode"
              value={addressMode}
              onChange={(e) => setAddressMode(e.target.value as AddressMode)}
              disabled={!canWrite}
            >
              <option value="OPTIONAL">Optional (all address fields optional)</option>
              <option value="CITY_ONLY">City required (street optional)</option>
              <option value="REQUIRED">Required (Address line 1 &amp; city required)</option>
            </select>
          </div>
          <div className="grid grid-cols-2 gap-3">
            <div className="field">
              <label htmlFor="cfg-country">Default Country</label>
              <input
                id="cfg-country"
                value={defaultCountry}
                onChange={(e) => setDefaultCountry(e.target.value)}
                disabled={!canWrite}
              />
            </div>
            <div className="field">
              <label htmlFor="cfg-def-lang">Default Language</label>
              <input
                id="cfg-def-lang"
                value={defaultLanguage}
                onChange={(e) => setDefaultLanguage(e.target.value)}
                disabled={!canWrite}
              />
            </div>
          </div>
        </div>
      </div>

      <div className="field">
        <label htmlFor="cfg-langs">Supported Preferred Languages (comma-separated)</label>
        <input
          id="cfg-langs"
          value={langsText}
          onChange={(e) => setLangsText(e.target.value)}
          disabled={!canWrite}
        />
      </div>

      {canWrite && (
        <div className="flex justify-end">
          <button type="submit" className="btn" disabled={saveMut.isPending}>
            {saveMut.isPending ? 'Saving…' : 'Save configuration'}
          </button>
        </div>
      )}
    </form>
  );
}
