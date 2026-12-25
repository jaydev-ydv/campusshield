import { Suspense, lazy } from 'react'
import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom'

import { AuthProvider } from './auth/AuthContext'
import { ErrorBoundary } from './components/ErrorBoundary'
import { ProtectedRoute, PublicOnlyRoute } from './components/ProtectedRoute'
import { AuthLayout } from './components/layout/AppShell'
import { Button } from './components/ui/Button'
import { LoadingState } from './components/ui/Spinner'
import { LoginPage } from './pages/LoginPage'

const AccountPage = lazy(() =>
  import('./pages/AccountPage').then((m) => ({ default: m.AccountPage })),
)
const AnonymousReportPage = lazy(() =>
  import('./pages/AnonymousReportPage').then((m) => ({ default: m.AnonymousReportPage })),
)
const DashboardPage = lazy(() =>
  import('./pages/DashboardPage').then((m) => ({ default: m.DashboardPage })),
)
const EmergencyConfirmationPage = lazy(() =>
  import('./pages/EmergencyConfirmationPage').then((m) => ({
    default: m.EmergencyConfirmationPage,
  })),
)
const IncidentsPage = lazy(() =>
  import('./pages/IncidentsPage').then((m) => ({ default: m.IncidentsPage })),
)
const MyReportsPage = lazy(() =>
  import('./pages/MyReportsPage').then((m) => ({ default: m.MyReportsPage })),
)
const NotificationsPage = lazy(() =>
  import('./pages/NotificationsPage').then((m) => ({ default: m.NotificationsPage })),
)
const ReportConfirmationPage = lazy(() =>
  import('./pages/ReportConfirmationPage').then((m) => ({
    default: m.ReportConfirmationPage,
  })),
)
const ReportDetailPage = lazy(() =>
  import('./pages/ReportDetailPage').then((m) => ({ default: m.ReportDetailPage })),
)
const ReportPage = lazy(() =>
  import('./pages/ReportPage').then((m) => ({ default: m.ReportPage })),
)

function NotFoundPage() {
  return (
    <AuthLayout
      title="Page not found"
      subtitle="That address does not exist in CampusShield."
      footer={
        <Button variant="ghost" onClick={() => window.history.back()}>
          Go back
        </Button>
      }
    >
      <p className="text-ink-600 text-sm">
        Check the address, or return to your overview from the link below.
      </p>
      <div className="mt-4">
        <a href="/dashboard" className="text-brand-700 text-sm font-medium hover:underline">
          Go to my overview
        </a>
      </div>
    </AuthLayout>
  )
}

/** Routes, with the auth-state gate applied per route rather than per page. */
export function AppRoutes() {
  return (
    <Suspense
      fallback={
        <div className="flex min-h-dvh items-center justify-center">
          <LoadingState label="Loading page…" />
        </div>
      }
    >
      <Routes>
        <Route path="/" element={<Navigate to="/dashboard" replace />} />
        <Route
          path="/login"
          element={
            <PublicOnlyRoute>
              <LoginPage />
            </PublicOnlyRoute>
          }
        />
        <Route path="/register" element={<Navigate to="/login" replace />} />
        <Route path="/check-report" element={<AnonymousReportPage />} />
        <Route
          path="/dashboard"
          element={
            <ProtectedRoute>
              <DashboardPage />
            </ProtectedRoute>
          }
        />
        {/* Student-only reporting routes */}
        <Route
          path="/report"
          element={
            <ProtectedRoute allowedRoles={['student']}>
              <ReportPage />
            </ProtectedRoute>
          }
        />
        <Route
          path="/reports"
          element={
            <ProtectedRoute allowedRoles={['student']}>
              <MyReportsPage />
            </ProtectedRoute>
          }
        />
        <Route
          path="/reports/:ref"
          element={
            <ProtectedRoute allowedRoles={['student']}>
              <ReportDetailPage />
            </ProtectedRoute>
          }
        />
        <Route
          path="/report/submitted"
          element={
            <ProtectedRoute allowedRoles={['student']}>
              <ReportConfirmationPage />
            </ProtectedRoute>
          }
        />
        <Route
          path="/emergency/submitted"
          element={
            <ProtectedRoute allowedRoles={['student']}>
              <EmergencyConfirmationPage />
            </ProtectedRoute>
          }
        />
        {/* Staff responder portal (Security, ICC, Admin) */}
        <Route
          path="/incidents"
          element={
            <ProtectedRoute allowedRoles={['security', 'icc', 'admin']}>
              <IncidentsPage />
            </ProtectedRoute>
          }
        />
        <Route
          path="/notifications"
          element={
            <ProtectedRoute>
              <NotificationsPage />
            </ProtectedRoute>
          }
        />
        <Route
          path="/account"
          element={
            <ProtectedRoute>
              <AccountPage />
            </ProtectedRoute>
          }
        />
        <Route path="*" element={<NotFoundPage />} />
      </Routes>
    </Suspense>
  )
}

export default function App() {
  return (
    <ErrorBoundary>
      <AuthProvider>
        <BrowserRouter>
          <AppRoutes />
        </BrowserRouter>
      </AuthProvider>
    </ErrorBoundary>
  )
}
