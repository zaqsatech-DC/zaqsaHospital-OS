import { Link, useLocation } from 'react-router-dom';
import { useAuth } from '../contexts/AuthContext';
import { ArrowUpRight } from 'lucide-react';
import { ZaqsaLogo } from './ZaqsaLogo';
import clsx from 'clsx';

const PUBLIC_NAV = [
  { label: 'Home',        href: '/' },
  { label: 'About Us',    href: '/about' },
  { label: 'Doctors',     href: '/doctors' },
  { label: 'Departments', href: '/departments' },
  { label: 'Book Online', href: '/book' },
];

export default function PublicShell({ children }: { children: React.ReactNode }) {
  const { user } = useAuth();
  const location = useLocation();

  const isActive = (href: string) =>
    href === '/'
      ? location.pathname === '/'
      : location.pathname === href || location.pathname.startsWith(`${href}/`);

  return (
    <div className="min-h-screen flex flex-col" style={{ background: 'var(--bg)', color: 'var(--ink)' }}>
      {/* Top Dark Green Strip */}
      <div className="strip">
        <div className="strip-inner">
          <span>ZAQSA Hospital · Public Care Portal</span>
          <div className="strip-links">
            <Link to="/about" className="strip-link">
              Hospital info
            </Link>
            <Link to={user ? '/dashboard' : '/login'} className="strip-link">
              {user ? 'Staff dashboard' : 'Staff login'}
            </Link>
            <Link to="/book" className="strip-link">
              Book appointment ↗
            </Link>
          </div>
        </div>
      </div>

      {/* Main White Navigation Bar */}
      <header className="bar">
        <div className="bar-inner">
          <Link to="/" className="brand-mark">
            <ZaqsaLogo subtitle="Outpatient & Hospital Care" size="md" />
          </Link>

          <nav aria-label="Public hospital navigation" className="bar-nav">
            {PUBLIC_NAV.map((item) => (
              <Link
                key={item.href}
                to={item.href}
                className={clsx('tab', isActive(item.href) && 'on')}
              >
                {item.label}
              </Link>
            ))}
          </nav>

          <div className="bar-right">
            <Link to="/book" className="btn">
              <span>Book appointment</span>
              <ArrowUpRight size={15} strokeWidth={1.75} />
            </Link>
          </div>
        </div>
      </header>

      <main className="flex-1">{children}</main>

      {/* Dark Green Footer */}
      <footer className="site-footer">
        <div className="footer-inner">
          <div className="footer-grid">
            <div>
              <div className="footer-title">ZAQSA Hospital</div>
              <p className="text-[13px] max-w-sm" style={{ color: 'rgba(255, 255, 255, 0.78)' }}>
                Explore hospital departments, view active consultant doctors and reserve outpatient slots online.
              </p>
            </div>

            <div>
              <div className="footer-heading">Find care</div>
              <div>
                <Link to="/doctors" className="footer-link">Our Doctors</Link>
                <Link to="/departments" className="footer-link">Departments</Link>
                <Link to="/book" className="footer-link">Book Appointment</Link>
              </div>
            </div>

            <div>
              <div className="footer-heading">Hospital &amp; Portal</div>
              <div>
                <Link to="/about" className="footer-link">About Us</Link>
                <Link to={user ? '/dashboard' : '/login'} className="footer-link">
                  {user ? 'Staff Dashboard' : 'Staff Login'}
                </Link>
              </div>
            </div>
          </div>

          <div className="footer-bottom">
            <span>ZAQSA Hospital OS · Public Patient Portal</span>
            <span>© 2026 ZAQSA Hospital</span>
          </div>
        </div>
      </footer>
    </div>
  );
}
