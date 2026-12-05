import { useCallback, useEffect, useRef, useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { useAuth } from '../contexts/AuthContext';
import { canAccessRoute, isFeatureEnabled, isSuperAdminRole } from '../lib/roles';
import {
  LayoutDashboard, Users, Calendar, FileText, CreditCard,
  Pill, FlaskConical, Scan, ShoppingCart, BriefcaseMedical,
  UserCheck, Fingerprint, BarChart3, Settings, LogOut, Building2, Crown,
  ChevronLeft, ChevronRight,
} from 'lucide-react';
import { ZaqsaLogo } from './ZaqsaLogo';
import clsx from 'clsx';

const NAV = [
  { label: 'Dashboard',    href: '/dashboard',    icon: LayoutDashboard },
  { label: 'Patients',     href: '/patients',     icon: Users },
  { label: 'Appointments', href: '/appointments', icon: Calendar },
  { label: 'EMR',          href: '/emr',          icon: FileText },
  { label: 'Billing',      href: '/billing',      icon: CreditCard },
  { label: 'IPD',          href: '/ipd',          icon: BriefcaseMedical },
  { label: 'Pharmacy',     href: '/pharmacy',     icon: Pill },
  { label: 'Lab',          href: '/lab',          icon: FlaskConical },
  { label: 'Radiology',    href: '/radiology',    icon: Scan },
  { label: 'Inventory',    href: '/inventory',    icon: ShoppingCart },
  { label: 'HR & Payroll', href: '/hr',           icon: UserCheck },
  { label: 'Attendance',   href: '/attendance',   icon: Fingerprint },
  { label: 'Reports',      href: '/reports',      icon: BarChart3 },
];

const ADMIN_NAV = [
  { label: 'Organisation', href: '/admin/org',    icon: Building2 },
  { label: 'Settings',     href: '/admin',        icon: Settings },
];

const SUPER_ADMIN_NAV = [
  { label: 'Super Admin',  href: '/superadmin',   icon: Crown },
];

export default function AppShell({ children }: { children: React.ReactNode }) {
  const { user, logout, hasRole } = useAuth();
  const location = useLocation();
  const navigate = useNavigate();

  const handleLogout = async () => {
    await logout();
    navigate('/login');
  };

  const isActive = (href: string) =>
    href === '/dashboard' || href === '/admin' || href === '/superadmin'
      ? location.pathname === href
      : location.pathname === href || location.pathname.startsWith(`${href}/`);

  const superAdmin = isSuperAdminRole(user?.roles);

  const visibleTabs = [
    ...(superAdmin ? SUPER_ADMIN_NAV : []),
    ...NAV.filter(
      (item) =>
        canAccessRoute(user?.roles, item.href) &&
        isFeatureEnabled(user?.enabledFeatures, item.href, user?.roles),
    ),
    ...(hasRole('HOSPITAL_ADMIN', 'SUPER_ADMIN') ? ADMIN_NAV : []),
  ];

  const navRef = useRef<HTMLElement>(null);
  const [navScroll, setNavScroll] = useState({ left: false, right: false });

  const syncNavScroll = useCallback(() => {
    const el = navRef.current;
    if (!el) return;
    setNavScroll({
      left: el.scrollLeft > 4,
      right: el.scrollLeft + el.clientWidth < el.scrollWidth - 4,
    });
  }, []);

  useEffect(() => {
    syncNavScroll();
    const el = navRef.current;
    if (!el) return;
    const ro = new ResizeObserver(syncNavScroll);
    ro.observe(el);
    window.addEventListener('resize', syncNavScroll);
    return () => {
      ro.disconnect();
      window.removeEventListener('resize', syncNavScroll);
    };
  }, [syncNavScroll, visibleTabs.length]);

  useEffect(() => {
    const el = navRef.current;
    if (!el) return;
    const activeTab = el.querySelector<HTMLElement>('a.tab.on');
    if (activeTab && el.scrollWidth > el.clientWidth) {
      activeTab.scrollIntoView({ behavior: 'smooth', block: 'nearest', inline: 'center' });
    }
    const timer = window.setTimeout(syncNavScroll, 220);
    return () => window.clearTimeout(timer);
  }, [location.pathname, syncNavScroll]);

  const slideNav = (direction: -1 | 1) => {
    const el = navRef.current;
    if (!el) return;
    el.scrollBy({ left: direction * 240, behavior: 'smooth' });
  };

  const handleNavWheel = (e: React.WheelEvent<HTMLElement>) => {
    const el = navRef.current;
    if (!el || el.scrollWidth <= el.clientWidth) return;
    if (Math.abs(e.deltaY) > Math.abs(e.deltaX)) {
      el.scrollLeft += e.deltaY;
    }
  };

  const todayLabel = new Date().toLocaleDateString('en-IN', {
    weekday: 'short',
    day: '2-digit',
    month: 'short',
    year: 'numeric',
  });

  const primaryRole = (user?.roles ?? [])[0] ?? 'STAFF';

  return (
    <div className="min-h-screen flex flex-col" style={{ background: 'var(--bg)', color: 'var(--ink)' }}>
      {/* Top Dark Green Strip */}
      <div className="strip">
        <div className="strip-inner">
          <span>
            {user?.tenantName ? `${user.tenantName}` : 'ZAQSA Hospital OS'}
            {user?.plan ? ` · ${user.plan}` : ''}
          </span>
          <div className="strip-links">
            <span className="strip-meta">
              {user?.fullName ?? user?.username} · {primaryRole} · {todayLabel}
            </span>
            <Link to="/" className="strip-link">
              Public Portal
            </Link>
            {canAccessRoute(user?.roles, '/emr') && isFeatureEnabled(user?.enabledFeatures, '/emr', user?.roles) && (
              <Link to="/emr" className="strip-link urgent">
                Emergency ↗
              </Link>
            )}
          </div>
        </div>
      </div>

      {/* Main White Navigation Bar */}
      <header className="bar">
        <div className="bar-inner">
          <Link to={superAdmin ? '/superadmin' : '/dashboard'} className="brand-mark">
            <ZaqsaLogo subtitle={superAdmin ? 'Platform Super Admin' : 'Hospital OS'} size="md" />
          </Link>

          <div className="bar-nav-wrap">
            {navScroll.left && (
              <button
                type="button"
                className="nav-slide-btn"
                onClick={() => slideNav(-1)}
                aria-label="Slide navigation left"
                title="Slide left"
              >
                <ChevronLeft size={15} strokeWidth={2} />
              </button>
            )}

            <nav
              ref={navRef}
              aria-label="Primary navigation"
              className="bar-nav"
              onScroll={syncNavScroll}
              onWheel={handleNavWheel}
            >
              {visibleTabs.map((item) => (
                <Link
                  key={item.href}
                  to={item.href}
                  className={clsx('tab', isActive(item.href) && 'on')}
                >
                  <item.icon size={15} strokeWidth={1.75} className="tab-icon" />
                  <span>{item.label}</span>
                </Link>
              ))}
            </nav>

            {navScroll.right && (
              <button
                type="button"
                className="nav-slide-btn"
                onClick={() => slideNav(1)}
                aria-label="Slide navigation right"
                title="Slide right"
              >
                <ChevronRight size={15} strokeWidth={2} />
              </button>
            )}
          </div>

          <div className="bar-right">
            <button
              type="button"
              onClick={handleLogout}
              className="icon-btn"
              title="Sign out"
              aria-label="Sign out"
            >
              <LogOut size={16} strokeWidth={1.75} />
            </button>
          </div>
        </div>
      </header>

      {/* Main Content */}
      <main className="flex-1">{children}</main>
    </div>
  );
}
