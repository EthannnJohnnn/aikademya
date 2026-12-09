import { Navigate, Route, Routes } from "react-router";
import AuthLayout from "../layouts/AuthLayout";
import PlaceholderPage from "../components/ui/PlaceholderPage";
import LoginPage from "../features/auth/pages/LoginPage";
import RegisterPage from "../features/auth/pages/RegisterPage";
import AccountSettingsPage from "../features/account/pages/AccountSettingsPage";
import ProtectedRoute from "../routes/ProtectedRoute";
import DashboardLayout from "../layouts/DashboardLayout";
import DiagnosticQuestionnairePage from "../features/diagnostic/pages/DiagnosticQuestionnairePage";
import DiagnosticResultsPage from "../features/diagnostic/pages/DiagnosticResultsPage";
import DashboardPage from "../features/auth/pages/DashboardPage";
import ModulePage from "../features/modules/pages/ModulePage";
import RecommendedModulesPage from "../features/pathway/pages/RecommendedModulesPage";
import RoleRoute from "../routes/RoleRoute";
import AccessDeniedPage from "../features/auth/pages/AccessDeniedPage";
import { TEACHER, ADMINISTRATOR } from "../features/auth/lib/roleAccess";
import SchoolDashboardPage from "../features/school/pages/SchoolDashboardPage";
import CertificatePage from "../features/certificates/pages/CertificatePage";
import ContentManagementPage from "../features/content-admin/pages/ContentManagementPage";
import PersonalizedPathwayPage from "../features/pathway/pages/PersonalizedPathwayPage";

export default function App() {
  return (
    <Routes>
      <Route element={<AuthLayout />}>
        <Route
          path="/"
          element={<Navigate to="/login" replace />}
        />

        <Route
          path="/login"
          element={<LoginPage />}
        />

        <Route
          path="/register"
          element={<RegisterPage />}
        />

        <Route
          path="/forgot-password"
          element={<PlaceholderPage title="Forgot Password" />}
        />

        <Route
          path="/reset-password"
          element={<PlaceholderPage title="Reset Password" />}
        />
      </Route>

      <Route element={<ProtectedRoute />}>
        <Route element={<DashboardLayout />}>
          <Route element={<RoleRoute roles={[TEACHER]} />}>
            <Route path="/dashboard" element={<DashboardPage />} />
            <Route path="/certificates" element={<CertificatePage />} />
            <Route path="/modules" element={<ModulePage />} />
            <Route path="/modules/:moduleId" element={<ModulePage />} />
            <Route path="/recommended-modules/:resultId" element={<RecommendedModulesPage />} />
            <Route path="/diagnostic" element={<DiagnosticQuestionnairePage />} />
            <Route path="/diagnostic/results/:resultId" element={<DiagnosticResultsPage />} />
            <Route path="/pathway" element={<PersonalizedPathwayPage />} />
            <Route path="/pathway/:resultId" element={<PersonalizedPathwayPage />} />
          </Route>
          <Route element={<RoleRoute roles={[ADMINISTRATOR]} />}>
            <Route path="/admin/dashboard" element={<SchoolDashboardPage />} />
            <Route path="/admin/content" element={<ContentManagementPage />} />
          </Route>
          <Route element={<RoleRoute roles={[TEACHER, ADMINISTRATOR]} />}>
            <Route path="/account" element={<AccountSettingsPage />} />
          </Route>
          <Route path="/access-denied" element={<AccessDeniedPage />} />
        </Route>
      </Route>

      <Route
        path="*"
        element={<Navigate to="/login" replace />}
      />
    </Routes>
  );
}
