import { Link, useNavigate } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { appointmentApi, patientApi, reportApi } from '../lib/api';
import { useAuth } from '../contexts/AuthContext';
import { canAccessRoute, canViewReports, canViewRevenue, isDoctorRole, isFeatureEnabled, isReceptionistOnly, isSuperAdminRole } from '../lib/roles';
import { ArrowRight } from 'lucide-react';

interface WardData {
  ward?: string;
  wardName?: string;
  ward_type?: string;
  total?: number;
  total_beds?: number;
  totalBeds?: number;
  occupied?: number;
  occupiedBeds?: number;
  available?: number;
  occupancy_pct?: number;
}

interface DoctorAppt {
  id: number;
  appointmentNumber?: string;
  patientUhid: string;
  status: string;
  startTime?: string;
  endTime?: string;
  chiefComplaint?: string;
  appointmentType?: string;
  tokenNumber?: string;
}

interface PatientSummary {
  id: string;
  uhid: string;
  firstName: string;
  lastName: string;
  phone: string;
  gender: string;
  status?: string;
}

function localToday(): string {
  const d = new Date();
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
}

export default function DashboardPage() {
  const { user } = useAuth();
  const navigate = useNavigate();
  const roles = user?.roles;
  const superAdmin = isSuperAdminRole(roles);
  const doctor = isDoctorRole(roles);
  const receptionist = isReceptionistOnly(roles);
  const allowReports = !superAdmin && canViewReports(roles) && isFeatureEnabled(user?.enabledFeatures, '/reports', roles);
  const allowRevenue = !superAdmin && canViewRevenue(roles) && isFeatureEnabled(user?.enabledFeatures, '/reports', roles);
  const allowPatients = !superAdmin && canAccessRoute(roles, '/patients') && isFeatureEnabled(user?.enabledFeatures, '/patients', roles);
  const today = localToday();

  const { data: beds, isLoading: loadingBeds } = useQuery({
    queryKey: ['bed-occupancy'],
    queryFn: () => reportApi.bedOccupancy(),
    enabled: allowReports,
    refetchInterval: 60_000,
    retry: false,
  });

  const { data: revRows = [] } = useQuery<{ collected?: number }[]>({
    queryKey: ['dashboard-revenue'],
    queryFn: () => reportApi.revenueSummary(),
    enabled: allowRevenue,
    refetchInterval: 60_000,
    retry: false,
  });

  const { data: patientsPage, isLoading: loadingPatients } = useQuery<{ content: PatientSummary[]; totalElements: number }>({
    queryKey: ['dashboard-patients'],
    queryFn: () => patientApi.search('', 0),
    enabled: allowPatients,
    retry: false,
  });

  const { data: doctorVisits = [], isLoading: loadingDoctorVisits } = useQuery<DoctorAppt[]>({
    queryKey: ['dashboard-doctor-visits', user?.id, today],
    queryFn: () => appointmentApi.getDoctorAppointments(Number(user!.id), today),
    enabled: doctor && Boolean(user?.id),
    retry: false,
  });

  const { data: opdQueue = [], isLoading: loadingQueue } = useQuery<DoctorAppt[]>({
    queryKey: ['dashboard-opd-queue', today],
    queryFn: () => appointmentApi.getDepartmentQueue(1, today),
    enabled: receptionist,
    retry: false,
  });

  const wardList = (beds as WardData[] | undefined) ?? [];
  const totalBeds = wardList.reduce((s, w) => s + (w.total_beds ?? w.total ?? w.totalBeds ?? 0), 0);
  const occupied  = wardList.reduce((s, w) => s + (w.occupied ?? w.occupiedBeds ?? 0), 0);
  const freeBeds  = Math.max(0, totalBeds - occupied);
  const pct = totalBeds > 0 ? Math.round((occupied / totalBeds) * 100) : 0;
  const collectedTotal = revRows.reduce((s, r) => s + Number(r.collected ?? 0), 0);
  const totalPatients = patientsPage?.totalElements ?? (patientsPage?.content?.length ?? 0);
  const recentPatients = patientsPage?.content ?? [];

  const patientNameByUhid = new Map<string, string>(
    recentPatients.map((p) => [p.uhid, `${p.firstName} ${p.lastName}`.trim()]),
  );

  const activeApptList = doctor ? doctorVisits : opdQueue;
  const loadingApptList = doctor ? loadingDoctorVisits : loadingQueue;
  const completedAppts = activeApptList.filter((a) => a.status === 'COMPLETED').length;
  const firstUpcomingIdx = activeApptList.findIndex(
    (a) => a.status !== 'COMPLETED' && a.status !== 'CANCELLED',
  );
  const highlightedApptIdx = firstUpcomingIdx >= 0 ? firstUpcomingIdx : 0;

  const canEmr = canAccessRoute(roles, '/emr');
  const canAppt = canAccessRoute(roles, '/appointments');

  return (
    <>
      {/* Pale Mint Page Header Band */}
      <section className="hero">
        <div className="hero-inner">
          <div className="crumb">
            <Link to="/dashboard">Home</Link> / Dashboard
          </div>
          <div className="eyebrow">
            {doctor ? `Today · ${today}` : receptionist ? `Front Desk · ${today}` : `Hospital Overview · ${today}`}
          </div>
          <h1>{doctor ? 'Today’s clinic' : receptionist ? 'Front desk' : 'Hospital overview'}</h1>
          <p>
            {doctor
              ? 'Appointments, patients and ward status in one place.'
              : receptionist
              ? 'Manage patient registrations, OPD queues and daily check-ins.'
              : `Live occupancy, revenue and clinic activity for ${user?.fullName ?? user?.username}.`}
          </p>
        </div>
      </section>

      <div className="page">
        <h2 className="sec-title" style={{ marginTop: 0 }}>Overview</h2>

        {/* 4 Compact Stat Cards */}
        <div className="harbor-grid-4">
          {doctor ? (
            <>
              <div className="card stat">
                <span className="tag">Appointments</span>
                {loadingDoctorVisits ? (
                  <div className="skeleton-mint h-8 w-16 mt-2" />
                ) : (
                  <b>{doctorVisits.length}</b>
                )}
                <span>Booked for today ({completedAppts} completed)</span>
              </div>
              <div className="card stat">
                <span className="tag">Patients</span>
                {loadingPatients ? (
                  <div className="skeleton-mint h-8 w-16 mt-2" />
                ) : (
                  <b>{totalPatients}</b>
                )}
                <span>Registered patients</span>
              </div>
              <div className="card stat">
                <span className="tag">Beds</span>
                {loadingBeds ? (
                  <div className="skeleton-mint h-8 w-20 mt-2" />
                ) : (
                  <b>{freeBeds} / {totalBeds}</b>
                )}
                <span>Beds free</span>
              </div>
              <div className="card stat">
                <span className="tag">Occupancy</span>
                {loadingBeds ? (
                  <div className="skeleton-mint h-8 w-16 mt-2" />
                ) : (
                  <b>{pct}%</b>
                )}
                <span>Bed occupancy</span>
              </div>
            </>
          ) : receptionist ? (
            <>
              <div className="card stat">
                <span className="tag">Patients</span>
                {loadingPatients ? <div className="skeleton-mint h-8 w-16 mt-2" /> : <b>{totalPatients}</b>}
                <span>Registered patients</span>
              </div>
              <div className="card stat">
                <span className="tag">OPD Queue</span>
                {loadingQueue ? <div className="skeleton-mint h-8 w-16 mt-2" /> : <b>{opdQueue.length}</b>}
                <span>Today’s OPD queue</span>
              </div>
              <div className="card stat">
                <span className="tag">Completed</span>
                {loadingQueue ? <div className="skeleton-mint h-8 w-16 mt-2" /> : <b>{completedAppts}</b>}
                <span>Completed today</span>
              </div>
              <div className="card stat">
                <span className="tag">Front Desk</span>
                <b>Open</b>
                <span>Queue status</span>
              </div>
            </>
          ) : (
            <>
              <div className="card stat">
                <span className="tag">Total Beds</span>
                {loadingBeds ? <div className="skeleton-mint h-8 w-16 mt-2" /> : <b>{totalBeds}</b>}
                <span>Configured ward capacity</span>
              </div>
              <div className="card stat">
                <span className="tag">Occupied</span>
                {loadingBeds ? <div className="skeleton-mint h-8 w-16 mt-2" /> : <b>{occupied}</b>}
                <span>Current inpatient census</span>
              </div>
              <div className="card stat">
                <span className="tag">Beds Free</span>
                {loadingBeds ? <div className="skeleton-mint h-8 w-16 mt-2" /> : <b>{freeBeds}</b>}
                <span>Available immediately</span>
              </div>
              <div className="card stat">
                <span className="tag">{allowRevenue ? 'Collected (30d)' : 'Occupancy'}</span>
                <b>{allowRevenue ? `₹${collectedTotal.toLocaleString('en-IN')}` : `${pct}%`}</b>
                <span>{allowRevenue ? 'Payments recorded' : 'Current bed occupancy'}</span>
              </div>
            </>
          )}
        </div>

        {/* Main 2:1 Split — Today's Appointments / Ward Table + Dark Quick Actions */}
        <div className="harbor-split items-start mt-6">
          <div>
            <div className="flex items-baseline justify-between gap-4 mb-3">
              <h2 className="sec-title" style={{ margin: 0 }}>
                {doctor || receptionist ? 'Today’s appointments' : 'Ward bed occupancy'}
              </h2>
              <Link to={doctor || receptionist ? '/appointments' : '/reports'} className="link">
                {doctor || receptionist ? 'Full schedule' : 'Full reports'} <ArrowRight size={14} strokeWidth={1.75} />
              </Link>
            </div>

            {doctor || receptionist ? (
              loadingApptList ? (
                <div className="space-y-2" aria-label="Loading appointments">
                  {[0, 1, 2].map((i) => (
                    <div key={i} className="skeleton-mint h-[44px]" />
                  ))}
                </div>
              ) : activeApptList.length === 0 ? (
                <div className="empty-mint space-y-3">
                  <p className="text-sm m-0" style={{ color: 'var(--muted)' }}>
                    No appointments scheduled for today ({today}).
                  </p>
                  <Link to="/appointments" className="btn">
                    Open schedule
                  </Link>
                </div>
              ) : (
                <div className="t-wrap">
                  <table className="t">
                    <thead>
                      <tr>
                        <th>Time</th>
                        <th>Patient</th>
                        <th>Reason</th>
                        <th>Status</th>
                      </tr>
                    </thead>
                    <tbody>
                      {activeApptList.slice(0, 6).map((a, idx) => {
                        const displayTime = a.startTime ? a.startTime.slice(0, 5) : `#${a.tokenNumber ?? a.id}`;
                        const patientLabel = patientNameByUhid.get(a.patientUhid) || a.patientUhid;
                        const subLabel = a.chiefComplaint || a.appointmentType || 'Consultation';
                        const isNext = idx === highlightedApptIdx && a.status !== 'COMPLETED' && a.status !== 'CANCELLED';
                        const chipClass =
                          a.status === 'COMPLETED' || isNext
                            ? 'chip ok'
                            : a.status === 'CANCELLED'
                            ? 'chip bad'
                            : 'chip warn';
                        const chipText = isNext ? 'Next' : a.status;
                        return (
                          <tr key={a.id} onClick={() => navigate('/appointments')} className="cursor-pointer">
                            <td className="tabular-nums">{displayTime}</td>
                            <td className="font-medium">{patientLabel}</td>
                            <td style={{ color: 'var(--muted)' }}>{subLabel}</td>
                            <td>
                              <span className={chipClass}>{chipText}</span>
                            </td>
                          </tr>
                        );
                      })}
                    </tbody>
                  </table>
                </div>
              )
            ) : loadingBeds ? (
              <div className="space-y-2" aria-label="Loading ward occupancy">
                {[0, 1].map((i) => (
                  <div key={i} className="skeleton-mint h-[44px]" />
                ))}
              </div>
            ) : wardList.length === 0 ? (
              <div className="empty-mint space-y-3">
                <p className="text-sm m-0" style={{ color: 'var(--muted)' }}>
                  No ward occupancy records available today.
                </p>
                {canAccessRoute(roles, '/ipd') && (
                  <Link to="/ipd" className="btn">
                    Open IPD
                  </Link>
                )}
              </div>
            ) : (
              <div className="t-wrap">
                <table className="t">
                  <thead>
                    <tr>
                      <th>Ward</th>
                      <th>Occupied</th>
                      <th>Available</th>
                      <th>Occupancy</th>
                    </tr>
                  </thead>
                  <tbody>
                    {wardList.map((w, i) => {
                      const tot = w.total_beds ?? w.total ?? w.totalBeds ?? 0;
                      const occ = w.occupied ?? w.occupiedBeds ?? 0;
                      const avail = w.available ?? Math.max(0, tot - occ);
                      const p = w.occupancy_pct != null ? Math.round(w.occupancy_pct) : (tot > 0 ? Math.round((occ / tot) * 100) : 0);
                      return (
                        <tr key={i}>
                          <td>{w.ward ?? w.wardName ?? `Ward ${i + 1}`}</td>
                          <td>{occ} / {tot}</td>
                          <td>{avail} free</td>
                          <td>
                            <span className={p > 90 ? 'chip bad' : p > 70 ? 'chip warn' : 'chip ok'}>
                              {p}%
                            </span>
                          </td>
                        </tr>
                      );
                    })}
                  </tbody>
                </table>
              </div>
            )}
          </div>

          {/* Right: Dark Green Quick Actions (Max 1 yellow CTA on screen) */}
          <div>
            <h2 className="sec-title" style={{ marginTop: 0 }}>Quick actions</h2>
            <div className="panel-dark space-y-2.5">
              {canEmr ? (
                <button type="button" className="btn yellow w-full" onClick={() => navigate('/emr')}>
                  Open EMR
                </button>
              ) : allowPatients ? (
                <button type="button" className="btn yellow w-full" onClick={() => navigate('/patients')}>
                  Register patient
                </button>
              ) : (
                <button type="button" className="btn yellow w-full" onClick={() => navigate('/attendance')}>
                  Biometric attendance
                </button>
              )}

              {canEmr && allowPatients && (
                <button type="button" className="btn dark-ghost w-full" onClick={() => navigate('/patients')}>
                  Register patient
                </button>
              )}

              {canAppt && (
                <button type="button" className="btn dark-ghost w-full" onClick={() => navigate('/appointments')}>
                  {doctor ? 'My schedule' : 'Book appointment'}
                </button>
              )}

              {canEmr && (
                <button type="button" className="btn dark-ghost w-full" onClick={() => navigate('/attendance')}>
                  Biometric attendance
                </button>
              )}

              {allowReports && (
                <button type="button" className="btn dark-ghost w-full" onClick={() => navigate('/reports')}>
                  Reports &amp; analytics
                </button>
              )}
            </div>
          </div>
        </div>

        {/* Recently Registered Patients (if permitted) */}
        {allowPatients && (
          <div className="mt-8">
            <div className="flex items-baseline justify-between gap-4 mb-3">
              <h2 className="sec-title" style={{ margin: 0 }}>Recently registered patients</h2>
              <Link to="/patients" className="link">
                Open registry <ArrowRight size={14} strokeWidth={1.75} />
              </Link>
            </div>

            {loadingPatients ? (
              <div className="space-y-2">
                <div className="skeleton-mint h-[44px]" />
                <div className="skeleton-mint h-[44px]" />
              </div>
            ) : recentPatients.length === 0 ? (
              <div className="empty-mint space-y-3">
                <p className="text-sm m-0" style={{ color: 'var(--muted)' }}>
                  No patients registered yet.
                </p>
                <Link to="/patients" className="btn">
                  Register patient
                </Link>
              </div>
            ) : (
              <div className="t-wrap">
                <table className="t">
                  <thead>
                    <tr>
                      <th>UHID</th>
                      <th>Patient</th>
                      <th>Gender</th>
                      <th>Phone</th>
                      <th>Status</th>
                    </tr>
                  </thead>
                  <tbody>
                    {recentPatients.slice(0, 5).map((p) => (
                      <tr key={p.id} onClick={() => navigate('/patients')} className="cursor-pointer">
                        <td className="font-mono text-xs">{p.uhid}</td>
                        <td className="font-medium">{p.firstName} {p.lastName}</td>
                        <td style={{ color: 'var(--muted)' }}>{p.gender}</td>
                        <td>{p.phone}</td>
                        <td>
                          <span className={p.status === 'ACTIVE' || !p.status ? 'chip ok' : 'chip warn'}>
                            {p.status ?? 'Active'}
                          </span>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </div>
        )}
      </div>
    </>
  );
}
