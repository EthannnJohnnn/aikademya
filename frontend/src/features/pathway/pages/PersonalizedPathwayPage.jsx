import { useEffect, useState } from "react";
import { Link, useParams } from "react-router";
import { getLatestPersonalizedPathway, getPersonalizedPathway } from "../api/pathwayApi";
import PathwayModuleList from "../components/PathwayModuleList";

export default function PersonalizedPathwayPage() {
  const { resultId } = useParams();
  const [state, setState] = useState({ key: null });
  const [retry, setRetry] = useState(0);
  const requestKey = (resultId ? String(resultId) : "latest") + ":" + retry;

  useEffect(() => {
    const controller = new AbortController();
    const request = resultId
      ? getPersonalizedPathway(resultId, { signal: controller.signal })
      : getLatestPersonalizedPathway({ signal: controller.signal });
    request
      .then(data => { if (!controller.signal.aborted) setState({ key: requestKey, data }); })
      .catch(error => { if (!controller.signal.aborted) setState({ key: requestKey, error }); });
    return () => controller.abort();
  }, [resultId, retry, requestKey]);

  const loading = state.key !== requestKey;
  const error = loading ? null : state.error;
  const pathway = loading || error ? null : state.data;
  const linkedResultId = resultId ?? pathway?.resultId ?? null;

  return (
    <section className="personalized-pathway-page" aria-labelledby="pathway-title">
      {linkedResultId ? (
        <Link className="pathway-back-link" to={"/diagnostic/results/" + encodeURIComponent(linkedResultId)}>
          {resultId ? "Back to diagnostic results" : "View diagnostic results"}
        </Link>
      ) : null}
      <span className="eyebrow">Learning pathway</span>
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
      {!loading && !error && pathway ? (
        <PathwayModuleList modules={pathway.modules} hasResult={Boolean(linkedResultId)} />
      ) : null}
    </section>
  );
}
