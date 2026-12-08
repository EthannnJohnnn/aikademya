import { useEffect, useState } from "react";
import { Link, useParams } from "react-router";
import { getPersonalizedPathway } from "../api/pathwayApi";
import PathwayModuleList from "../components/PathwayModuleList";

export default function PersonalizedPathwayPage() {
  const { resultId } = useParams();
  const [state, setState] = useState({ key: null });
  const [retry, setRetry] = useState(0);
  const requestKey = String(resultId) + ":" + retry;

  useEffect(() => {
    const controller = new AbortController();
    getPersonalizedPathway(resultId, { signal: controller.signal })
      .then(data => { if (!controller.signal.aborted) setState({ key: requestKey, data }); })
      .catch(error => { if (!controller.signal.aborted) setState({ key: requestKey, error }); });
    return () => controller.abort();
  }, [resultId, retry, requestKey]);

  const loading = state.key !== requestKey;
  const error = loading ? null : state.error;
  const pathway = loading || error ? null : state.data;

  return (
    <section className="personalized-pathway-page" aria-labelledby="pathway-title">
      <Link to={"/diagnostic/results/" + encodeURIComponent(resultId)}>Back to diagnostic results</Link>
      <span className="eyebrow">LEARNING PATHWAY</span>
      <h1 id="pathway-title">Your personalized learning pathway</h1>
      <p className="muted">{pathway?.assessmentTitle
        ? "Modules for " + pathway.assessmentTitle + ", in your assigned sequence."
        : "Follow your assigned modules in sequence and track your progress."}</p>
      {loading ? <p role="status">Loading your pathway...</p> : null}
      {!loading && error ? (
        <div role="alert" className="message message-error">
          <p>Your learning pathway could not be loaded.</p>
          <button className="secondary-button" type="button" onClick={() => setRetry(value => value + 1)}>Try again</button>
        </div>
      ) : null}
      {!loading && !error && pathway ? <PathwayModuleList modules={pathway.modules} /> : null}
    </section>
  );
}
