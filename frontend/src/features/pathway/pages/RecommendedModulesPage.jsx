import { useEffect, useState } from "react";
import { Link, useParams } from "react-router";
import RecommendedModuleList from "../components/RecommendedModuleList";
import { getRecommendedModules } from "../api/recommendationApi";

export default function RecommendedModulesPage() {
  const { resultId } = useParams();
  const [state, setState] = useState({ key: null });
  const [retry, setRetry] = useState(0);
  const requestKey = `${resultId}:${retry}`;

  useEffect(() => {
    const controller = new AbortController();
    getRecommendedModules(resultId, controller.signal)
      .then((data) => { if (!controller.signal.aborted) setState({ key: requestKey, data }); })
      .catch((error) => { if (!controller.signal.aborted) setState({ key: requestKey, error }); });
    return () => controller.abort();
  }, [resultId, retry, requestKey]);

  const loading = state.key !== requestKey;
  const error = loading ? null : state.error;
  const data = loading || error ? null : state.data;

  return (
    <section className="account-section recommended-modules-page" aria-labelledby="recommendations-title">
      <Link to={`/diagnostic/results/${encodeURIComponent(resultId)}`}>Back to diagnostic results</Link>
      <span className="eyebrow">LEARNING PATHWAY</span>
      <h1 id="recommendations-title">Recommended modules</h1>
      <p className="muted">Recommendations are based on your evaluated competency results.</p>
      <RecommendedModuleList
        modules={data?.modules || []}
        loading={loading}
        error={error}
        emptyMessage={data?.emptyMessage}
        onRetry={() => setRetry((value) => value + 1)}
      />
    </section>
  );
}
