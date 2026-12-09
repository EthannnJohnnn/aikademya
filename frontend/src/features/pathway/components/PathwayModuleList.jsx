import { Link } from "react-router";
import { ProgressRing } from "../../../components/ui/Visuals";
import PathwayModuleCard from "./PathwayModuleCard";
import "./personalized-pathway.css";

export default function PathwayModuleList({ modules = [], hasResult = false }) {
  if (modules.length === 0) {
    return (
      <div className="pathway-empty" role="status">
        <h2>No pathway assigned yet</h2>
        <p>
          {hasResult
            ? "Your personalized learning pathway will appear here when modules are assigned to this result."
            : "Complete the AI Literacy Diagnostic to generate your prioritized learning pathway."}
        </p>
        {!hasResult ? (
          <Link className="primary-button pathway-empty-cta" to="/diagnostic">
            Take diagnostic
          </Link>
        ) : null}
      </div>
    );
  }
  const completed = modules.filter(module => module.status === "COMPLETED").length;
  const percent = Math.round((completed / modules.length) * 100);
  const allComplete = completed === modules.length;
  return (
    <section className="pathway-list" aria-label="Pathway modules">
      <div className="pathway-progress-summary">
        <div className="pathway-summary-row">
          <div className="pathway-summary-left">
            <ProgressRing value={percent} size={36} strokeWidth={3.8} tone="emerald" />
            <span><strong>{percent}%</strong> · {completed} of {modules.length} modules completed</span>
          </div>
          <span className="pathway-count-chip">{modules.length} steps</span>
        </div>
        <progress aria-label="Pathway completion" max={modules.length} value={completed} />
      </div>
      {allComplete ? <p className="pathway-complete" role="status">You have completed this pathway.</p> : null}
      <ol className="pathway-module-list">
        {modules.map(module => <li key={module.moduleId}><PathwayModuleCard module={module} /></li>)}
      </ol>
    </section>
  );
}
