import { Link, Outlet } from "react-router";
import { BrandLogoIcon } from "../components/ui/Icons";

export default function AuthLayout() {
  return (
    <div className="auth-shell">
      <header className="auth-header">
        <Link to="/login" className="brand-lockup">
          <span className="brand-mark">
            <BrandLogoIcon size={24} />
          </span>
          <span className="brand">AIKademya</span>
        </Link>
      </header>

      <main className="auth-main">
        <Outlet />
      </main>
    </div>
  );
}
