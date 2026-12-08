import { useEffect, useState } from "react";
import { Link, useParams } from "react-router";
import { getModule, getModules } from "../api/moduleApi";
import ModuleCard from "../components/ModuleCard";
import LessonViewer from "../components/LessonViewer";
import useAuth from "../../auth/hooks/useAuth";
import "./modules.css";

function ModuleContent({ id }) {
  const [result, setResult] = useState({});
  const [attempt, setAttempt] = useState(0);
  useEffect(() => {
    const controller = new AbortController();
    const pending = id ? getModule(id, controller.signal) : getModules(controller.signal);
    pending.then(data => {
      if (!controller.signal.aborted) setResult({ data });
    }).catch(error => {
      if (!controller.signal.aborted) setResult({ error });
    });
    return () => controller.abort();
  }, [id, attempt]);

  if (result.error) {
    if (id && result.error.status === 404) {
      return (
        <div className="settings-card module-state-card" role="status">
          <h1>Module not found</h1>
          <p className="muted">This learning module may have been removed or is no longer available.</p>
          <Link className="secondary-button module-state-link" to="/modules">Return to module catalog</Link>
        </div>
      );
    }
    return (
      <div className="settings-card module-state-card" role="alert">
        <p className="message message-error module-state-error">Unable to load module information.</p>
        <button className="secondary-button" type="button" onClick={() => {
          setResult({});
          setAttempt(value => value + 1);
        }}>Try again</button>
      </div>
    );
  }
  if (!result.data) {
    return (
      <div className="settings-card module-state-card" role="status">
        <p className="muted">Loading module information…</p>
      </div>
    );
  }
  if (id) {
    return (
      <div className="module-detail-stack">
        <article className="settings-card module-hero">
          <span className="eyebrow">LEARNING MODULE</span>
          <h1>{result.data.title}</h1>
          <p className="module-description">{result.data.description?.trim() || "No description available."}</p>
        </article>
        <LessonViewer moduleId={id} />
      </div>
    );
  }
  if (!result.data.length) {
    return (
      <div className="settings-card module-state-card">
        <p className="muted">No modules are available yet.</p>
      </div>
    );
  }
  const modules = [...result.data].sort((a, b) => a.title.localeCompare(b.title) || a.id - b.id);
  return <div className="module-grid">{modules.map(module => <ModuleCard key={module.id} module={module} />)}</div>;
}

export default function ModulePage() {
  const { moduleId } = useParams();
  const { user } = useAuth();
  return <section className="account-section module-page">
    {moduleId ? (
      <div className="module-breadcrumb">
        <Link className="module-back-link" to="/modules">
          <span aria-hidden="true">←</span> Back to module catalog
        </Link>
      </div>
    ) : (
      <header className="module-catalog-header">
        <span className="eyebrow">LEARNING MODULES</span>
        <h1>Module catalog</h1>
      </header>
    )}
    <ModuleContent key={`${user.userId}/${moduleId || "catalog"}`} id={moduleId} />
  </section>;
}
