import { Outlet } from "react-router";
import useAuth from "../features/auth/hooks/useAuth";
import { hasAnyRole } from "../features/auth/lib/roleAccess";
import AccessDeniedPage from "../features/auth/pages/AccessDeniedPage";

// Nest beneath ProtectedRoute, which verifies that a session exists first.
export default function RoleRoute({ roles }) {
  const { user } = useAuth();
  return hasAnyRole(user, roles) ? <Outlet /> : <AccessDeniedPage />;
}
