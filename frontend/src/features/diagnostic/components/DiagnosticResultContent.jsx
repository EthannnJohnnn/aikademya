import { Link } from "react-router";

function formatScore(score) {
  return score == null ? "Not evaluated" : `${Number(score).toFixed(1)}%`;
}

function statusMessage(status) {
  if (status === "PARTIAL") {
    return "Some responses are not evaluated yet. Scenario responses are recorded and are not counted as zero.";
  }
  if (status === "NOT_EVALUATED") {
    return "No competency scores are available yet. Your submitted responses remain recorded.";
  }
  return "Results are based on the approved questionnaire rubric.";
}

export default function DiagnosticResultContent({ result }) {
  return (
    <>
      <div className="diagnostic-results-summary settings-card" aria-live="polite">
        <p className="muted">{result.assessmentTitle}</p>
        <p className="diagnostic-overall-score">
          {formatScore(result.overallScore)}
          <span>Overall score</span>
        </p>
        <p role="status">{statusMessage(result.evaluationStatus)}</p>
      </div>
      <section aria-labelledby="competency-results-title">
        <h2 id="competency-results-title">Competency results</h2>
        {result.competencies?.length ? (
          <div className="diagnostic-competency-grid">
            {result.competencies.map((competency) => (
              <article className={`settings-card competency-result competency-result--${(competency.level || "pending").toLowerCase()}`} key={competency.competencyId}>
                <h3>{competency.name}</h3>
                <p className="competency-result-score">{formatScore(competency.score)}</p>
                <p>{competency.level || "Not evaluated"}</p>
                {competency.unevaluatedScenarioResponseCount > 0 ? (
                  <p>{competency.unevaluatedScenarioResponseCount} scenario response(s) recorded, not scored.</p>
                ) : null}
                {competency.unevaluatedStandardQuestionCount > 0 ? (
                  <p>{competency.unevaluatedStandardQuestionCount} standard question(s) missing rubric points.</p>
                ) : null}
              </article>
            ))}
          </div>
        ) : <p role="status">No competency results are available.</p>}
      </section>
      <div className="diagnostic-results-actions">
        {result.resultId != null ? (
          <Link className="primary-button" to={`/recommended-modules/${encodeURIComponent(result.resultId)}`}>
            View recommended modules
          </Link>
        ) : null}
        <Link className="primary-button" to="/modules">Browse learning modules</Link>
        <Link className="secondary-button" to="/diagnostic">Back to diagnostic</Link>
      </div>
    </>
  );
}
