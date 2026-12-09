import { Link } from "react-router";

const STATUS_META = {
  COMPLETED: { label: "Completed", className: "is-completed", cta: "Review module" },
  IN_PROGRESS: { label: "In progress", className: "is-in-progress", cta: "Continue learning" },
  NOT_STARTED: { label: "Not started", className: "is-not-started", cta: "Start module" },
};

export default function ModuleCard({ module, status = null }) {
  const meta = status ? STATUS_META[status] : null;
  const ctaLabel = meta ? meta.cta : "Open module";

  return (
    <article className="settings-card module-catalog-card">
      <div className="module-card-top">
        {meta && (
          <span className={`module-card-status ${meta.className}`}>
            {meta.label}
          </span>
        )}
        <h2>
          <Link to={`/modules/${module.id}`}>{module.title}</Link>
        </h2>
        <p className="module-card-description">
          {module.description?.trim() || "No description available."}
        </p>
      </div>
      <div className="module-card-footer">
        <Link className="secondary-button module-card-cta" to={`/modules/${module.id}`}>
          {ctaLabel} <span aria-hidden="true">→</span>
        </Link>
      </div>
    </article>
  );
}
