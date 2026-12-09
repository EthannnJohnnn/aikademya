import { Link } from "react-router";
import { BookOpenIcon } from "../../../components/ui/Icons";
import { ModuleIllustration, ProgressRing } from "../../../components/ui/Visuals";

const STATUS_META = {
  COMPLETED: { label: "Completed", className: "is-completed", cta: "Review module", ring: 100, tone: "emerald" },
  IN_PROGRESS: { label: "In progress", className: "is-in-progress", cta: "Continue learning", ring: 50, tone: "emerald" },
  NOT_STARTED: { label: "Not started", className: "is-not-started", cta: "Start module", ring: 0, tone: "muted" },
};

function moduleCode(module) {
  const index = module?.displayOrder ?? module?.id;
  if (typeof index === "number" && Number.isFinite(index) && index > 0) {
    return `Module ${String(index).padStart(2, "0")}`;
  }
  return "Module";
}

export default function ModuleCard({ module, status = null }) {
  const meta = status ? STATUS_META[status] : null;
  const ctaLabel = meta ? meta.cta : "Open module";

  return (
    <article className={`settings-card module-catalog-card${status === "IN_PROGRESS" ? " is-featured" : ""}`}>
      <div className="module-card-top">
        <div className="module-card-banner">
          <ModuleIllustration variant={module?.id ?? 0} />
          <span className="module-banner-badge">{moduleCode(module)}</span>
        </div>

        <div className="module-card-type">
          <span className="module-type-icon" aria-hidden="true">
            <BookOpenIcon size={13} />
          </span>
          <span>Learning module</span>
        </div>

        <h2>
          <Link to={`/modules/${module.id}`}>{module.title}</Link>
        </h2>

        <p className="module-card-description">
          {module.description?.trim() || "No description available."}
        </p>

        <div className="module-card-tags">
          <span className="module-tag-chip">AI literacy</span>
          {meta && (
            <span className={`module-card-status ${meta.className}`}>
              {meta.label}
            </span>
          )}
        </div>
      </div>

      <div className="module-card-footer">
        <div className="module-card-progress">
          {meta ? (
            <>
              <ProgressRing value={meta.ring} size={18} strokeWidth={2.4} tone={meta.tone} />
              <span>{meta.label}</span>
            </>
          ) : (
            <span>Self-paced</span>
          )}
        </div>
        <Link className="secondary-button module-card-cta" to={`/modules/${module.id}`}>
          {ctaLabel}
        </Link>
      </div>
    </article>
  );
}
