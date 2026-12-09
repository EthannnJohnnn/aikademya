import { useEffect, useId, useRef, useState } from "react";
import { Link, NavLink, Outlet, useLocation, useNavigate } from "react-router";
import useAuth from "../features/auth/hooks/useAuth";
import { errorMessage } from "../lib/apiClient";
import { ADMINISTRATOR, TEACHER, homeFor, navigationFor } from "../features/auth/lib/roleAccess";
import {
  BrandLogoIcon,
  CloseIcon,
  LogoutIcon,
  MenuIcon,
  NavRouteIcon,
} from "../components/ui/Icons";

function userInitials(fullName, email) {
  if (typeof fullName === "string" && fullName.trim()) {
    const words = fullName.trim().split(/\s+/).filter(Boolean);
    if (words.length >= 2) return `${words[0][0]}${words[words.length - 1][0]}`.toUpperCase();
    return words[0].slice(0, 2).toUpperCase();
  }
  if (typeof email !== "string" || !email.trim()) return "AI";
  const local = email.trim().split("@")[0] || "";
  const parts = local.split(/[._-]+/).filter(Boolean);
  if (parts.length >= 2) return `${parts[0][0]}${parts[1][0]}`.toUpperCase();
  return local.slice(0, 2).toUpperCase() || "AI";
}

function roleSummary(roles) {
  if (!Array.isArray(roles) || !roles.length) return "Unassigned";
  return roles.filter(role => typeof role === "string").join(" · ") || "Member";
}

function pageHeadingFor(pathname) {
  if (pathname.startsWith("/admin/content")) {
    return ["Content Studio", "Author modules, lessons, scenarios, and competency mappings"];
  }
  if (pathname.startsWith("/admin/dashboard")) {
    return ["School Overview", "Monitor teacher progress and school-wide completion"];
  }
  if (pathname.startsWith("/modules")) {
    return ["Learning Modules", "Self-paced lessons and classroom AI scenarios"];
  }
  if (pathname.startsWith("/diagnostic")) {
    return ["AI Literacy Diagnostic", "Assess competencies and generate your learning pathway"];
  }
  if (pathname.startsWith("/pathway")) {
    return ["Learning Pathway", "Follow your personalized module sequence"];
  }
  if (pathname.startsWith("/certificates")) {
    return ["Certificates", "Issue and download verified training certificates"];
  }
  if (pathname.startsWith("/account")) {
    return ["Account Settings", "Profile details and assigned roles"];
  }
  return ["Teacher Dashboard", "Track modules, competencies, and certificates"];
}

function SidebarLinks({ items, onNavigate }) {
  const accountItem = items.find(item => item.path === "/account");
  const primaryItems = items.filter(item => item.path !== "/account");
  const teacherItems = primaryItems.filter(item => item.roles.includes(TEACHER) && !item.roles.includes(ADMINISTRATOR));
  const adminItems = primaryItems.filter(item => item.roles.includes(ADMINISTRATOR) && !item.roles.includes(TEACHER));
  const showGroups = teacherItems.length > 0 && adminItems.length > 0;

  function renderNavLink(item) {
    return (
      <NavLink
        key={item.path}
        to={item.path}
        className={({ isActive }) => `sidebar-nav-link${isActive ? " is-active" : ""}`}
        onClick={onNavigate}
      >
        <NavRouteIcon path={item.path} size={16} />
        <span>{item.label}</span>
      </NavLink>
    );
  }

  return (
    <nav className="sidebar-nav" aria-label="Account navigation">
      <div className="sidebar-nav-main">
        {showGroups ? (
          <>
            <p className="sidebar-group-label">Teacher</p>
            {teacherItems.map(renderNavLink)}
            <p className="sidebar-group-label">Administration</p>
            {adminItems.map(renderNavLink)}
          </>
        ) : (
          primaryItems.map(renderNavLink)
        )}
      </div>

      {accountItem && (
        <div className="sidebar-nav-footer">
          {renderNavLink(accountItem)}
        </div>
      )}
    </nav>
  );
}

export default function DashboardLayout() {
  const { user, logout } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [pending, setPending] = useState(false);
  const [error, setError] = useState("");
  const [drawerOpen, setDrawerOpen] = useState(false);
  const drawerRef = useRef(null);
  const drawerId = useId();

  const items = navigationFor(user);
  const [topTitle, topSubtitle] = pageHeadingFor(location.pathname);

  useEffect(() => {
    const dialog = drawerRef.current;
    if (!dialog) return;
    if (drawerOpen) {
      if (!dialog.open && typeof dialog.showModal === "function") {
        dialog.showModal();
      }
    } else if (dialog.open && typeof dialog.close === "function") {
      dialog.close();
    }
  }, [drawerOpen]);

  async function handleLogout() {
    if (pending) return;
    setPending(true);
    setError("");
    setDrawerOpen(false);
    try {
      await logout();
      navigate("/login", { replace: true });
    } catch (failure) {
      setError(`${errorMessage(failure, "session")} Sign-out was not confirmed. Please try again.`);
    } finally {
      setPending(false);
    }
  }

  return (
    <div className="dashboard-shell">
      {/* Persistent Desktop Sidebar */}
      <aside className="app-sidebar" aria-label="Sidebar">
        <div className="sidebar-top">
          <Link to={homeFor(user)} className="brand-lockup">
            <span className="brand-mark">
              <BrandLogoIcon size={24} />
            </span>
            <span className="brand-text">
              <span className="brand">AIKademya</span>
              <span className="brand-caption">Educator AI Literacy</span>
            </span>
          </Link>
          <SidebarLinks items={items} />
        </div>

        <div className="sidebar-bottom">
          <button
            type="button"
            className="sidebar-logout-button"
            onClick={handleLogout}
            disabled={pending}
          >
            <LogoutIcon size={16} />
            <span>{pending ? "Signing out…" : "Logout"}</span>
          </button>
        </div>
      </aside>

      {/* Mobile Navigation Drawer (<dialog>) */}
      <dialog
        ref={drawerRef}
        id={drawerId}
        className="mobile-drawer-dialog"
        aria-label="Navigation menu"
        onCancel={event => {
          event.preventDefault();
          setDrawerOpen(false);
        }}
        onClick={event => {
          if (event.target === drawerRef.current) setDrawerOpen(false);
        }}
      >
        <div className="mobile-drawer-sheet">
          <div className="mobile-drawer-header">
            <Link to={homeFor(user)} className="brand-lockup" onClick={() => setDrawerOpen(false)}>
              <span className="brand-mark">
                <BrandLogoIcon size={24} />
              </span>
              <span className="brand">AIKademya</span>
            </Link>
            <button
              type="button"
              className="icon-button"
              aria-label="Close navigation menu"
              autoFocus
              onClick={() => setDrawerOpen(false)}
            >
              <CloseIcon size={16} />
            </button>
          </div>
          <SidebarLinks items={items} onNavigate={() => setDrawerOpen(false)} />
          <div className="sidebar-bottom">
            <button
              type="button"
              className="sidebar-logout-button"
              onClick={handleLogout}
              disabled={pending}
            >
              <LogoutIcon size={16} />
              <span>{pending ? "Signing out…" : "Logout"}</span>
            </button>
          </div>
        </div>
      </dialog>

      {/* Right Workspace Column */}
      <div className="dashboard-workspace">
        <header className="dashboard-topbar">
          <div className="topbar-left">
            <button
              type="button"
              className="icon-button mobile-menu-trigger"
              aria-label="Open navigation menu"
              aria-expanded={drawerOpen}
              aria-controls={drawerId}
              onClick={() => setDrawerOpen(true)}
            >
              <MenuIcon size={18} />
            </button>
            <div className="topbar-heading">
              <strong className="topbar-title">{topTitle}</strong>
              <span className="topbar-subtitle">{topSubtitle}</span>
            </div>
          </div>

          <div className="topbar-user">
            <span className="topbar-avatar" aria-hidden="true">
              {userInitials(user.fullName, user.email)}
            </span>
            <div className="topbar-user-meta">
              <span className="user-email">{user.fullName || user.email}</span>
              <span className="topbar-user-role">{roleSummary(user.roles)}</span>
            </div>
          </div>
        </header>

        <main className="dashboard-main">
          {error && (
            <div role="alert" className="message message-error">
              {error}
            </div>
          )}
          <span className="sr-only" role="status">
            {pending ? "Signing out. Please wait." : ""}
          </span>
          <Outlet />
        </main>
      </div>
    </div>
  );
}
