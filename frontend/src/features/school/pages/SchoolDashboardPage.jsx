import "./school-dashboard.css";

export function SchoolDashboardHeader({ schoolName = "Your school", preview = false }) {
  return (
    <header className="school-heading">
      <div>
        <span className="eyebrow">SCHOOL ADMINISTRATION</span>
        <h1>School Dashboard</h1>
        <p>A shared view of your teachers’ learning journey.</p>
      </div>
      <div className="school-identity">
        <span className="school-monogram" aria-hidden="true">S</span>
        <div><strong>{schoolName}</strong><span>{preview ? "Demonstration school" : "School overview"}</span></div>
      </div>
    </header>
  );
}

export function DashboardMessage({ kind = "unavailable", onRetry }) {
  const messages = {
    unavailable: ["Your school overview is on its way", "School reporting is not connected yet. Teacher records and learning progress will appear here once it is available."],
    empty: ["Your school’s learning journey starts here", "There are no teachers to display yet. Assigned teachers will appear here when school data is available."],
    error: ["We couldn’t load the school overview", "Please try again. Your teachers’ progress has not been changed."],
    loading: ["Loading your school overview", "Gathering teacher progress and learning activity…"],
  };
  const [title, description] = messages[kind] || messages.unavailable;
  return (
    <section className="school-state" role={kind === "error" ? "alert" : "status"} aria-busy={kind === "loading"}>
      <span className="school-state-symbol" aria-hidden="true">{kind === "error" ? "!" : kind === "loading" ? "…" : "◇"}</span>
      <h2>{title}</h2><p>{description}</p>
      {kind === "error" && onRetry && <button className="primary-button" onClick={onRetry}>Try again</button>}
    </section>
  );
}

export default function SchoolDashboardPage() {
  return (
    <div className="school-dashboard">
      <SchoolDashboardHeader />
      <DashboardMessage />
    </div>
  );
}
