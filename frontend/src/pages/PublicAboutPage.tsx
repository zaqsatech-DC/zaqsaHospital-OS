import { Link } from 'react-router-dom';
import PublicShell from '../components/PublicShell';
import { PUBLIC_CONTENT } from '../public/content.js';
import { usePublicDepartments, usePublicHospital, usePublicHref } from '../public/usePublicData';
import { ArrowRight } from 'lucide-react';

export default function PublicAboutPage() {
  const pubHref = usePublicHref();
  const { data: hospitalData, isLoading } = usePublicHospital();
  const { data: departments = [] } = usePublicDepartments();

  const hospital = hospitalData?.hospital;
  const stats = hospitalData?.stats;
  const hospitalName = hospital?.name || 'Hospital Care Portal';
  const queueMode = Boolean(hospital?.queueMode);
  const facilities = Array.isArray(hospital?.facilities) ? hospital.facilities : [];

  return (
    <PublicShell>
      <section className="hero">
        <div className="hero-inner">
          <div className="crumb">
            <Link to={pubHref('/')}>Home</Link> / About Us
          </div>
          <div className="eyebrow">About the Hospital</div>
          <h1>{hospitalName}</h1>
          {hospital?.tagline && <p>{hospital.tagline}</p>}
        </div>
      </section>

      <div className="page">
        <div className="harbor-split items-start">
          <div className="card space-y-4">
            <h2 className="text-[18px] font-medium m-0">Hospital overview</h2>
            <div className="pt-3 border-t" style={{ borderColor: 'var(--line)' }}>
              <div className="font-medium text-[14px]">Clinical care</div>
              <p className="text-[13px] mt-1 mb-0" style={{ color: 'var(--muted)' }}>
                {hospital?.aboutText || PUBLIC_CONTENT.emptyState.noCareOverview}
              </p>
            </div>
            {facilities.length > 0 && (
              <div className="pt-3 border-t" style={{ borderColor: 'var(--line)' }}>
                <div className="font-medium text-[14px] mb-2">Facilities &amp; services</div>
                <div className="flex flex-wrap gap-2">
                  {facilities.map((fac) => (
                    <span key={fac} className="chip mint">
                      {fac}
                    </span>
                  ))}
                </div>
              </div>
            )}
            <div className="pt-3 border-t" style={{ borderColor: 'var(--line)' }}>
              <div className="font-medium text-[14px]">
                {queueMode ? 'Online OPD token queue' : 'Online outpatient booking'}
              </div>
              <p className="text-[13px] mt-1 mb-0" style={{ color: 'var(--muted)' }}>
                {queueMode
                  ? PUBLIC_CONTENT.bookingOverview.queue
                  : PUBLIC_CONTENT.bookingOverview.slots}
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
                  {hospital?.establishedYear ? (
                    <li>
                      Established <b style={{ color: 'var(--ink)' }}>{hospital.establishedYear}</b>
                    </li>
                  ) : null}
                  {stats?.branchCount ? (
                    <li>
                      <b style={{ color: 'var(--ink)' }}>{stats.branchCount}</b> active campus(es)
                    </li>
                  ) : null}
                  {stats?.totalBeds ? (
                    <li>
                      <b style={{ color: 'var(--ink)' }}>{stats.totalBeds}</b> configured beds
                    </li>
                  ) : null}
                  {stats?.departmentCount ? (
                    <li>
                      <b style={{ color: 'var(--ink)' }}>{stats.departmentCount}</b> active clinical units
                    </li>
                  ) : null}
                  {stats?.doctorCount ? (
                    <li>
                      <b style={{ color: 'var(--ink)' }}>{stats.doctorCount}</b> active doctors
                    </li>
                  ) : null}
                </ul>
              )}
            </div>
            <div className="pt-2">
              <Link to={pubHref(queueMode ? '/token' : '/doctors')} className="btn w-full">
                <span>{queueMode ? 'Get a token' : 'Find a doctor & book'}</span>
                <ArrowRight size={15} strokeWidth={1.75} />
              </Link>
            </div>
          </aside>
        </div>

        <h2 className="sec-title">Clinical units ({departments.length})</h2>
        <div className="harbor-grid-3">
          {departments.map((d) => (
            <div key={d.id} className="card">
              <span className="tag">{d.type}</span>
              <h3>{d.name}</h3>
              <p className="desc">{d.summary || `Unit code: ${d.code}`}</p>
              <Link to={pubHref(`/departments/${d.id}`)} className="link">
                View specialty <ArrowRight size={14} strokeWidth={1.75} />
              </Link>
            </div>
          ))}
        </div>
      </div>
    </PublicShell>
  );
}
