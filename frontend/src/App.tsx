import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import { ToastProvider } from './contexts/ToastProvider';
import { AuthProvider } from './contexts/AuthProvider';
import { AppLayout } from './components/AppLayout';
import { ProtectedRoute } from './components/ProtectedRoute';
import { HomePage } from './pages/public/HomePage';
import { JobDetailPage } from './pages/public/JobDetailPage';
import { RegisterPage } from './pages/auth/RegisterPage';
import { VerifyEmailPage } from './pages/auth/VerifyEmailPage';
import { LoginPage } from './pages/auth/LoginPage';
import { ForgotPasswordPage } from './pages/auth/ForgotPasswordPage';
import { ResetPasswordPage } from './pages/auth/ResetPasswordPage';
import { CandidateProfilePage } from './pages/candidate/CandidateProfilePage';
import { CandidateCvPage } from './pages/candidate/CandidateCvPage';
import { CandidateApplicationsPage } from './pages/candidate/CandidateApplicationsPage';
import { NotificationsPage } from './pages/shared/NotificationsPage';
import { EmployerJobComposePage } from './pages/employer/EmployerJobComposePage';
import { EmployerJobsAndApplicationsPage } from './pages/employer/EmployerJobsAndApplicationsPage';
import { EmployerCandidateSuggestionsPage } from './pages/employer/EmployerCandidateSuggestionsPage';
import { AdminJobModerationPage } from './pages/admin/AdminJobModerationPage';
import { AdminDashboardPage } from './pages/admin/AdminDashboardPage';

export default function App() {
  return (
    <BrowserRouter>
      <ToastProvider>
        <AuthProvider>
          <Routes>
            <Route element={<AppLayout />}>
              {/* Public & Guest */}
              <Route path="/" element={<HomePage />} />
              <Route path="/jobs/:jobId" element={<JobDetailPage />} />
              <Route path="/register" element={<RegisterPage />} />
              <Route path="/verify-email" element={<VerifyEmailPage />} />
              <Route path="/login" element={<LoginPage />} />
              <Route path="/forgot-password" element={<ForgotPasswordPage />} />
              <Route path="/reset-password" element={<ResetPasswordPage />} />

              {/* Shared Authenticated */}
              <Route
                path="/notifications"
                element={
                  <ProtectedRoute>
                    <NotificationsPage />
                  </ProtectedRoute>
                }
              />

              {/* Candidate */}
              <Route
                path="/candidate/profile"
                element={
                  <ProtectedRoute allowedRoles={['CANDIDATE']}>
                    <CandidateProfilePage />
                  </ProtectedRoute>
                }
              />
              <Route
                path="/candidate/cvs"
                element={
                  <ProtectedRoute allowedRoles={['CANDIDATE']}>
                    <CandidateCvPage />
                  </ProtectedRoute>
                }
              />
              <Route
                path="/candidate/applications"
                element={
                  <ProtectedRoute allowedRoles={['CANDIDATE']}>
                    <CandidateApplicationsPage />
                  </ProtectedRoute>
                }
              />

              {/* Employer */}
              <Route
                path="/employer/jobs"
                element={
                  <ProtectedRoute allowedRoles={['EMPLOYER']}>
                    <EmployerJobsAndApplicationsPage />
                  </ProtectedRoute>
                }
              />
              <Route
                path="/employer/jobs/new"
                element={
                  <ProtectedRoute allowedRoles={['EMPLOYER']}>
                    <EmployerJobComposePage />
                  </ProtectedRoute>
                }
              />
              <Route
                path="/employer/jobs/:jobId/edit"
                element={
                  <ProtectedRoute allowedRoles={['EMPLOYER']}>
                    <EmployerJobComposePage />
                  </ProtectedRoute>
                }
              />
              <Route
                path="/employer/jobs/:jobId/suggestions"
                element={
                  <ProtectedRoute allowedRoles={['EMPLOYER']}>
                    <EmployerCandidateSuggestionsPage />
                  </ProtectedRoute>
                }
              />

              {/* Admin */}
              <Route
                path="/admin/jobs"
                element={
                  <ProtectedRoute allowedRoles={['ADMIN']}>
                    <AdminJobModerationPage />
                  </ProtectedRoute>
                }
              />
              <Route
                path="/admin/dashboard"
                element={
                  <ProtectedRoute allowedRoles={['ADMIN']}>
                    <AdminDashboardPage />
                  </ProtectedRoute>
                }
              />

              <Route path="*" element={<Navigate to="/" replace />} />
            </Route>
          </Routes>
        </AuthProvider>
      </ToastProvider>
    </BrowserRouter>
  );
}
