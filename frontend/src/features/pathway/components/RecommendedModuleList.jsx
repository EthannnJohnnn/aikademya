import ModuleCard from "../../modules/components/ModuleCard";
import "./recommended-modules.css";

export default function RecommendedModuleList({
  modules = [],
  loading = false,
  error = null,
  emptyMessage = "There are no learning modules recommended for these assessment results.",
  onRetry,
}) {
  if (loading) return <p role="status">Loading recommended modules…</p>;

  if (error) {
    return (
      <div role="alert" className="recommendation-error">
        <p>Recommended modules could not be loaded. Please try again.</p>
        {onRetry && <button className="secondary-button" type="button" onClick={onRetry}>Try again</button>}
      </div>
    );
  }

  if (modules.length === 0) {
    return (
      <div className="recommendation-empty" role="status">
        <h2>No recommended modules yet</h2>
        <p>{emptyMessage}</p>
      </div>
    );
  }

  return (
    <div className="recommended-module-grid">
      {modules.map((module) => <ModuleCard key={module.id} module={module} />)}
    </div>
  );
}
