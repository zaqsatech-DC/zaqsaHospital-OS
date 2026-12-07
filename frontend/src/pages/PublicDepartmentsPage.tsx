import { Link, useParams } from 'react-router-dom';
import PublicShell from '../components/PublicShell';
import { usePublicDepartments, usePublicDoctors, usePublicHospital, usePublicHref } from '../public/usePublicData';
import { renderDepartmentIcon } from '../public/publicUrl';
import { ArrowRight, ChevronRight } from 'lucide-react';

export default function PublicDepartmentsPage() {
  const { id } = useParams<{ id?: string }>();
  const pubHref = usePublicHref();
  const { data: hospitalData } = usePublicHospital();
  const { data: departments = [], isLoading: loadingDepts, refetch } = usePublicDepartments();
  const { data: doctors = [], isLoading: loadingDocs } = usePublicDoctors();
  const queueMode = Boolean(hospitalData?.hospital?.queueMode);

  // ── Single Specialty Detail (/departments/:id) ──
  if (id) {
    const dept = departments.find((d) => String(d.id) === id);
    const deptDoctors = doctors.filter((doc) => String(doc.departmentId) === id);

    return (
      <PublicShell>
        <section className="hero">
          <div className="hero-inner">
            <div className="crumb">
              <Link to={pubHref('/')}>Home</Link> / <Link to={pubHref('/departments')}>Specialties</Link> /{' '}
              {dept ? dept.name : `Specialty #${id}`}
            </div>
            <div className="eyebrow">{dept ? `${dept.type} · ${dept.code}` : 'Clinical Specialty'}</div>
            <h1>{dept ? dept.name : `Department #${id}`}</h1>
            <p>
              {dept?.summary ||
                (dept
                  ? `${dept.branchName ? `${dept.branchName} · ` : ''}${deptDoctors.length} active specialist(s) available for consultation.`
                  : (queueMode ? 'Specialty team and live OPD token options.' : 'Specialty team and outpatient booking options.'))}
            </p>
          </div>
        </section>

        <div className="page space-y-6">
          {dept?.description && (
            <div className="card text-sm leading-relaxed" style={{ color: 'var(--muted)' }}>
              {dept.description}
            </div>
          )}

          {loadingDepts ? (
            <div className="skeleton-mint h-[180px]" />
          ) : !dept ? (
            <div className="empty-mint space-y-3">
              <p className="text-sm m-0" style={{ color: 'var(--muted)' }}>
                Specialty #{id} was not found in the active clinical units.
              </p>
              <Link to={pubHref('/departments')} className="btn ghost">
                All specialties
              </Link>
            </div>
          ) : (
            <>
              <div className="flex flex-wrap items-center justify-between gap-4">
                <h2 className="sec-title m-0">
                  Doctors in {dept.name} ({deptDoctors.length})
                </h2>
                <Link to={pubHref('/departments')} className="link">
                  View all specialties <ArrowRight size={14} />
                </Link>
              </div>

              {loadingDocs ? (
                <div className="pub-doc-grid">
                  {[0, 1].map((i) => (
                    <div key={i} className="skeleton-mint h-[240px] rounded-xl" />
                  ))}
                </div>
              ) : deptDoctors.length === 0 ? (
                <div className="empty-mint space-y-3">
                  <p className="text-sm m-0" style={{ color: 'var(--muted)' }}>
                    No doctors are currently listed under {dept.name}.
                  </p>
                  <Link to={pubHref('/doctors')} className="btn ghost">
                    Browse all doctors
                  </Link>
                </div>
              ) : (
                <div className="pub-doc-grid">
                  {deptDoctors.map((doc) => (
                    <div key={doc.id} className="card flex flex-col justify-between gap-4">
                      <div className="flex items-start gap-3">
                        {doc.photoUrl && (
                          <img
                            src={doc.photoUrl}
                            alt={doc.fullName}
                            className="w-14 h-14 rounded-full object-cover shrink-0 border"
                            style={{ borderColor: 'var(--line)' }}
                          />
                        )}
                        <div>
                          <span className="tag">{dept.code}</span>
                          <h3 className="mt-2">{doc.fullName}</h3>
                          <p className="desc">
                            {doc.specialization || doc.designation || dept.name}
                            {doc.qualification ? ` · ${doc.qualification}` : ''}
                            {doc.experienceYears ? ` · ${doc.experienceYears} yrs exp` : ''}
                          </p>
                        </div>
                      </div>
                      <div className="flex items-center justify-between gap-2">
                        <Link
                          to={pubHref(queueMode ? `/token?doctorId=${doc.id}` : `/doctors/${doc.id}`)}
                          className="pub-btn-pill-outline"
                        >
                          {queueMode ? 'Get a token' : 'Book Now'}
                        </Link>
                        <Link to={pubHref(`/doctors/${doc.id}`)} className="link">
                          {queueMode ? 'Timings' : 'Slots'} <ArrowRight size={14} />
                        </Link>
                      </div>
                    </div>
                  ))}
                </div>
              )}
            </>
          )}
        </div>
      </PublicShell>
    );
  }

  // ── Specialties Directory (/departments) ──
  return (
    <PublicShell>
      <section className="hero">
        <div className="hero-inner">
          <div className="crumb">
            <Link to={pubHref('/')}>Home</Link> / Specialties
          </div>
          <div className="eyebrow">Clinical Units</div>
          <h1>Our Specialties</h1>
          <p>Explore active clinical departments and connect directly with specialists.</p>
        </div>
      </section>

      <div className="page">
        <div className="flex flex-wrap items-baseline justify-between gap-4 mb-5">
          <h2 className="sec-title m-0">Active departments ({departments.length})</h2>
          <Link to={pubHref('/doctors')} className="link">
            Browse all doctors <ArrowRight size={14} />
          </Link>
        </div>

        {loadingDepts ? (
          <div className="pub-spec-grid" aria-label="Loading departments">
            {[0, 1, 2, 3, 4, 5].map((i) => (
              <div key={i} className="skeleton-mint h-[78px] rounded-xl" />
            ))}
          </div>
        ) : departments.length === 0 ? (
          <div className="empty-mint space-y-3">
            <p className="text-sm m-0" style={{ color: 'var(--muted)' }}>
              No clinical departments available right now.
            </p>
            <button type="button" className="btn ghost" onClick={() => refetch()}>
              Refresh departments
            </button>
          </div>
        ) : (
          <div className="pub-spec-grid">
            {departments.map((d) => {
              const count = d.doctorCount ?? doctors.filter((doc) => doc.departmentId === d.id).length;
              return (
                <Link key={d.id} to={pubHref(`/departments/${d.id}`)} className="pub-spec-card">
                  <div className="flex items-center gap-3.5 min-w-0">
                    <span className="pub-pink-pill-ico">
                      {renderDepartmentIcon(d.iconKey, 17)}
                    </span>
                    <div className="min-w-0">
                      <div className="font-semibold text-[15px] truncate">{d.name}</div>
                      <div className="text-xs mt-0.5 truncate" style={{ color: 'var(--muted)' }}>
                        {d.summary || `${d.type} · ${d.code} · ${count} doctor${count === 1 ? '' : 's'}`}
                      </div>
                    </div>
                  </div>
                  <ChevronRight size={17} style={{ color: 'var(--muted)', flexShrink: 0 }} />
                </Link>
              );
            })}
          </div>
        )}
      </div>
    </PublicShell>
  );
}
