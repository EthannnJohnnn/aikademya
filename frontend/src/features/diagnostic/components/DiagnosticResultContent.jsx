import { Link } from "react-router";
import { ModuleIllustration, ProgressRing } from "../../../components/ui/Visuals";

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

function toneForLevel(level) {
  const key = (level || "").toLowerCase();
  if (key === "strength") return "emerald";
  if (key === "developing" || key === "improvement") return "amber";
  return "cobalt";
}

export default function DiagnosticResultContent({ result, pathwayId = null }) {
  const hasOverall = result.overallScore != null;
  const overallPercent = hasOverall ? Number(result.overallScore) : 0;
  const resolvedPathwayId = pathwayId ?? result.resultId;

  return (
    <>
      {/* Trenning Image 2 inspired assessment summary header */}
      <div className="diagnostic-results-summary settings-card" aria-live="polite">
        <div className="diagnostic-summary-main">
          <div className="diagnostic-summary-badges">
            <span className="diagnostic-chip is-amber">Diagnostic</span>
            <span className="diagnostic-chip is-emerald">
              {result.evaluationStatus === "EVALUATED" ? "Evaluated" : "Recorded"}
            </span>
          </div>
          <p className="diagnostic-assessment-title">{result.assessmentTitle}</p>
          <div className="diagnostic-metric-row">
            <div className="diagnostic-ring-metric">
              <ProgressRing
                value={overallPercent}
                size={46}
                strokeWidth={4.5}
                tone={hasOverall ? (overallPercent >= 75 ? "emerald" : "amber") : "muted"}
              />
              <p className="diagnostic-overall-score">
                {formatScore(result.overallScore)}
                <span>Overall score</span>
              </p>
            </div>
          </div>
          <p className="diagnostic-status-note" role="status">{statusMessage(result.evaluationStatus)}</p>
        </div>
        <div className="diagnostic-summary-art" aria-hidden="true">
          <ModuleIllustration variant={1} />
        </div>
      </div>

      <section aria-labelledby="competency-results-title">
        <h2 id="competency-results-title">Competency results</h2>
        {result.competencies?.length ? (
          <div className="diagnostic-competency-grid">
            {result.competencies.map((competency) => {
              const levelKey = (competency.level || "pending").toLowerCase();
              const numericScore = competency.score != null ? Number(competency.score) : 0;
              const tone = toneForLevel(competency.level);
              return (
                <article className={`settings-card competency-result competency-result--${levelKey}`} key={competency.competencyId}>
                  <div className="competency-result-head">
                    <h3>{competency.name}</h3>
                    <span className={`competency-level-tag is-${levelKey}`}>
                      {competency.level || "Not evaluated"}
                    </span>
                  </div>
                  <div className="competency-score-row">
                    <ProgressRing value={numericScore} size={32} strokeWidth={3.5} tone={competency.score != null ? tone : "muted"} />
                    <p className="competency-result-score">{formatScore(competency.score)}</p>
                  </div>
                  {competency.score != null && (
                    <div className="competency-bar-track" aria-hidden="true">
                      <span className={`competency-bar-fill is-${tone}`} style={{ width: `${Math.max(0, Math.min(100, numericScore))}%` }} />
                    </div>
                  )}
                  {competency.unevaluatedScenarioResponseCount > 0 ? (
                    <p className="competency-meta-note">{competency.unevaluatedScenarioResponseCount} scenario response(s) recorded, not scored.</p>
                  ) : null}
                  {competency.unevaluatedStandardQuestionCount > 0 ? (
                    <p className="competency-meta-note">{competency.unevaluatedStandardQuestionCount} standard question(s) missing rubric points.</p>
                  ) : null}
                </article>
              );
            })}
          </div>
        ) : <p role="status">No competency results are available.</p>}
      </section>

      <footer className="diagnostic-next-steps" aria-label="Next steps after diagnostic">
        <div className="diagnostic-next-header">
          <div>
            <h3>Next steps</h3>
            <p className="muted">Continue with modules matched to your results or review your personalized pathway.</p>
          </div>
          <Link className="secondary-button diagnostic-back-link" to="/diagnostic">
            <span aria-hidden="true">←</span> Back to diagnostic
          </Link>
        </div>

        <div className="diagnostic-results-actions">
          {result.resultId != null ? (
            <Link className="primary-button" to={`/recommended-modules/${encodeURIComponent(result.resultId)}`}>
              View recommended modules <span aria-hidden="true">→</span>
            </Link>
          ) : null}
          {resolvedPathwayId != null ? (
            <Link className="secondary-button" to={`/pathway/${encodeURIComponent(resolvedPathwayId)}`}>
              View personalized learning pathway
            </Link>
          ) : null}
          <Link className={result.resultId != null ? "secondary-button" : "primary-button"} to="/modules">
            Browse learning modules
          </Link>
        </div>
      </footer>
    </>
  );
}
