import { useEffect, useState } from "react";
import { useSearchParams } from "react-router";
import SchoolOverview from "../components/SchoolOverview";
import "./school-dashboard.css";

const demoEnabled = import.meta.env.DEV && import.meta.env.MODE === "school-demo";

export function SchoolDashboardHeader({ schoolName = "Your school", preview = false }) {
  return (
    <header className="school-heading">
      <div>
        <span className="eyebrow">SCHOOL ADMINISTRATION</span>
        <h1>School Dashboard</h1>
        <p>A shared view of your teachers’ learning journey.</p>
      </div>
      <div className="school-identity">
        <span className="school-monogram" aria-hidden="true">S</span>
        <div><strong>{schoolName}</strong><span>{preview ? "Demonstration school" : "School overview"}</span></div>
      </div>
    </header>
  );
}

export function DashboardMessage({ kind = "unavailable", onRetry }) {
  const messages = {
    unavailable: ["Your school overview is on its way", "School reporting is not connected yet. Teacher records and learning progress will appear here once it is available."],
    empty: ["Your school’s learning journey starts here", "There are no teachers to display yet. Assigned teachers will appear here when school data is available."],
    error: ["We couldn’t load the school overview", "Please try again. Your teachers’ progress has not been changed."],
    loading: ["Loading your school overview", "Gathering teacher progress and learning activity…"],
  };
  const [title, description] = messages[kind] || messages.unavailable;
  return (
    <section className="school-state" role={kind === "error" ? "alert" : "status"} aria-busy={kind === "loading"}>
      <span className="school-state-symbol" aria-hidden="true">{kind === "error" ? "!" : kind === "loading" ? "…" : "◇"}</span>
      <h2>{title}</h2><p>{description}</p>
      {kind === "error" && onRetry && <button className="primary-button" onClick={onRetry}>Try again</button>}
    </section>
  );
}

export default function SchoolDashboardPage() {
  const [params, setParams] = useSearchParams();
  const [data, setData] = useState(null);
  const [loadFailed, setLoadFailed] = useState(false);
  const [attempt, setAttempt] = useState(0);
  const requested = params.get("preview") || "populated";
  const preview = ["populated", "empty", "loading", "error"].includes(requested) ? requested : "populated";

  useEffect(() => {
    if (!demoEnabled) return;
    let active = true;
    import("../demo/schoolDashboardDemo.js")
      .then(module => { if (active) { setData(module.schoolDashboardDemo); setLoadFailed(false); } })
      .catch(() => { if (active) setLoadFailed(true); });
    return () => { active = false; };
  }, [attempt]);

  function selectPreview(value) {
    const next = new URLSearchParams(params);
    next.set("preview", value);
    setParams(next, { replace: true });
  }
  function retry() {
    setLoadFailed(false);
    setAttempt(value => value + 1);
    selectPreview("populated");
  }
  const state = !demoEnabled ? "unavailable" : loadFailed ? "error" : !data ? "loading" : preview;
  return (
    <div className="school-dashboard">
      <SchoolDashboardHeader schoolName={demoEnabled ? data?.schoolName : undefined} preview={demoEnabled} />
      {demoEnabled && <div className="school-demo-notice"><span><strong>UI preview</strong> · Fictional sample data, not live school records.</span><span className="school-demo-tag">SAMPLE DATA</span></div>}
      {state === "populated" ? <SchoolOverview data={data} /> : <DashboardMessage kind={state} onRetry={retry} />}
      {demoEnabled && <details className="school-preview-controls"><summary>Preview states</summary><label>Display state<select value={preview} onChange={event => selectPreview(event.target.value)}><option value="populated">Populated dashboard</option><option value="empty">No teachers</option><option value="loading">Loading</option><option value="error">Request error</option></select></label><p>Development-only controls for reviewing UI states. Authentication still uses the real backend.</p></details>}
    </div>
  );
}
