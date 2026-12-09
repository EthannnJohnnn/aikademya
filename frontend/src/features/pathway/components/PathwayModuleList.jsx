import PathwayModuleCard from "./PathwayModuleCard";
import "./personalized-pathway.css";

export default function PathwayModuleList({ modules = [] }) {
  if (modules.length === 0) {
    return <div className="pathway-empty" role="status">
      <h2>No pathway assigned yet</h2>
      <p>Your personalized learning pathway will appear here when modules are assigned to this result.</p>
    </div>;
  }
  const completed = modules.filter(module => module.status === "COMPLETED").length;
  const allComplete = completed === modules.length;
  return (
    <section className="pathway-list" aria-label="Pathway modules">
      <div className="pathway-progress-summary">
        <span>{completed} of {modules.length} modules completed</span>
        <progress aria-label="Pathway completion" max={modules.length} value={completed} />
      </div>
      {allComplete ? <p className="pathway-complete" role="status">You have completed this pathway.</p> : null}
      <ol className="pathway-module-list">
        {modules.map(module => <li key={module.moduleId}><PathwayModuleCard module={module} /></li>)}
      </ol>
    </section>
  );
}
