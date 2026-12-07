import { useEffect, useMemo, useState } from 'react';
import { Link, useParams, useSearchParams } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { publicApi } from '../lib/api';
import PublicShell from '../components/PublicShell';
import {
  type PublicSlot,
  usePublicDepartments,
  usePublicDoctor,
  usePublicDoctorQueueStatus,
  usePublicDoctors,
  usePublicHospital,
  usePublicHref,
} from '../public/usePublicData';
import {
  formatTimeShort,
  publicSessionStatusMeta,
  WEEKDAY_NAMES,
} from '../components/queue/publicQueueHelpers';
import { ArrowRight, ChevronRight, Clock, Globe, MapPin, Ticket } from 'lucide-react';

function localToday(): string {
  const d = new Date();
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
}

function doctorInitials(name: string): string {
  const parts = String(name || '')
    .replace(/^Dr\.?\s+/i, '')
    .trim()
    .split(/\s+/)
    .filter(Boolean);
  if (parts.length === 0) return 'DR';
  if (parts.length === 1) return parts[0].slice(0, 2).toUpperCase();
  return `${parts[0][0]}${parts[parts.length - 1][0]}`.toUpperCase();
}

export default function PublicDoctorsPage() {
  const { id } = useParams<{ id?: string }>();
  const [searchParams] = useSearchParams();
  const pubHref = usePublicHref();

  const [query, setQuery] = useState(searchParams.get('q') ?? '');
  const [branchFilter, setBranchFilter] = useState(searchParams.get('branchId') ?? '');
  const [deptFilter, setDeptFilter] = useState(searchParams.get('dept') ?? searchParams.get('departmentId') ?? '');
  const today = localToday();
  const [date, setDate] = useState(today);

  useEffect(() => {
    setQuery(searchParams.get('q') ?? '');
    setBranchFilter(searchParams.get('branchId') ?? '');
    setDeptFilter(searchParams.get('dept') ?? searchParams.get('departmentId') ?? '');
  }, [searchParams]);

  const { data: hospitalData } = usePublicHospital();
  const { data: departments = [] } = usePublicDepartments();
  const { data: doctors = [], isLoading: loadingDoctors, refetch: refetchDoctors } = usePublicDoctors();
  const { data: detailDoctor, isLoading: loadingDetail } = usePublicDoctor(id ? Number(id) : undefined);

  const branches = hospitalData?.branches ?? [];
  const queueMode = Boolean(hospitalData?.hospital?.queueMode);
  const deptById = useMemo(() => new Map(departments.map((d) => [d.id, d])), [departments]);

  const selectedDoctor = detailDoctor ?? (id ? doctors.find((d) => String(d.id) === id) : undefined);
  const selectedDept = selectedDoctor ? deptById.get(selectedDoctor.departmentId) : undefined;

  const { data: docQueueStatus, isLoading: loadingQueueStatus } = usePublicDoctorQueueStatus(
    id ? Number(id) : undefined,
    Boolean(queueMode && id && Number(id) > 0),
  );

  const { data: docSlots = [], isLoading: loadingSlots, refetch: refetchSlots } = useQuery<PublicSlot[]>({
    queryKey: ['public-doc-slots', id, date],
    queryFn: () => publicApi.getSlots(Number(id), date, 1),
    enabled: Boolean(!queueMode && id && Number(id) > 0 && date),
  });

  // ── Doctor Detail Profile + Live OPD Slots (/doctors/:id) ──
  if (id) {
    return (
      <PublicShell>
        <section className="hero">
          <div className="hero-inner">
            <div className="crumb">
              <Link to={pubHref('/')}>Home</Link> / <Link to={pubHref('/doctors')}>Doctors</Link> /{' '}
              {selectedDoctor ? selectedDoctor.fullName : `Doctor #${id}`}
            </div>
            <div className="eyebrow">
              {selectedDoctor?.departmentName || selectedDept?.name || 'Specialist Profile'}
            </div>
            <h1>{selectedDoctor ? selectedDoctor.fullName : `Doctor #${id}`}</h1>
            <p>
              {selectedDoctor?.specialization || selectedDoctor?.departmentName || selectedDept?.name || 'Outpatient Consultant'}
              {selectedDoctor?.designation ? ` · ${selectedDoctor.designation}` : ''}
              {selectedDoctor?.qualification ? ` · ${selectedDoctor.qualification}` : ''}
              {selectedDoctor?.experienceYears ? ` · ${selectedDoctor.experienceYears} years experience` : ''}
            </p>
          </div>
        </section>

        <div className="page">
          {loadingDetail && loadingDoctors ? (
            <div className="harbor-split">
              <div className="skeleton-mint h-[220px]" />
              <div className="skeleton-mint h-[180px]" />
            </div>
          ) : !selectedDoctor ? (
            <div className="empty-mint space-y-3">
              <p className="text-sm" style={{ color: 'var(--muted)' }}>
                Doctor #{id} was not found in the active public directory.
              </p>
              <Link to={pubHref('/doctors')} className="btn ghost">
                Back to all doctors
              </Link>
            </div>
          ) : (
            <div className="harbor-split items-start">
              <div className="space-y-6">
                <div className="card space-y-4">
                  <div className="flex items-center gap-4">
                    {selectedDoctor.photoUrl ? (
                      <img
                        src={selectedDoctor.photoUrl}
                        alt={selectedDoctor.fullName}
                        className="w-20 h-20 rounded-full object-cover shrink-0 border"
                        style={{ borderColor: 'var(--line)' }}
                      />
                    ) : (
                      <div
                        className="w-16 h-16 rounded-full flex items-center justify-center font-semibold text-lg shrink-0"
                        style={{ background: 'var(--mint-100)', color: 'var(--green-700)', border: '1px solid var(--line)' }}
                      >
                        {doctorInitials(selectedDoctor.fullName)}
                      </div>
                    )}
                    <div>
                      <h2 className="text-[19px] font-semibold m-0">{selectedDoctor.fullName}</h2>
                      <div className="text-sm mt-0.5" style={{ color: 'var(--muted)' }}>
                        {selectedDoctor.departmentName || selectedDept?.name || `Department #${selectedDoctor.departmentId}`}
                        {(selectedDoctor.departmentCode || selectedDept?.code)
                          ? ` (${selectedDoctor.departmentCode || selectedDept?.code})`
                          : ''}
                      </div>
                      {selectedDoctor.experienceYears ? (
                        <div className="text-xs font-medium mt-1" style={{ color: 'var(--green-700)' }}>
                          {selectedDoctor.experienceYears} years clinical experience
                        </div>
                      ) : null}
                    </div>
                  </div>

                  {selectedDoctor.clinicalFocus && (
                    <div className="pt-3 border-t text-sm leading-relaxed" style={{ borderColor: 'var(--line)', color: 'var(--muted)' }}>
                      {selectedDoctor.clinicalFocus}
                    </div>
                  )}

                  {selectedDoctor.languagesSpoken && (
                    <div className="pt-3 border-t flex items-center gap-2 text-xs" style={{ borderColor: 'var(--line)', color: 'var(--muted)' }}>
                      <Globe size={14} style={{ color: 'var(--green-700)' }} />
                      <span>Languages: <b style={{ color: 'var(--ink)' }}>{selectedDoctor.languagesSpoken}</b></span>
                    </div>
                  )}

                  {selectedDoctor.branchName && (
                    <div className="pt-3 border-t flex items-start gap-2 text-sm" style={{ borderColor: 'var(--line)' }}>
                      <MapPin size={16} className="shrink-0 mt-0.5" style={{ color: 'var(--green-700)' }} />
                      <div>
                        <div className="font-medium">{selectedDoctor.branchName}</div>
                        {selectedDoctor.branch?.address && (
                          <div className="text-xs mt-0.5" style={{ color: 'var(--muted)' }}>
                            {[selectedDoctor.branch.address, selectedDoctor.branch.city, selectedDoctor.branch.pincode]
                              .filter(Boolean)
                              .join(', ')}
                          </div>
                        )}
                      </div>
                    </div>
                  )}
                </div>

                <div>
                  {queueMode ? (
                    <div className="space-y-6">
                      {/* Live Today Queue Status */}
                      <div>
                        <div className="flex flex-wrap items-end justify-between gap-2 mb-3">
                          <div>
                            <h2 className="sec-title" style={{ margin: 0 }}>
                              Today&apos;s live OPD queue
                            </h2>
                            <p className="text-[13px] m-0 mt-1" style={{ color: 'var(--muted)' }}>
                              Updates every 5 seconds · {docQueueStatus?.date || today}
                            </p>
                          </div>
                          <Link to={pubHref('/track')} className="link text-xs">
                            Track your token <ArrowRight size={13} />
                          </Link>
                        </div>

                        {loadingQueueStatus ? (
                          <div className="skeleton-mint h-[120px]" />
                        ) : !docQueueStatus || docQueueStatus.sessions.length === 0 ? (
                          <div className="empty-mint text-sm" style={{ color: 'var(--muted)' }}>
                            No OPD sessions scheduled today for {selectedDoctor.fullName}. Check weekly timings below.
                          </div>
                        ) : (
                          <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
                            {docQueueStatus.sessions.map((s) => {
                              const stMeta = publicSessionStatusMeta(s.status);
                              return (
                                <div key={s.id} className="card space-y-3">
                                  <div className="flex items-center justify-between gap-2">
                                    <div>
                                      <div className="font-semibold text-[15px]">{s.label || 'OPD Session'}</div>
                                      <div className="text-xs flex items-center gap-1 mt-0.5 tabular-nums" style={{ color: 'var(--muted)' }}>
                                        <Clock size={12} />
                                        <span>{formatTimeShort(s.startTime)} – {formatTimeShort(s.endTime)}</span>
                                      </div>
                                    </div>
                                    <span className={`chip ${stMeta.chipClass}`}>{stMeta.label}</span>
                                  </div>

                                  <div className="grid grid-cols-3 gap-2 text-center">
                                    <div className="p-2 rounded-lg" style={{ background: 'var(--mint-50)', border: '1px solid var(--line)' }}>
                                      <div className="text-[11px]" style={{ color: 'var(--muted)' }}>Chamber</div>
                                      <div className="text-base font-bold tabular-nums" style={{ color: 'var(--green-700)' }}>
                                        {s.nowInChamberToken || '—'}
                                      </div>
                                    </div>
                                    <div className="p-2 rounded-lg" style={{ border: '1px solid var(--line)' }}>
                                      <div className="text-[11px]" style={{ color: 'var(--muted)' }}>Next / Ready</div>
                                      <div className="text-sm font-semibold tabular-nums mt-0.5">
                                        {s.nextToken || '—'}{s.getReadyToken ? ` / ${s.getReadyToken}` : ''}
                                      </div>
                                    </div>
                                    <div className="p-2 rounded-lg" style={{ border: '1px solid var(--line)' }}>
                                      <div className="text-[11px]" style={{ color: 'var(--muted)' }}>Waiting</div>
                                      <div className="text-base font-bold tabular-nums">{s.waitingCount}</div>
                                    </div>
                                  </div>

                                  {s.canIssueToken ? (
                                    <Link
                                      to={pubHref(`/token?departmentId=${selectedDoctor.departmentId}&doctorId=${selectedDoctor.id}&sessionId=${s.id}`)}
                                      className="btn w-full"
                                    >
                                      <Ticket size={15} />
                                      <span>Get a token</span>
                                    </Link>
                                  ) : (
                                    <div className="text-xs font-medium py-1.5 px-2.5 rounded-lg" style={{ background: 'var(--mint-50)', color: 'var(--muted)' }}>
                                      {s.issueBlockedReason || stMeta.label}
                                    </div>
                                  )}
                                </div>
                              );
                            })}
                          </div>
                        )}
                      </div>

                      {/* Weekly OPD Timings Table */}
                      <div>
                        <h2 className="sec-title mb-3">Weekly OPD timings</h2>
                        {loadingQueueStatus ? (
                          <div className="skeleton-mint h-[120px]" />
                        ) : !docQueueStatus || docQueueStatus.weeklyTimings.length === 0 ? (
                          <div className="empty-mint text-sm" style={{ color: 'var(--muted)' }}>
                            Weekly OPD schedule has not been published yet for {selectedDoctor.fullName}.
                          </div>
                        ) : (
                          <div className="t-wrap">
                            <table className="t">
                              <thead>
                                <tr>
                                  <th>Day</th>
                                  <th>Session</th>
                                  <th>Hours</th>
                                  <th>Est. time / patient</th>
                                </tr>
                              </thead>
                              <tbody>
                                {docQueueStatus.weeklyTimings.map((t) => (
                                  <tr key={t.id}>
                                    <td className="font-medium">{WEEKDAY_NAMES[t.weekday] || `Day ${t.weekday}`}</td>
                                    <td>{t.label || 'OPD Session'}</td>
                                    <td className="tabular-nums">
                                      {formatTimeShort(t.startTime)} – {formatTimeShort(t.endTime)}
                                    </td>
                                    <td className="tabular-nums" style={{ color: 'var(--muted)' }}>
                                      ~{t.avgMinutes} min
                                    </td>
                                  </tr>
                                ))}
                              </tbody>
                            </table>
                          </div>
                        )}
                      </div>
                    </div>
                  ) : (
                    <>
                      <div className="flex flex-wrap items-end justify-between gap-4 mb-3">
                        <div>
                          <h2 className="sec-title" style={{ margin: 0 }}>
                            Outpatient schedule
                          </h2>
                          <p className="text-[13px] m-0 mt-1" style={{ color: 'var(--muted)' }}>
                            Select any live open OPD slot to continue directly to booking.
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
                                  <td className="tabular-nums font-medium">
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
                    </>
                  )}
                </div>
              </div>

              <aside className="panel-mint space-y-4">
                <span className="tag">{queueMode ? 'OPD Token Queue' : 'Direct OPD Booking'}</span>
                <h2 className="text-[18px] font-medium m-0">
                  {queueMode ? `Visit ${selectedDoctor.fullName}` : `Book with ${selectedDoctor.fullName}`}
                </h2>
                <p className="text-[13px] m-0" style={{ color: 'var(--muted)' }}>
                  {queueMode
                    ? 'Take a token online for today’s OPD session using your UHID or new patient registration, and track the queue live.'
                    : 'Reserve an open time slot online using your UHID or new patient registration.'}
                </p>
                <Link
                  to={
                    pubHref(queueMode
                      ? `/token?departmentId=${selectedDoctor.departmentId}&doctorId=${selectedDoctor.id}`
                      : `/book?departmentId=${selectedDoctor.departmentId}&doctorId=${selectedDoctor.id}&date=${date}`)
                  }
                  className="btn w-full"
                >
                  <span>{queueMode ? 'Get a token' : 'Book appointment'}</span>
                  <ArrowRight size={15} strokeWidth={1.75} />
                </Link>
                {queueMode && (
                  <>
                    <Link to={pubHref('/track')} className="btn ghost w-full">
                      Track my token live
                    </Link>
                    <Link to={pubHref(`/display/${selectedDoctor.id}`)} target="_blank" className="link text-xs inline-flex justify-center w-full">
                      Waiting room TV display <ArrowRight size={13} />
                    </Link>
                  </>
                )}
              </aside>
            </div>
          )}
        </div>
      </PublicShell>
    );
  }

  // ── Doctors Directory (/doctors) ──
  const visibleFilterDepts = branchFilter
    ? departments.filter((d) => String(d.branchId) === branchFilter)
    : departments;

  const filteredDoctors = doctors.filter((doc) => {
    const q = query.trim().toLowerCase();
    const matchesName =
      !q ||
      `${doc.fullName} ${doc.departmentName || ''} ${doc.specialization || ''}`.toLowerCase().includes(q);
    const matchesBranch = !branchFilter || String(doc.branchId) === branchFilter;
    const matchesDept = !deptFilter || String(doc.departmentId) === deptFilter;
    return matchesName && matchesBranch && matchesDept;
  });

  return (
    <PublicShell>
      <section className="hero">
        <div className="hero-inner">
          <div className="crumb">
            <Link to={pubHref('/')}>Home</Link> / Find a Doctor
          </div>
          <div className="eyebrow">Medical Directory</div>
          <h1>Find a doctor</h1>
          <p>
            {queueMode
              ? 'Choose a specialist to view OPD timings, live queue status, and get a token online.'
              : 'Choose a specialist to inspect live outpatient appointment slots and book online.'}
          </p>
        </div>
      </section>

      <div className="page">
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4 mb-7 items-end">
          <div className="field">
            <label htmlFor="doc-search">Doctor name or specialty</label>
            <input
              id="doc-search"
              placeholder="Search doctor…"
              value={query}
              onChange={(e) => setQuery(e.target.value)}
            />
          </div>

          <div className="field">
            <label htmlFor="doc-branch">Location</label>
            <select
              id="doc-branch"
              value={branchFilter}
              onChange={(e) => {
                setBranchFilter(e.target.value);
                setDeptFilter('');
              }}
            >
              <option value="">All locations</option>
              {branches.map((b) => (
                <option key={b.id} value={String(b.id)}>
                  {b.name}
                </option>
              ))}
            </select>
          </div>

          <div className="field">
            <label htmlFor="doc-dept">Department</label>
            <select
              id="doc-dept"
              value={deptFilter}
              onChange={(e) => setDeptFilter(e.target.value)}
            >
              <option value="">All departments</option>
              {visibleFilterDepts.map((d) => (
                <option key={d.id} value={String(d.id)}>
                  {d.name}
                </option>
              ))}
            </select>
          </div>

          <div>
            {(query || branchFilter || deptFilter) ? (
              <button
                type="button"
                className="btn ghost w-full"
                onClick={() => {
                  setQuery('');
                  setBranchFilter('');
                  setDeptFilter('');
                }}
              >
                Clear filters
              </button>
            ) : (
              <div className="text-xs pb-2.5" style={{ color: 'var(--muted)' }}>
                Showing {filteredDoctors.length} active doctor(s)
              </div>
            )}
          </div>
        </div>

        {loadingDoctors ? (
          <div className="pub-doc-grid" aria-label="Loading doctors">
            {[0, 1, 2, 3].map((i) => (
              <div key={i} className="skeleton-mint h-[290px] rounded-xl" />
            ))}
          </div>
        ) : filteredDoctors.length === 0 ? (
          <div className="empty-mint space-y-3">
            <p className="text-sm m-0" style={{ color: 'var(--muted)' }}>
              No doctors matched your current filter.
            </p>
            <button
              type="button"
              className="btn ghost"
              onClick={() => {
                setQuery('');
                setBranchFilter('');
                setDeptFilter('');
                refetchDoctors();
              }}
            >
              Show all doctors
            </button>
          </div>
        ) : (
          <div className="pub-doc-grid">
            {filteredDoctors.map((doc) => {
              const dept = deptById.get(doc.departmentId);
              return (
                <div key={doc.id} className="pub-doc-card">
                  <div className="pub-doc-avatar">
                    {doc.photoUrl ? (
                      <img
                        src={doc.photoUrl}
                        alt={doc.fullName}
                        className="w-20 h-20 rounded-full object-cover border"
                        style={{ borderColor: 'var(--line)' }}
                      />
                    ) : (
                      <div
                        className="w-16 h-16 rounded-full flex items-center justify-center font-semibold text-lg"
                        style={{ background: '#ffffff', color: 'var(--green-700)', border: '1px solid var(--line)' }}
                      >
                        {doctorInitials(doc.fullName)}
                      </div>
                    )}
                  </div>

                  <div className="p-4 flex-1 flex flex-col justify-between gap-4">
                    <div>
                      <h2 className="text-[16px] font-semibold m-0">{doc.fullName}</h2>
                      <div className="text-xs mt-1" style={{ color: 'var(--muted)' }}>
                        {doc.specialization || doc.departmentName || dept?.name || `Department #${doc.departmentId}`}
                        {doc.designation ? ` · ${doc.designation}` : ''}
                      </div>
                      {doc.qualification && (
                        <div className="text-xs mt-1 font-medium" style={{ color: 'var(--muted)' }}>
                          {doc.qualification}
                        </div>
                      )}
                      {(doc.experienceYears || doc.branchName) && (
                        <div className="text-[11px] mt-1.5" style={{ color: 'var(--muted)' }}>
                          {[doc.experienceYears ? `${doc.experienceYears} yrs exp` : null, doc.branchName].filter(Boolean).join(' · ')}
                        </div>
                      )}
                    </div>

                    <div className="flex items-center justify-between gap-2 pt-1">
                      <Link
                        to={pubHref(queueMode ? `/token?doctorId=${doc.id}` : `/doctors/${doc.id}`)}
                        className="pub-btn-pill-outline"
                      >
                        {queueMode ? 'Get a token' : 'Book Now'}
                      </Link>
                      <Link
                        to={pubHref(`/doctors/${doc.id}`)}
                        aria-label={`View ${doc.fullName}`}
                        className="p-1.5 rounded-full hover:bg-[#fdeef2]"
                        style={{ color: 'var(--muted)' }}
                      >
                        <ChevronRight size={18} />
                      </Link>
                    </div>
                  </div>
                </div>
              );
            })}
          </div>
        )}
      </div>
    </PublicShell>
  );
}
