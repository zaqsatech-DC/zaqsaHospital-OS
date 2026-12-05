import { Link } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { publicApi } from '../lib/api';
import PublicShell from '../components/PublicShell';
import { ArrowRight, ArrowUpRight } from 'lucide-react';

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

export default function PublicHomePage() {
  const { data: catalog, isLoading, refetch } = useQuery<{
    departments: CatalogDept[];
    doctors: CatalogDoctor[];
  }>({
    queryKey: ['public-catalog'],
    queryFn: () => publicApi.getCatalog(1, 1),
  });

  const departments = catalog?.departments ?? [];
  const doctors = catalog?.doctors ?? [];

  const deptById = new Map(departments.map((d) => [d.id, d]));

  return (
    <PublicShell>
      {/* Dark Green Harbor Hero */}
      <section className="public-hero">
        <div className="public-hero-inner">
          <div>
            <div className="eyebrow">Welcome to ZAQSA Hospital</div>
            <h1>Public healthcare, close to home.</h1>
            <p>
              Find a consultant specialist, explore hospital departments or book your outpatient appointment online.
            </p>
            <div className="flex flex-wrap gap-3 mt-6">
              <Link to="/book" className="btn yellow">
                <span>Book an appointment</span>
                <ArrowUpRight size={15} strokeWidth={2} />
              </Link>
              <Link to="/departments" className="btn white">
                <span>Find a department</span>
                <ArrowRight size={15} strokeWidth={1.75} />
              </Link>
            </div>
          </div>

          <div className="public-hero-card">
            <div className="eyebrow">01 / Live Directory</div>
            <h2>Hospital care at a glance</h2>
            <p className="text-[13px] mb-5" style={{ color: 'rgba(255, 255, 255, 0.8)' }}>
              {isLoading
                ? 'Loading active departments and specialists…'
                : `${departments.length} active department(s) and ${doctors.length} consultant doctor(s) open for online booking.`}
            </p>
            <Link to="/doctors" className="btn white">
              <span>Browse our doctors</span>
              <ArrowRight size={15} strokeWidth={1.75} />
            </Link>
          </div>
        </div>
      </section>

      <div className="page">
        {/* Quick Navigation Grid */}
        <h2 className="sec-title" style={{ marginTop: 8 }}>
          How can we help you find care?
        </h2>
        <div className="harbor-grid-3">
          <div className="card">
            <span className="tag">01 / Appointments</span>
            <h3>Book an appointment</h3>
            <p className="desc">Choose a department, doctor and open outpatient time slot online.</p>
            <Link to="/book" className="link">
              Start booking <ArrowRight size={14} strokeWidth={1.75} />
            </Link>
          </div>

          <div className="card">
            <span className="tag">02 / Specialists</span>
            <h3>Find a doctor</h3>
            <p className="desc">Browse hospital doctors and inspect live outpatient slot schedules.</p>
            <Link to="/doctors" className="link">
              Meet the doctors <ArrowRight size={14} strokeWidth={1.75} />
            </Link>
          </div>

          <div className="card">
            <span className="tag">03 / Hospital Info</span>
            <h3>Hospital overview</h3>
            <p className="desc">See hospital departments, inpatient wards and patient registration options.</p>
            <Link to="/about" className="link">
              About the hospital <ArrowRight size={14} strokeWidth={1.75} />
            </Link>
          </div>
        </div>

        {/* Live Departments */}
        <div className="flex items-baseline justify-between gap-4 mt-8 mb-3">
          <h2 className="sec-title" style={{ margin: 0 }}>
            Explore our departments
          </h2>
          <Link to="/departments" className="link">
            All departments <ArrowRight size={14} strokeWidth={1.75} />
          </Link>
        </div>

        {isLoading ? (
          <div className="harbor-grid-3" aria-label="Loading departments">
            {[0, 1, 2].map((i) => (
              <div key={i} className="skeleton-mint h-[144px]" />
            ))}
          </div>
        ) : departments.length === 0 ? (
          <div className="empty-mint space-y-3">
            <p className="text-sm" style={{ color: 'var(--muted)' }}>
              No active departments found right now.
            </p>
            <button type="button" className="btn ghost" onClick={() => refetch()}>
              Refresh catalog
            </button>
          </div>
        ) : (
          <div className="harbor-grid-3">
            {departments.slice(0, 6).map((dept) => {
              const docCount = doctors.filter((doc) => doc.departmentId === dept.id).length;
              return (
                <div key={dept.id} className="card">
                  <span className="tag">{dept.type} · {dept.code}</span>
                  <h3>{dept.name}</h3>
                  <p className="desc">
                    {docCount > 0
                      ? `${docCount} active doctor(s) available for consultation.`
                      : `${dept.type} unit active in ZAQSA Hospital.`}
                  </p>
                  <Link to={`/doctors?dept=${dept.id}`} className="link">
                    Explore {dept.code} <ArrowRight size={14} strokeWidth={1.75} />
                  </Link>
                </div>
              );
            })}
          </div>
        )}

        {/* Live Doctors */}
        <div className="flex items-baseline justify-between gap-4 mt-8 mb-3">
          <h2 className="sec-title" style={{ margin: 0 }}>
            Our doctors
          </h2>
          <Link to="/doctors" className="link">
            View specialist directory <ArrowRight size={14} strokeWidth={1.75} />
          </Link>
        </div>

        {isLoading ? (
          <div className="harbor-grid-3" aria-label="Loading doctors">
            {[0, 1, 2].map((i) => (
              <div key={i} className="skeleton-mint h-[138px]" />
            ))}
          </div>
        ) : doctors.length === 0 ? (
          <div className="empty-mint space-y-3">
            <p className="text-sm" style={{ color: 'var(--muted)' }}>
              No consultant doctors available right now.
            </p>
            <button type="button" className="btn ghost" onClick={() => refetch()}>
              Refresh doctors
            </button>
          </div>
        ) : (
          <div className="harbor-grid-3">
            {doctors.slice(0, 6).map((doc) => {
              const dept = deptById.get(doc.departmentId);
              return (
                <div key={doc.id} className="card">
                  <span className="tag">{dept?.name ?? `Department #${doc.departmentId}`}</span>
                  <h3>{doc.fullName}</h3>
                  <p className="desc">
                    {dept ? `${dept.type} · ${dept.code}` : 'Consultant Physician'}
                  </p>
                  <Link to={`/doctors/${doc.id}`} className="link">
                    View profile &amp; slots <ArrowRight size={14} strokeWidth={1.75} />
                  </Link>
                </div>
              );
            })}
          </div>
        )}

        {/* Bottom Dark CTA Band */}
        <div className="panel-dark mt-10 flex flex-wrap items-center justify-between gap-4">
          <div>
            <h2 className="text-[20px] font-medium text-white m-0">Planning a hospital visit?</h2>
            <p className="text-[14px] mt-1 mb-0" style={{ color: 'rgba(255, 255, 255, 0.8)' }}>
              Register as a new patient or book directly using your UHID before you arrive.
            </p>
          </div>
          <Link to="/book" className="btn white">
            <span>Book appointment</span>
            <ArrowRight size={15} strokeWidth={1.75} />
          </Link>
        </div>
      </div>
    </PublicShell>
  );
}
