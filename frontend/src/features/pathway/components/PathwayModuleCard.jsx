import { Link } from "react-router";

const STATUS_LABELS = {
  NOT_STARTED: "Not Started",
  IN_PROGRESS: "In Progress",
  COMPLETED: "Completed",
};

export default function PathwayModuleCard({ module }) {
  const status = STATUS_LABELS[module.status] || STATUS_LABELS.NOT_STARTED;
  const statusClass = String(module.status || "NOT_STARTED").toLowerCase().replace("_", "-");
  return (
    <article className={"settings-card pathway-step pathway-step--" + statusClass + (module.isNext ? " pathway-step--next" : "")}
      aria-current={module.isNext ? "step" : undefined}>
      <div className="pathway-step-heading">
        <span className="pathway-step-sequence">Step {module.sequenceNumber}</span>
        <span className="pathway-step-status">{status}</span>
      </div>
      <h2><Link to={"/modules/" + module.moduleId}>{module.title}</Link></h2>
      <p>{module.description?.trim() || "No description available."}</p>
      {module.isNext ? <p className="pathway-next-label" role="status">Next learning module</p> : null}
    </article>
  );
}
