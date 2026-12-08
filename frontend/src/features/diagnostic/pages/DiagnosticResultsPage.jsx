import { useEffect, useState } from "react";
import { Link, useParams } from "react-router";
import { getDiagnosticResultSummary } from "../api/diagnosticApi";
import DiagnosticResultContent from "../components/DiagnosticResultContent";
import "./diagnostic-results.css";

export default function DiagnosticResultsPage() {
  const { resultId } = useParams();
  const [state, setState] = useState({ key: null });
  const [retry, setRetry] = useState(0);
  const requestKey = `${resultId}:${retry}`;

  useEffect(() => {
    const controller = new AbortController();
    getDiagnosticResultSummary(resultId, { signal: controller.signal })
      .then((result) => { if (!controller.signal.aborted) setState({ key: requestKey, result }); })
      .catch((error) => { if (!controller.signal.aborted) setState({ key: requestKey, error }); });
    return () => controller.abort();
  }, [resultId, retry, requestKey]);

  const loading = state.key !== requestKey;

  return (
    <section className="diagnostic-results-page" aria-labelledby="diagnostic-results-title">
      <span className="eyebrow">ASSESSMENT</span>
      <h1 id="diagnostic-results-title">Diagnostic results</h1>
      {loading ? <p role="status">Loading your results…</p> : null}
      {!loading && state.error ? (
        <div role="alert" className="message message-error">
          <p>We couldn’t load these diagnostic results.</p>
          <button className="secondary-button" type="button" onClick={() => setRetry((value) => value + 1)}>Try again</button>
        </div>
      ) : null}
      {!loading && state.result ? (
        <>
          <DiagnosticResultContent result={state.result} />
          <div className="diagnostic-results-actions">
            <Link className="secondary-button" to={"/pathway/" + encodeURIComponent(resultId)}>
              View personalized learning pathway
            </Link>
          </div>
        </>
      ) : null}
    </section>
  );
}
