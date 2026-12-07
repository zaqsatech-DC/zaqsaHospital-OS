import { Link } from 'react-router-dom';
import PublicShell from '../components/PublicShell';
import { usePublicHospital, usePublicHref } from '../public/usePublicData';
import { ArrowRight, Mail, MapPin, Phone } from 'lucide-react';

export default function PublicContactPage() {
  const pubHref = usePublicHref();
  const { data: hospitalData, isLoading } = usePublicHospital();
  const hospital = hospitalData?.hospital;
  const branches = hospitalData?.branches ?? [];
  const hospitalName = hospital?.name || 'Hospital Care Portal';
  const queueMode = Boolean(hospital?.queueMode);

  const phoneEntries = [
    hospital?.contactPhone ? { label: 'Main Reception', value: hospital.contactPhone } : null,
    hospital?.emergencyPhone ? { label: '24x7 Emergency', value: hospital.emergencyPhone } : null,
    hospital?.bookingPhone ? { label: 'OPD Booking / Token Helpdesk', value: hospital.bookingPhone } : null,
    hospital?.admissionPhone ? { label: 'Admissions & IPD Desk', value: hospital.admissionPhone } : null,
  ].filter(Boolean) as { label: string; value: string }[];

  return (
    <PublicShell>
      <section className="hero">
        <div className="hero-inner">
          <div className="crumb">
            <Link to={pubHref('/')}>Home</Link> / Contact Us
          </div>
          <div className="eyebrow">Hospital Contact</div>
          <h1>Contact {hospitalName}</h1>
          <p>
            {queueMode
              ? 'Reach the hospital reception, check doctor OPD timings, or take an outpatient token online.'
              : 'Reach the hospital reception or choose a doctor to reserve an outpatient slot online.'}
          </p>
        </div>
      </section>

      <div className="page space-y-8">
        {isLoading ? (
          <div className="skeleton-mint h-[180px]" />
        ) : (
          <div className="harbor-split items-start">
            <div className="card space-y-4">
              <h2 className="text-[18px] font-medium m-0">Main hospital contact</h2>

              {!(phoneEntries.length > 0 || hospital?.contactEmail || hospital?.address) && (
                <p className="text-sm m-0 pt-2" style={{ color: 'var(--muted)' }}>
                  Hospital contact details are unavailable right now. Please try again shortly or browse active doctors online.
                </p>
              )}

              {phoneEntries.map((item) => (
                <div key={item.label} className="pt-3 border-t flex items-center gap-3" style={{ borderColor: 'var(--line)' }}>
                  <Phone size={18} style={{ color: 'var(--green-700)' }} />
                  <div>
                    <div className="text-xs" style={{ color: 'var(--muted)' }}>{item.label}</div>
                    <a href={`tel:${item.value}`} className="font-semibold no-underline hover:underline" style={{ color: 'var(--ink)' }}>
                      {item.value}
                    </a>
                  </div>
                </div>
              ))}

              {hospital?.contactEmail && (
                <div className="pt-3 border-t flex items-center gap-3" style={{ borderColor: 'var(--line)' }}>
                  <Mail size={18} style={{ color: 'var(--green-700)' }} />
                  <div>
                    <div className="text-xs" style={{ color: 'var(--muted)' }}>Email</div>
                    <a href={`mailto:${hospital.contactEmail}`} className="font-medium no-underline hover:underline break-all" style={{ color: 'var(--ink)' }}>
                      {hospital.contactEmail}
                    </a>
                  </div>
                </div>
              )}

              {hospital?.address && (
                <div className="pt-3 border-t flex items-start gap-3" style={{ borderColor: 'var(--line)' }}>
                  <MapPin size={18} className="shrink-0 mt-0.5" style={{ color: 'var(--green-700)' }} />
                  <div>
                    <div className="text-xs" style={{ color: 'var(--muted)' }}>Address</div>
                    <div className="text-sm font-medium mt-0.5">{hospital.address}</div>
                  </div>
                </div>
              )}
            </div>

            <aside className="panel-mint space-y-4">
              <span className="tag">{queueMode ? 'OPD Token Queue' : 'Online OPD Booking'}</span>
              <h2 className="text-[18px] font-medium m-0">
                {queueMode ? 'Get an outpatient OPD token' : 'Book an outpatient appointment'}
              </h2>
              <p className="text-[13px] m-0" style={{ color: 'var(--muted)' }}>
                {queueMode
                  ? 'Check doctor OPD timings, join today’s queue online, and track your token live.'
                  : 'View available doctor schedules and book an appointment slot directly online.'}
              </p>
              <Link to={pubHref(queueMode ? '/token' : '/doctors')} className="btn w-full">
                <span>{queueMode ? 'Get a token' : 'Browse doctors & slots'}</span>
                <ArrowRight size={15} strokeWidth={1.75} />
              </Link>
              {queueMode && (
                <Link to={pubHref('/track')} className="btn ghost w-full">
                  Track my token live
                </Link>
              )}
            </aside>
          </div>
        )}

        {branches.length > 0 && (
          <div>
            <h2 className="sec-title">Branch contact directory</h2>
            <div className="harbor-grid-3">
              {branches.map((b) => (
                <div key={b.id} className="card space-y-2">
                  <span className="tag">{b.code}</span>
                  <h3>{b.name}</h3>
                  {(b.address || b.city || b.state || b.pincode) && (
                    <p className="desc">
                      {[b.address, b.city, b.state, b.pincode].filter(Boolean).join(', ')}
                    </p>
                  )}
                  {b.phone && (
                    <div className="text-xs font-medium">
                      Phone: <a href={`tel:${b.phone}`} style={{ color: 'var(--green-700)' }}>{b.phone}</a>
                    </div>
                  )}
                  {b.email && (
                    <div className="text-xs">
                      Email: <a href={`mailto:${b.email}`} style={{ color: 'var(--muted)' }}>{b.email}</a>
                    </div>
                  )}
                </div>
              ))}
            </div>
          </div>
        )}
      </div>
    </PublicShell>
  );
}
