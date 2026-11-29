import { Navigate, Route, Routes } from "react-router";
import AuthLayout from "../layouts/AuthLayout";
import PlaceholderPage from "../components/ui/PlaceholderPage";
import LoginPage from "../features/auth/pages/LoginPage";
import AccountSettingsPage from "../features/account/pages/AccountSettingsPage";
import ProtectedRoute from "../routes/ProtectedRoute";
import DashboardLayout from "../layouts/DashboardLayout";
import DiagnosticQuestionnairePage from "../features/diagnostic/pages/DiagnosticQuestionnairePage";
import DashboardPage from "../features/auth/pages/DashboardPage";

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
          element={<PlaceholderPage title="Registration" />}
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
          <Route path="/dashboard" element={<DashboardPage />} />
          <Route path="/account" element={<AccountSettingsPage />} />
          <Route path="/diagnostic" element={<DiagnosticQuestionnairePage />} />
        </Route>
      </Route>

      <Route
        path="*"
        element={<Navigate to="/login" replace />}
      />
    </Routes>
  );
}
