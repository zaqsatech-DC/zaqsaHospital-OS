import { Link } from 'react-router-dom';
import PublicShell from '../components/PublicShell';
import { usePublicHospital, usePublicHref } from '../public/usePublicData';
import { ArrowRight, Building2, Mail, MapPin, Phone } from 'lucide-react';

export default function PublicLocationsPage() {
  const pubHref = usePublicHref();
  const { data: hospitalData, isLoading, refetch } = usePublicHospital();
  const hospitalName = hospitalData?.hospital?.name || 'Hospital Care Portal';
  const branches = hospitalData?.branches ?? [];

  return (
    <PublicShell>
      <section className="hero">
        <div className="hero-inner">
          <div className="crumb">
            <Link to={pubHref('/')}>Home</Link> / Locations
          </div>
          <div className="eyebrow">Hospital Campuses</div>
          <h1>Our Locations</h1>
          <p>Active branches and campuses of {hospitalName}.</p>
        </div>
      </section>

      <div className="page">
        {isLoading ? (
          <div className="harbor-grid-3">
            {[0, 1].map((i) => (
              <div key={i} className="skeleton-mint h-[220px]" />
            ))}
          </div>
        ) : branches.length === 0 ? (
          <div className="empty-mint space-y-3">
            <p className="text-sm m-0" style={{ color: 'var(--muted)' }}>
              No active branch locations found right now.
            </p>
            <button type="button" className="btn ghost" onClick={() => refetch()}>
              Refresh locations
            </button>
          </div>
        ) : (
          <div className="harbor-grid-3">
            {branches.map((branch) => (
              <div key={branch.id} className="card flex flex-col justify-between gap-4">
                <div className="space-y-3">
                  {branch.imageUrl ? (
                    <img
                      src={branch.imageUrl}
                      alt={branch.name}
                      className="w-full h-40 object-cover rounded-lg border"
                      style={{ borderColor: 'var(--line)' }}
                    />
                  ) : (
                    <div
                      className="h-28 rounded-lg flex flex-col items-center justify-center text-center"
                      style={{
                        background: 'linear-gradient(135deg, #fdeef2 0%, #f5f3f4 100%)',
                        border: '1px dashed var(--line)',
                      }}
                    >
                      <Building2 size={24} style={{ color: 'var(--green-700)' }} />
                    </div>
                  )}

                  <div>
                    <div className="flex flex-wrap items-center gap-1.5">
                      <span className="tag">{branch.code}</span>
                      {branch.area && (
                        <span className="text-[11px] font-medium" style={{ color: 'var(--muted)' }}>
                          {branch.area}
                        </span>
                      )}
                    </div>
                    <h2 className="text-[17px] font-semibold mt-2 mb-1">{branch.name}</h2>
                    {branch.bedCapacity ? (
                      <div className="text-xs font-medium" style={{ color: 'var(--green-700)' }}>
                        {branch.bedCapacity} beds
                      </div>
                    ) : null}
                  </div>

                  <div className="space-y-1.5 text-xs" style={{ color: 'var(--muted)' }}>
                    {(branch.address || branch.city || branch.state || branch.pincode) && (
                      <div className="flex items-start gap-2">
                        <MapPin size={14} className="shrink-0 mt-0.5" style={{ color: 'var(--green-700)' }} />
                        <span>
                          {[branch.address, branch.city, branch.state, branch.pincode].filter(Boolean).join(', ')}
                        </span>
                      </div>
                    )}
                    {branch.phone && (
                      <div className="flex items-center gap-2">
                        <Phone size={14} className="shrink-0" style={{ color: 'var(--green-700)' }} />
                        <a href={`tel:${branch.phone}`} className="no-underline hover:underline" style={{ color: 'var(--ink)' }}>
                          {branch.phone}
                        </a>
                      </div>
                    )}
                    {branch.email && (
                      <div className="flex items-center gap-2">
                        <Mail size={14} className="shrink-0" style={{ color: 'var(--green-700)' }} />
                        <a href={`mailto:${branch.email}`} className="no-underline hover:underline break-all" style={{ color: 'var(--muted)' }}>
                          {branch.email}
                        </a>
                      </div>
                    )}
                  </div>
                </div>

                <Link to={pubHref(`/doctors?branchId=${branch.id}`)} className="link">
                  Find doctors at this branch <ArrowRight size={14} />
                </Link>
              </div>
            ))}
          </div>
        )}
      </div>
    </PublicShell>
  );
}
