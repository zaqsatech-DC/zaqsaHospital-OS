import { useMemo, useState } from 'react';
import { Link, useParams, useSearchParams } from 'react-router-dom';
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

interface PublicSlot {
  id: number;
  doctorId: number;
  departmentId: number;
  slotDate: string;
  startTime: string;
  endTime: string;
  availableCapacity: number;
  maxCapacity: number;
  slotType: string;
}

function localToday(): string {
  const d = new Date();
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
}

export default function PublicDoctorsPage() {
  const { id } = useParams<{ id?: string }>();
  const [searchParams] = useSearchParams();
  const initialDept = searchParams.get('dept') ?? '';

  const [query, setQuery] = useState('');
  const [deptFilter, setDeptFilter] = useState(initialDept);
  const today = localToday();
  const [date, setDate] = useState(today);

  const { data: catalog, isLoading: loadingCatalog, refetch: refetchCatalog } = useQuery<{
    departments: CatalogDept[];
    doctors: CatalogDoctor[];
  }>({
    queryKey: ['public-catalog'],
    queryFn: () => publicApi.getCatalog(1, 1),
  });

  const departments = catalog?.departments ?? [];
  const doctors = catalog?.doctors ?? [];
  const deptById = useMemo(() => new Map(departments.map((d) => [d.id, d])), [departments]);

  const selectedDoctor = id ? doctors.find((d) => String(d.id) === id) : undefined;
  const selectedDept = selectedDoctor ? deptById.get(selectedDoctor.departmentId) : undefined;

  const { data: docSlots = [], isLoading: loadingSlots, refetch: refetchSlots } = useQuery<PublicSlot[]>({
    queryKey: ['public-doc-slots', id, date],
    queryFn: () => publicApi.getSlots(Number(id), date, 1),
    enabled: Boolean(id && Number(id) > 0 && date),
  });

  // ── Doctor Detail Profile + Live Schedule (/doctors/:id) ──
  if (id) {
    return (
      <PublicShell>
        <section className="hero">
          <div className="hero-inner">
            <div className="crumb">
              <Link to="/">Home</Link> / <Link to="/doctors">Doctors</Link> /{' '}
              {selectedDoctor ? selectedDoctor.fullName : `Doctor #${id}`}
            </div>
            <div className="eyebrow">
              {selectedDept ? `${selectedDept.name} · ${selectedDept.code}` : 'Specialist Profile'}
            </div>
            <h1>{selectedDoctor ? selectedDoctor.fullName : `Doctor #${id}`}</h1>
            <p>
              {selectedDept
                ? `${selectedDept.name} (${selectedDept.type}) · Live outpatient schedule and booking.`
                : 'Consultant specialist profile and open appointment slots.'}
            </p>
          </div>
        </section>

        <div className="page">
          {loadingCatalog ? (
            <div className="harbor-split">
              <div className="skeleton-mint h-[220px]" />
              <div className="skeleton-mint h-[180px]" />
            </div>
          ) : !selectedDoctor ? (
            <div className="empty-mint space-y-3">
              <p className="text-sm" style={{ color: 'var(--muted)' }}>
                Doctor #{id} was not found in the active public catalog.
              </p>
              <Link to="/doctors" className="btn ghost">
                Back to all doctors
              </Link>
            </div>
          ) : (
            <div className="harbor-split items-start">
              <div className="space-y-6">
                <div className="card space-y-4">
                  <h2 className="text-[18px] font-medium m-0">Department &amp; clinical unit</h2>
                  <div className="pt-3 border-t" style={{ borderColor: 'var(--line)' }}>
                    <div className="text-xs font-medium uppercase tracking-wider" style={{ color: 'var(--muted)' }}>
                      Department
                    </div>
                    <div className="mt-1 font-medium">
                      {selectedDept?.name ?? `Department #${selectedDoctor.departmentId}`}
                      {selectedDept?.code ? ` (${selectedDept.code})` : ''}
                    </div>
                  </div>
                  <div className="pt-3 border-t" style={{ borderColor: 'var(--line)' }}>
                    <div className="text-xs font-medium uppercase tracking-wider" style={{ color: 'var(--muted)' }}>
                      Consultation type
                    </div>
                    <div className="mt-1" style={{ color: 'var(--muted)' }}>
                      {selectedDept?.type ?? 'OPD'} Outpatient Consultation · Slot-based booking
                    </div>
                  </div>
                </div>

                <div>
                  <div className="flex flex-wrap items-end justify-between gap-4 mb-3">
                    <div>
                      <h2 className="sec-title" style={{ margin: 0 }}>
                        Outpatient schedule
                      </h2>
                      <p className="text-[13px] m-0 mt-1" style={{ color: 'var(--muted)' }}>
                        Live available slots from ZAQSA Appointment Service.
                      </p>
                    </div>
                    <div className="field w-full sm:w-auto">
                      <label htmlFor="doc-schedule-date">Check date</label>
                      <input
                        id="doc-schedule-date"
                        type="date"
                        min={today}
                        value={date}
                        onChange={(e) => setDate(e.target.value)}
                      />
                    </div>
                  </div>

                  {loadingSlots ? (
                    <div className="space-y-2" aria-label="Loading schedule">
                      <div className="skeleton-mint h-[48px]" />
                      <div className="skeleton-mint h-[48px]" />
                    </div>
                  ) : docSlots.length === 0 ? (
                    <div className="empty-mint space-y-3">
                      <p className="text-sm" style={{ color: 'var(--muted)' }}>
                        No open outpatient slots available for {selectedDoctor.fullName} on {date}.
                      </p>
                      <div className="flex flex-wrap justify-center gap-2">
                        {date !== today && (
                          <button type="button" className="btn ghost" onClick={() => setDate(today)}>
                            Jump to today
                          </button>
                        )}
                        <button type="button" className="btn ghost" onClick={() => refetchSlots()}>
                          Refresh slots
                        </button>
                      </div>
                    </div>
                  ) : (
                    <div className="t-wrap">
                      <table className="t">
                        <thead>
                          <tr>
                            <th>Hours</th>
                            <th>Type</th>
                            <th>Capacity</th>
                            <th className="text-right">Action</th>
                          </tr>
                        </thead>
                        <tbody>
                          {docSlots.map((s) => (
                            <tr key={s.id}>
                              <td className="tabular-nums">
                                {s.startTime.slice(0, 5)} – {s.endTime.slice(0, 5)}
                              </td>
                              <td>{s.slotType}</td>
                              <td>
                                <span className="chip ok">
                                  {s.availableCapacity} / {s.maxCapacity} open
                                </span>
                              </td>
                              <td className="text-right">
                                <Link
                                  to={`/book?departmentId=${selectedDoctor.departmentId}&doctorId=${selectedDoctor.id}&date=${date}&slotId=${s.id}`}
                                  className="link"
                                >
                                  Select slot <ArrowRight size={14} strokeWidth={1.75} />
                                </Link>
                              </td>
                            </tr>
                          ))}
                        </tbody>
                      </table>
                    </div>
                  )}
                </div>
              </div>

              <aside className="panel-mint space-y-4">
                <span className="tag">Online Booking</span>
                <h2 className="text-[18px] font-medium m-0">Book with {selectedDoctor.fullName}</h2>
                <p className="text-[13px] m-0" style={{ color: 'var(--muted)' }}>
                  Select an open date and time slot, or register a new or returning patient UHID online.
                </p>
                <Link
                  to={`/book?departmentId=${selectedDoctor.departmentId}&doctorId=${selectedDoctor.id}&date=${date}`}
                  className="btn w-full"
                >
                  <span>Book appointment</span>
                  <ArrowRight size={15} strokeWidth={1.75} />
                </Link>
              </aside>
            </div>
          )}
        </div>
      </PublicShell>
    );
  }

  // ── Doctors Directory (/doctors) ──
  const filteredDoctors = doctors.filter((doc) => {
    const matchesName =
      !query.trim() || doc.fullName.toLowerCase().includes(query.trim().toLowerCase());
    const matchesDept = !deptFilter || String(doc.departmentId) === deptFilter;
    return matchesName && matchesDept;
  });

  return (
    <PublicShell>
      <section className="hero">
        <div className="hero-inner">
          <div className="crumb">
            <Link to="/">Home</Link> / Our Doctors
          </div>
          <div className="eyebrow">Find Care</div>
          <h1>Our doctors</h1>
          <p>Browse active hospital specialists and check live outpatient slot availability.</p>
        </div>
      </section>

      <div className="page">
        <div className="harbor-grid-3 mb-6" style={{ alignItems: 'end' }}>
          <div className="field">
            <label htmlFor="doc-search">Search by name</label>
            <input
              id="doc-search"
              placeholder="Enter a doctor’s name"
              value={query}
              onChange={(e) => setQuery(e.target.value)}
            />
          </div>

          <div className="field">
            <label htmlFor="doc-dept">Department</label>
            <select
              id="doc-dept"
              value={deptFilter}
              onChange={(e) => setDeptFilter(e.target.value)}
            >
              <option value="">All departments</option>
              {departments.map((d) => (
                <option key={d.id} value={String(d.id)}>
                  {d.name}
                </option>
              ))}
            </select>
          </div>

          <div>
            {(query || deptFilter) && (
              <button
                type="button"
                className="btn ghost"
                onClick={() => {
                  setQuery('');
                  setDeptFilter('');
                }}
              >
                Clear filters
              </button>
            )}
          </div>
        </div>

        <h2 className="sec-title" style={{ marginTop: 0 }}>
          Specialist directory ({filteredDoctors.length})
        </h2>

        {loadingCatalog ? (
          <div className="harbor-grid-3" aria-label="Loading doctor directory">
            {[0, 1, 2].map((i) => (
              <div key={i} className="skeleton-mint h-[144px]" />
            ))}
          </div>
        ) : filteredDoctors.length === 0 ? (
          <div className="empty-mint space-y-3">
            <p className="text-sm" style={{ color: 'var(--muted)' }}>
              No doctors matched your current filter.
            </p>
            <button
              type="button"
              className="btn ghost"
              onClick={() => {
                setQuery('');
                setDeptFilter('');
                refetchCatalog();
              }}
            >
              Show all doctors
            </button>
          </div>
        ) : (
          <div className="harbor-grid-3">
            {filteredDoctors.map((doc) => {
              const dept = deptById.get(doc.departmentId);
              return (
                <div key={doc.id} className="card">
                  <span className="tag">{dept?.name ?? `Department #${doc.departmentId}`}</span>
                  <h3>{doc.fullName}</h3>
                  <p className="desc">
                    {dept ? `${dept.type} · ${dept.code}` : 'Consultant Physician'}
                  </p>
                  <Link to={`/doctors/${doc.id}`} className="link">
                    View profile <ArrowRight size={14} strokeWidth={1.75} />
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
