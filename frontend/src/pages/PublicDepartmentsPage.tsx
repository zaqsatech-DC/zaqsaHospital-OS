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

export default function PublicDepartmentsPage() {
  const { data: catalog, isLoading, refetch } = useQuery<{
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
            <Link to="/">Home</Link> / Departments
          </div>
          <div className="eyebrow">Find Care</div>
          <h1>Departments</h1>
          <p>Explore clinical specialties and the hospital teams delivering care.</p>
        </div>
      </section>

      <div className="page">
        <h2 className="sec-title" style={{ marginTop: 8 }}>
          Specialty departments ({departments.length})
        </h2>

        {isLoading ? (
          <div className="harbor-grid-3" aria-label="Loading departments">
            {[0, 1, 2, 3].map((i) => (
              <div key={i} className="skeleton-mint h-[144px]" />
            ))}
          </div>
        ) : departments.length === 0 ? (
          <div className="empty-mint space-y-3">
            <p className="text-sm" style={{ color: 'var(--muted)' }}>
              No clinical departments available right now.
            </p>
            <button type="button" className="btn ghost" onClick={() => refetch()}>
              Refresh departments
            </button>
          </div>
        ) : (
          <div className="harbor-grid-3">
            {departments.map((d, idx) => {
              const count = doctors.filter((doc) => doc.departmentId === d.id).length;
              return (
                <div key={d.id} className="card">
                  <span className="tag">
                    {String(idx + 1).padStart(2, '0')} · {d.code}
                  </span>
                  <h3>{d.name}</h3>
                  <p className="desc">
                    {d.type} unit · {count} active consultant{count === 1 ? '' : 's'}
                  </p>
                  <Link to={`/doctors?dept=${d.id}`} className="link">
                    View doctors <ArrowRight size={14} strokeWidth={1.75} />
                  </Link>
                </div>
              );
            })}
          </div>
        )}
      </div>
    </PublicShell>
  );
}
