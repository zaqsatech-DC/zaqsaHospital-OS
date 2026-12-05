import { Link } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { publicApi } from '../lib/api';
import PublicShell from '../components/PublicShell';
import { ArrowRight } from 'lucide-react';

interface CatalogDept {
  id: number;
  name: string;
  code: string;
  type: string;
}

interface CatalogDoctor {
  id: number;
  fullName: string;
  departmentId: number;
}

export default function PublicAboutPage() {
  const { data: catalog, isLoading } = useQuery<{
    departments: CatalogDept[];
    doctors: CatalogDoctor[];
  }>({
    queryKey: ['public-catalog'],
    queryFn: () => publicApi.getCatalog(1, 1),
  });

  const departments = catalog?.departments ?? [];
  const doctors = catalog?.doctors ?? [];

  return (
    <PublicShell>
      <section className="hero">
        <div className="hero-inner">
          <div className="crumb">
            <Link to="/">Home</Link> / About Us
          </div>
          <div className="eyebrow">Our Hospital</div>
          <h1>About ZAQSA Hospital</h1>
          <p>Bringing outpatient consultations, inpatient wards, emergency care and online scheduling together.</p>
        </div>
      </section>

      <div className="page">
        <div className="harbor-split items-start">
          <div className="card space-y-4">
            <h2 className="text-[18px] font-medium m-0">Hospital care &amp; access</h2>
            <div className="pt-3 border-t" style={{ borderColor: 'var(--line)' }}>
              <div className="font-medium text-[14px]">Integrated clinical services</div>
              <p className="text-[13px] mt-1 mb-0" style={{ color: 'var(--muted)' }}>
                ZAQSA Hospital coordinates outpatient clinics, emergency triage, inpatient wards, diagnostic labs, radiology and billing under one hospital system.
              </p>
            </div>
            <div className="pt-3 border-t" style={{ borderColor: 'var(--line)' }}>
              <div className="font-medium text-[14px]">Online patient booking</div>
              <p className="text-[13px] mt-1 mb-0" style={{ color: 'var(--muted)' }}>
                New patients can register for a Hospital UHID and reserve an open outpatient slot online; returning patients can book directly with their existing UHID.
              </p>
            </div>
          </div>

          <aside className="panel-mint space-y-3">
            <h2 className="text-[18px] font-medium m-0">Hospital summary</h2>
            <div className="text-[13px]" style={{ color: 'var(--muted)' }}>
              {isLoading ? (
                <div className="space-y-2">
                  <div className="skeleton-mint h-4 w-3/4" style={{ background: '#ffffff' }} />
                  <div className="skeleton-mint h-4 w-1/2" style={{ background: '#ffffff' }} />
                </div>
              ) : (
                <ul className="space-y-1.5 m-0 p-0 list-none">
                  <li>
                    <b style={{ color: 'var(--ink)' }}>{departments.length}</b> active clinical units
                  </li>
                  <li>
                    <b style={{ color: 'var(--ink)' }}>{doctors.length}</b> registered consultant doctor(s)
                  </li>
                </ul>
              )}
            </div>
            <div className="pt-2">
              <Link to="/book" className="btn w-full">
                <span>Book an appointment</span>
                <ArrowRight size={15} strokeWidth={1.75} />
              </Link>
            </div>
          </aside>
        </div>

        <h2 className="sec-title">Clinical units at a glance</h2>
        {isLoading ? (
          <div className="harbor-grid-3">
            {[0, 1, 2].map((i) => (
              <div key={i} className="skeleton-mint h-[132px]" />
            ))}
          </div>
        ) : (
          <div className="harbor-grid-3">
            {departments.map((d) => (
              <div key={d.id} className="card">
                <span className="tag">{d.type}</span>
                <h3>{d.name}</h3>
                <p className="desc">Unit code: {d.code}</p>
                <Link to={`/doctors?dept=${d.id}`} className="link">
                  View doctors <ArrowRight size={14} strokeWidth={1.75} />
                </Link>
              </div>
            ))}
          </div>
        )}
      </div>
    </PublicShell>
  );
}
