import { useEffect, useState } from "react";
import { Link } from "react-router";
import useAuth from "../../auth/hooks/useAuth";
import { getTeacherProgress, progressError } from "../api/teacherProgressApi";
import ProgressOverview from "../components/ProgressOverview";
import "./teacher-progress.css";

export function ProgressMessage({ error, onRetry }) {
  return error ? <section className="settings-card" role="alert"><h2>Progress unavailable</h2>
    <p>{error}</p><button className="primary-button" onClick={onRetry}>Try again</button></section>
    : <p role="status" aria-busy="true">Loading your learning progress…</p>;
}

// Remount on identity change so a previous user's response cannot remain visible.
function TeacherProgressContent() {
  const [result, setResult] = useState({});
  const [attempt, setAttempt] = useState(0);
  useEffect(() => {
    const controller = new AbortController();
    getTeacherProgress({ signal: controller.signal })
      .then(data => { if (!controller.signal.aborted) setResult({ data }); })
      .catch(error => { if (!controller.signal.aborted) setResult({ error: progressError(error) }); });
    return () => controller.abort();
  }, [attempt]);
  function refresh() { setResult({}); setAttempt(value => value + 1); }
  return <>
    {result.data ? <><ProgressOverview modules={result.data.modules} />
      <button className="secondary-button" onClick={refresh}>Refresh progress</button></>
      : <ProgressMessage error={result.error} onRetry={refresh} />}
  </>;
}

export default function TeacherProgressPage() {
  const { user } = useAuth();
  return <section className="account-section teacher-progress" aria-labelledby="dashboard-title">
    <header><span className="eyebrow">YOUR LEARNING JOURNEY</span>
      <h1 id="dashboard-title">Teacher Dashboard</h1><p className="muted">Welcome, {user.fullName || user.email}.</p>
      <h2>Your learning journey</h2><Link to="/modules">Browse learning modules</Link>
    </header>
    <TeacherProgressContent key={user.userId} />
  </section>;
}
