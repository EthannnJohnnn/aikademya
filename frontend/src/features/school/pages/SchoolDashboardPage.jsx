import { useEffect, useState } from "react";
import { useSearchParams } from "react-router";
import SchoolOverview from "../components/SchoolOverview";
import { getSchoolDashboard, dashboardError } from "../api/schoolDashboardApi";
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

export function DashboardMessage({ kind = "loading", onRetry, error }) {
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
      <h2>{title}</h2><p>{kind === "error" && error ? error : description}</p>
      {kind === "error" && onRetry && <button className="primary-button" onClick={onRetry}>Try again</button>}
    </section>
  );
}

export default function SchoolDashboardPage() {
  const [params, setParams] = useSearchParams();
  const [data, setData] = useState(null);
  const [error, setError] = useState("");
  const [attempt, setAttempt] = useState(0);
  const requested = params.get("preview") || "populated";
  const preview = ["populated", "empty", "loading", "error"].includes(requested) ? requested : "populated";

  useEffect(() => {
    let active = true;
    const controller = new AbortController();
    const request = demoEnabled
      ? import("../demo/schoolDashboardDemo.js").then(module => module.schoolDashboardDemo)
      : getSchoolDashboard({ signal: controller.signal });
    request.then(value => { if (active) { setData(value); setError(""); } })
      .catch(failure => { if (active && failure.name !== "AbortError") { setData(null); setError(dashboardError(failure)); } });
    return () => { active = false; controller.abort(); };
  }, [attempt]);

  function selectPreview(value) {
    const next = new URLSearchParams(params);
    next.set("preview", value);
    setParams(next, { replace: true });
  }
  function retry() {
    setError("");
    setData(null);
    setAttempt(value => value + 1);
    if (demoEnabled) selectPreview("populated");
  }
  const state = error ? "error" : !data ? "loading" : demoEnabled ? preview : data.teachers.length ? "populated" : "empty";
  return (
    <div className="school-dashboard">
      <SchoolDashboardHeader schoolName={data?.schoolName} preview={demoEnabled} />
      {demoEnabled && <div className="school-demo-notice"><span><strong>UI preview</strong> · Fictional sample data, not live school records.</span><span className="school-demo-tag">SAMPLE DATA</span></div>}
      {state === "populated" ? <SchoolOverview data={data} preview={demoEnabled} /> : <DashboardMessage kind={state} onRetry={retry} error={error} />}
      {!demoEnabled && data && <button className="secondary-button" onClick={retry}>Refresh overview</button>}
      {demoEnabled && <details className="school-preview-controls"><summary>Preview states</summary><label>Display state<select value={preview} onChange={event => selectPreview(event.target.value)}><option value="populated">Populated dashboard</option><option value="empty">No teachers</option><option value="loading">Loading</option><option value="error">Request error</option></select></label><p>Development-only controls for reviewing UI states. Authentication still uses the real backend.</p></details>}
    </div>
  );
}
