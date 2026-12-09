import { Link } from "react-router";
import { BookOpenIcon } from "../../../components/ui/Icons";

const STATUS_META = {
  COMPLETED: { label: "Completed", className: "is-completed", cta: "Review module" },
  IN_PROGRESS: { label: "In progress", className: "is-in-progress", cta: "Continue learning" },
  NOT_STARTED: { label: "Not started", className: "is-not-started", cta: "Start module" },
};

const COVER_VARIANTS = ["violet", "cobalt", "emerald", "amber", "rose"];

export default function ModuleCard({ module, status = null }) {
  const meta = status ? STATUS_META[status] : null;
  const ctaLabel = meta ? meta.cta : "Open module";
  const coverVariant = COVER_VARIANTS[Math.abs(Number(module?.id) || 0) % COVER_VARIANTS.length];
  const ctaClass = status === "IN_PROGRESS"
    ? "primary-button module-card-cta"
    : "secondary-button module-card-cta";

  return (
    <article className={`settings-card module-catalog-card${status === "IN_PROGRESS" ? " is-featured" : ""}`}>
      <div className="module-card-top">
        <div className={`module-card-cover is-${coverVariant}`}>
          <span className="module-cover-icon" aria-hidden="true">
            <BookOpenIcon size={18} />
          </span>
          {meta && (
            <span className={`module-card-status ${meta.className}`}>
              {meta.label}
            </span>
          )}
        </div>
        <h2>
          <Link to={`/modules/${module.id}`}>{module.title}</Link>
        </h2>
        <p className="module-card-description">
          {module.description?.trim() || "No description available."}
        </p>
      </div>
      <div className="module-card-footer">
        <Link className={ctaClass} to={`/modules/${module.id}`}>
          {ctaLabel} <span aria-hidden="true">→</span>
        </Link>
      </div>
    </article>
  );
}
