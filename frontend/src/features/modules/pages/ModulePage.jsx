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
    if (id && result.error.status === 404) return <p role="status">Module not found.</p>;
    return <div role="alert">Unable to load module information. <button onClick={() => {
      setResult({});
      setAttempt(value => value + 1);
    }}>Try again</button></div>;
  }
  if (!result.data) return <p role="status">Loading module information…</p>;
  if (id) return <><article className="settings-card"><h1>{result.data.title}</h1>
    <p>{result.data.description?.trim() || "No description available."}</p></article>
    <LessonViewer moduleId={id} /></>;
  if (!result.data.length) return <p>No modules are available yet.</p>;
  const modules = [...result.data].sort((a, b) => a.title.localeCompare(b.title) || a.id - b.id);
  return <div className="module-grid">{modules.map(module => <ModuleCard key={module.id} module={module} />)}</div>;
}

export default function ModulePage() {
  const { moduleId } = useParams();
  const { user } = useAuth();
  return <section className="account-section module-page">
    {moduleId ? <Link to="/modules">Back to module catalog</Link> : <h1>Module catalog</h1>}
    <ModuleContent key={`${user.userId}/${moduleId || "catalog"}`} id={moduleId} />
  </section>;
}
