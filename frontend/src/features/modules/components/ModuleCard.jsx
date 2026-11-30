import { Link } from "react-router";

export default function ModuleCard({ module }) {
  return (
    <article className="settings-card">
      <h2><Link to={`/modules/${module.id}`}>{module.title}</Link></h2>
      <p>{module.description?.trim() || "No description available."}</p>
    </article>
  );
}
