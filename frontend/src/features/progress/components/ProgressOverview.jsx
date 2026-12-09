import { Link } from "react-router";
import { ModuleIllustration, ProgressRing } from "../../../components/ui/Visuals";
import { progressSummary, statusLabels } from "../lib/teacherProgress";

const STATUS_RING = {
  COMPLETED: { value: 100, tone: "emerald" },
  IN_PROGRESS: { value: 55, tone: "emerald" },
  NOT_STARTED: { value: 0, tone: "muted" },
};

export default function ProgressOverview({ modules }) {
  const summary = progressSummary(modules);
  const nextActive = modules.find(row => row.status === "IN_PROGRESS") || modules.find(row => row.status === "NOT_STARTED");

  return (
    <>
      {/* Trenning-style soft mint callout banner */}
      <div className="progress-mint-banner">
        <span className="progress-mint-tag">Path</span>
        <p>
          {nextActive
            ? <>Ready to keep going? Resume <strong>{nextActive.title}</strong> to move closer to your certificate.</>
            : <>Keep building your classroom AI skills across self-paced modules and scenarios.</>}
        </p>
        <Link to={nextActive ? `/modules/${nextActive.moduleId}` : "/modules"} className="progress-mint-link">
          {nextActive ? "Continue now →" : "Browse catalog →"}
        </Link>
      </div>

      {/* Trenning-style overview strip with circular SVG progress ring + 3 tricolor KPI chips */}
      <section className="settings-card progress-summary" aria-labelledby="progress-summary-title">
        <div className="progress-summary-top">
          <div className="progress-ring-hero">
            <ProgressRing value={summary.percentage} size={52} strokeWidth={5} tone="emerald" />
            <div>
              <h2 id="progress-summary-title">Your learning progress</h2>
              <p className="progress-summary-stat">
                <strong>{summary.percentage}%</strong> complete · {summary.completed} of {summary.total} tracked modules completed
              </p>
            </div>
          </div>

          <dl className="progress-counts">
            <div className="progress-kpi is-neutral">
              <dt>Not started</dt>
              <dd>{summary.notStarted}</dd>
            </div>
            <div className="progress-kpi is-amber">
              <dt>In progress</dt>
              <dd>{summary.inProgress}</dd>
            </div>
            <div className="progress-kpi is-emerald">
              <dt>Completed</dt>
              <dd>{summary.completed}</dd>
            </div>
          </dl>
        </div>

        <progress max="100" value={summary.percentage} aria-label="Overall module completion" />
        <p className="muted">Completion is based on your recorded module statuses. Untracked catalog modules are not included.</p>
      </section>

      {modules.length === 0 ? (
        <section className="settings-card progress-empty-card" role="status">
          <h2>No recorded progress yet</h2>
          <p className="muted">Your modules will appear here once progress has been recorded.</p>
          <Link className="primary-button" to="/modules">Explore available modules</Link>
        </section>
      ) : (
        <section className="tracked-modules-section" aria-labelledby="tracked-modules-title">
          <div className="tracked-section-header">
            <h2 id="tracked-modules-title">Your tracked modules</h2>
            <Link to="/modules" className="tracked-view-all">View all</Link>
          </div>
          <ul className="progress-modules">
            {modules.map(row => {
              const ring = STATUS_RING[row.status] || STATUS_RING.NOT_STARTED;
              return (
                <li key={row.moduleId} className="settings-card progress-module-row">
                  <div className="progress-row-thumb" aria-hidden="true">
                    <ModuleIllustration variant={row.moduleId} />
                  </div>
                  <div className="progress-row-main">
                    <div className="progress-module-heading">
                      <h3>{row.title}</h3>
                      <span className={`progress-status progress-status-${row.status.toLowerCase()}`}>
                        {statusLabels[row.status]}
                      </span>
                    </div>
                    <p className="muted">
                      {row.updatedAt
                        ? <>Progress updated <time dateTime={row.updatedAt}>{new Date(row.updatedAt).toLocaleString()}</time></>
                        : "No update time recorded"}
                    </p>
                  </div>
                  <div className="progress-row-actions">
                    <span className="progress-row-ring" aria-hidden="true">
                      <ProgressRing value={ring.value} size={22} strokeWidth={2.6} tone={ring.tone} />
                    </span>
                    <Link to={`/modules/${row.moduleId}`}>
                      {row.status === "COMPLETED" ? "Review module" : row.status === "IN_PROGRESS" ? "Continue module" : "View module"}
                    </Link>
                  </div>
                </li>
              );
            })}
          </ul>
        </section>
      )}
    </>
  );
}
