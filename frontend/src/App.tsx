import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { BrowserRouter, Routes, Route, Navigate, Link } from 'react-router-dom';
import { AuthProvider, useAuth } from './contexts/AuthContext';
import ProtectedRoute from './components/ProtectedRoute';
import AppShell from './components/AppShell';
import PublicHomePage from './pages/PublicHomePage';
import PublicAboutPage from './pages/PublicAboutPage';
import PublicDoctorsPage from './pages/PublicDoctorsPage';
import PublicDepartmentsPage from './pages/PublicDepartmentsPage';
import LoginPage from './pages/LoginPage';
import PublicBookPage from './pages/PublicBookPage';
import DashboardPage from './pages/DashboardPage';
import PatientsPage from './pages/PatientsPage';
import AppointmentsPage from './pages/AppointmentsPage';
import EmrPage from './pages/EmrPage';
import BillingPage from './pages/BillingPage';
import IpdPage from './pages/IpdPage';
import PharmacyPage from './pages/PharmacyPage';
import LabPage from './pages/LabPage';
import RadiologyPage from './pages/RadiologyPage';
import InventoryPage from './pages/InventoryPage';
import HrPage from './pages/HrPage';
import ReportsPage from './pages/ReportsPage';
import OrgManagementPage from './pages/OrgManagementPage';
import AdminSettingsPage from './pages/AdminSettingsPage';
import SuperAdminPage from './pages/SuperAdminPage';
import { canAccessRoute, isFeatureEnabled, isSuperAdminRole } from './lib/roles';
import { ShieldAlert, Lock } from 'lucide-react';
import './index.css';

const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      staleTime: 30_000,
      retry: 1,
    },
  },
});

function RoleGuard({ path, children }: { path: string; children: React.ReactNode }) {
  const { user } = useAuth();
  const backTarget = isSuperAdminRole(user?.roles) ? '/superadmin' : '/dashboard';

  if (!canAccessRoute(user?.roles, path)) {
    return (
      <div className="page max-w-lg mx-auto mt-10">
        <div className="card text-center space-y-3">
          <ShieldAlert className="w-8 h-8 mx-auto" style={{ color: 'var(--warn-fg)' }} />
          <h2 className="text-lg font-medium m-0">Access restricted</h2>
          <p className="text-sm m-0" style={{ color: 'var(--muted)' }}>
            Your role ({(user?.roles ?? []).join(', ') || 'USER'}) does not have permission to access <span className="font-mono">{path}</span>.
          </p>
          <Link to={backTarget} className="btn inline-flex justify-center">
            Back to Home
          </Link>
        </div>
      </div>
    );
  }

  if (!isFeatureEnabled(user?.enabledFeatures, path, user?.roles)) {
    return (
      <div className="page max-w-lg mx-auto mt-10">
        <div className="card text-center space-y-3">
          <Lock className="w-8 h-8 mx-auto" style={{ color: 'var(--warn-fg)' }} />
          <h2 className="text-lg font-medium m-0">Module disabled by subscription</h2>
          <p className="text-sm m-0" style={{ color: 'var(--muted)' }}>
            <span className="font-mono">{path}</span> is currently disabled for {user?.tenantName || 'your hospital'} ({user?.plan || 'STARTER'}). Contact ZAQSA Super Admin to enable this module.
          </p>
          <Link to={backTarget} className="btn inline-flex justify-center">
            Back to Dashboard
          </Link>
        </div>
      </div>
    );
  }

  return <>{children}</>;
}

function DefaultRedirect() {
  const { user } = useAuth();
  return <Navigate to={isSuperAdminRole(user?.roles) ? '/superadmin' : '/dashboard'} replace />;
}

function AppRoutes() {
  return (
    <Routes>
      {/* Public Hospital Website Routes */}
      <Route path="/" element={<PublicHomePage />} />
      <Route path="/about" element={<PublicAboutPage />} />
      <Route path="/doctors" element={<PublicDoctorsPage />} />
      <Route path="/doctors/:id" element={<PublicDoctorsPage />} />
      <Route path="/departments" element={<PublicDepartmentsPage />} />
      <Route path="/book" element={<PublicBookPage />} />
      <Route path="/login" element={<LoginPage />} />

      {/* Protected Staff & Super Admin OS Routes */}
      <Route element={<ProtectedRoute />}>
        <Route
          path="/*"
          element={
            <AppShell>
              <Routes>
                <Route path="superadmin"   element={<RoleGuard path="/superadmin"><SuperAdminPage /></RoleGuard>} />
                <Route path="dashboard"    element={<DashboardPage />} />
                <Route path="patients"     element={<RoleGuard path="/patients"><PatientsPage /></RoleGuard>} />
                <Route path="appointments" element={<RoleGuard path="/appointments"><AppointmentsPage /></RoleGuard>} />
                <Route path="emr"          element={<RoleGuard path="/emr"><EmrPage /></RoleGuard>} />
                <Route path="billing"      element={<RoleGuard path="/billing"><BillingPage /></RoleGuard>} />
                <Route path="ipd"          element={<RoleGuard path="/ipd"><IpdPage /></RoleGuard>} />
                <Route path="pharmacy"     element={<RoleGuard path="/pharmacy"><PharmacyPage /></RoleGuard>} />
                <Route path="lab"          element={<RoleGuard path="/lab"><LabPage /></RoleGuard>} />
                <Route path="radiology"    element={<RoleGuard path="/radiology"><RadiologyPage /></RoleGuard>} />
                <Route path="inventory"    element={<RoleGuard path="/inventory"><InventoryPage /></RoleGuard>} />
                <Route path="hr"           element={<RoleGuard path="/hr"><HrPage /></RoleGuard>} />
                <Route path="attendance"   element={<RoleGuard path="/attendance"><HrPage initialTab="attendance" /></RoleGuard>} />
                <Route path="reports"      element={<RoleGuard path="/reports"><ReportsPage /></RoleGuard>} />
                <Route path="admin/org"    element={<RoleGuard path="/admin/org"><OrgManagementPage /></RoleGuard>} />
                <Route path="admin"        element={<RoleGuard path="/admin"><AdminSettingsPage /></RoleGuard>} />
                <Route path="*"            element={<DefaultRedirect />} />
              </Routes>
            </AppShell>
          }
        />
      </Route>
    </Routes>
  );
}

export default function App() {
  return (
    <QueryClientProvider client={queryClient}>
      <AuthProvider>
        <BrowserRouter>
          <AppRoutes />
        </BrowserRouter>
      </AuthProvider>
    </QueryClientProvider>
  );
}
