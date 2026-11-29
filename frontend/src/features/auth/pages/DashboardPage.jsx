import useAuth from "../hooks/useAuth";

export default function DashboardPage() {
  const { user } = useAuth();
  return (
    <section className="account-section" aria-labelledby="dashboard-title">
      <span className="eyebrow">AIKADEMYA</span>
      <h1 id="dashboard-title">Teacher Dashboard</h1>
      <p className="muted">Welcome, {user.email}.</p>
      <section className="settings-card">
        <h2>Your learning journey</h2>
        <p>Learning modules and progress tracking are coming soon.</p>
      </section>
    </section>
  );
}
