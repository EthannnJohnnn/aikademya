import { Link } from "react-router";
import { progressSummary, statusLabels } from "../lib/teacherProgress";

export default function ProgressOverview({ modules }) {
  const summary = progressSummary(modules);
  return <>
    <section className="settings-card progress-summary" aria-labelledby="progress-summary-title">
      <h2 id="progress-summary-title">Your learning progress</h2>
      <p><strong>{summary.percentage}%</strong> complete · {summary.completed} of {summary.total} tracked modules completed</p>
      <progress max="100" value={summary.percentage} aria-label="Overall module completion" />
      <p className="muted">Completion is based on your recorded module statuses. Untracked catalog modules are not included.</p>
      <dl className="progress-counts">
        <div><dt>Not started</dt><dd>{summary.notStarted}</dd></div>
        <div><dt>In progress</dt><dd>{summary.inProgress}</dd></div>
        <div><dt>Completed</dt><dd>{summary.completed}</dd></div>
      </dl>
    </section>
    {modules.length === 0 ? <section className="settings-card" role="status">
      <h2>No recorded progress yet</h2>
      <p>Your modules will appear here once progress has been recorded.</p>
      <Link to="/modules">Explore available modules</Link>
    </section> : <section aria-labelledby="tracked-modules-title">
      <h2 id="tracked-modules-title">Your tracked modules</h2>
      <ul className="progress-modules">{modules.map(row => <li key={row.moduleId} className="settings-card">
        <div className="progress-module-heading"><h3>{row.title}</h3><span className={`progress-status progress-status-${row.status.toLowerCase()}`}>{statusLabels[row.status]}</span></div>
        <p className="muted">{row.updatedAt
          ? <>Progress updated <time dateTime={row.updatedAt}>{new Date(row.updatedAt).toLocaleString()}</time></>
          : "No update time recorded"}</p>
        <Link to={`/modules/${row.moduleId}`}>{row.status === "COMPLETED" ? "Review module" : row.status === "IN_PROGRESS" ? "Continue module" : "View module"}</Link>
      </li>)}</ul>
    </section>}
  </>;
}
