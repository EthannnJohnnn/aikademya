import { useEffect, useState } from "react";
import { Link, useNavigate } from "react-router";
import useAuth from "../../auth/hooks/useAuth";
import AssessmentQuestion from "../components/AssessmentQuestion";
import {
  createAttempt,
  createDiagnosticResult,
  getAssessments,
  getMyDiagnosticResults,
  getQuestions,
  submitResponses,
} from "../api/diagnosticApi";
import { answeredCount, isComplete, progressPercent, responsePayload } from "../lib/questionnaireState";
import "./diagnostic-results.css";

function diagnosticErrorMessage(error) {
  if (error.code === "NETWORK_ERROR" || error.code === "INVALID_RESPONSE") return error.message;
  if (error.status === 404) return "The selected assessment or questionnaire endpoint could not be found.";
  if (error.status === 409) return "You have already completed this diagnostic assessment.";
  if (error.status === 400) return "Please answer every question and try again.";
  return "The diagnostic service is temporarily unavailable. Please try again.";
}

export default function DiagnosticQuestionnairePage() {
  const { user } = useAuth();
  const navigate = useNavigate();
  const [assessments, setAssessments] = useState([]);
  const [completedByAssessment, setCompletedByAssessment] = useState({});
  const [loadingAssessments, setLoadingAssessments] = useState(true);
  const [activeAssessment, setActiveAssessment] = useState(null);
  const [attemptId, setAttemptId] = useState(null);
  const [questions, setQuestions] = useState([]);
  const [answers, setAnswers] = useState({});
  const [currentIndex, setCurrentIndex] = useState(0);
  const [pending, setPending] = useState(false);
  const [error, setError] = useState("");

  useEffect(() => {
    let active = true;
    const controller = new AbortController();
    Promise.all([
      getAssessments(),
      getMyDiagnosticResults({ signal: controller.signal }).catch(() => []),
    ])
      .then(([items, history]) => {
        if (!active) return;
        setAssessments(Array.isArray(items) ? items : []);
        const map = {};
        if (Array.isArray(history)) {
          for (const item of history) {
            if (item?.assessmentId != null && !map[item.assessmentId]) {
              map[item.assessmentId] = item;
            }
          }
        }
        setCompletedByAssessment(map);
      })
      .catch((failure) => {
        if (active) setError(`${diagnosticErrorMessage(failure)} Assessments could not be loaded.`);
      })
      .finally(() => {
        if (active) setLoadingAssessments(false);
      });
    return () => {
      active = false;
      controller.abort();
    };
  }, []);

  async function startAssessment(assessment) {
    if (!assessment?.assessmentId || !user?.userId || pending) return;
    if (completedByAssessment[assessment.assessmentId]) return;
    setPending(true);
    setError("");
    try {
      const items = await getQuestions(assessment.assessmentId);
      if (!Array.isArray(items) || items.length === 0) {
        setError("This assessment does not have any diagnostic questions yet.");
        return;
      }
      setActiveAssessment(assessment);
      setAttemptId(null);
      setQuestions(items);
      setAnswers({});
      setCurrentIndex(0);
    } catch (failure) {
      setError(`${diagnosticErrorMessage(failure)} The questionnaire could not be started.`);
    } finally {
      setPending(false);
    }
  }

  function exitQuestionnaire() {
    if (pending) return;
    setActiveAssessment(null);
    setAttemptId(null);
    setQuestions([]);
    setAnswers({});
    setCurrentIndex(0);
    setError("");
  }

  function selectAnswer(choiceId) {
    const questionId = questions[currentIndex]?.questionId;
    if (questionId == null) return;
    setAnswers((previous) => ({ ...previous, [questionId]: choiceId }));
  }

  async function handleSubmit() {
    if (!activeAssessment?.assessmentId || !user?.userId || !isComplete(questions, answers) || pending) return;
    setPending(true);
    setError("");
    try {
      let currentAttemptId = attemptId;
      if (!currentAttemptId) {
        const attempt = await createAttempt({
          userId: user.userId,
          assessmentId: activeAssessment.assessmentId,
        });
        if (attempt?.attemptId == null) throw new Error("The backend did not return an assessment attempt.");
        currentAttemptId = attempt.attemptId;
        setAttemptId(currentAttemptId);
      }
      await submitResponses(currentAttemptId, responsePayload(questions, answers));
      const result = await createDiagnosticResult(currentAttemptId);
      if (result?.resultId == null) throw new Error("The backend did not return a diagnostic result.");
      navigate(`/diagnostic/results/${result.resultId}`);
    } catch (failure) {
      setError(`${diagnosticErrorMessage(failure)} Your answers are still here; you can try again.`);
    } finally {
      setPending(false);
    }
  }

  const question = questions[currentIndex];
  const completed = answeredCount(answers);

  return (
    <section className="diagnostic-page" aria-labelledby="diagnostic-title">
      <span className="eyebrow">Assessment</span>
      <h1 id="diagnostic-title">Diagnostic questionnaire</h1>
      <p className="muted">
        Complete each diagnostic assessment once to measure your AI literacy competencies and generate your personalized learning pathway.
      </p>

      {error && <div className="message message-error" role="alert">{error}</div>}

      {questions.length === 0 ? (
        <div className="diagnostic-assessment-list">
          {loadingAssessments ? (
            <p className="muted" role="status">Loading available assessments…</p>
          ) : assessments.length === 0 ? (
            <div className="settings-card">
              <p className="muted">No assessments are available yet.</p>
            </div>
          ) : (
            assessments.map((assessment) => {
              const history = completedByAssessment[assessment.assessmentId];
              const isDone = Boolean(history);
              return (
                <article
                  key={assessment.assessmentId}
                  className={`settings-card diagnostic-assessment-card${isDone ? " is-completed" : ""}`}
                >
                  <div className="diagnostic-assessment-info">
                    <div className="diagnostic-summary-badges">
                      <span className={`diagnostic-chip ${isDone ? "is-emerald" : "is-amber"}`}>
                        {isDone ? "Completed" : "Available"}
                      </span>
                      {isDone && history.overallScore != null ? (
                        <span className="diagnostic-score-pill">
                          Score: {Number(history.overallScore).toFixed(1)}%
                        </span>
                      ) : null}
                    </div>
                    <h2>{assessment.title}</h2>
                    <p className="muted">
                      {isDone
                        ? "You have completed this diagnostic. Review your competency results or follow your personalized learning pathway."
                        : "Start this diagnostic to evaluate your competencies and unlock a personalized module sequence."}
                    </p>
                  </div>

                  <div className="diagnostic-assessment-actions">
                    {isDone ? (
                      <>
                        <Link
                          className="primary-button"
                          to={`/diagnostic/results/${encodeURIComponent(history.resultId)}`}
                        >
                          View results
                        </Link>
                        <Link
                          className="secondary-button"
                          to={`/pathway/${encodeURIComponent(history.resultId)}`}
                        >
                          View learning pathway
                        </Link>
                      </>
                    ) : (
                      <button
                        className="primary-button"
                        type="button"
                        disabled={pending || !user?.userId}
                        onClick={() => startAssessment(assessment)}
                      >
                        {pending ? "Loading questions…" : "Start assessment"}
                      </button>
                    )}
                  </div>
                </article>
              );
            })
          )}
        </div>
      ) : (
        <div className="questionnaire-panel">
          <div className="questionnaire-topbar">
            <strong>{activeAssessment?.title}</strong>
            <button type="button" className="secondary-button" onClick={exitQuestionnaire} disabled={pending}>
              Back to assessments
            </button>
          </div>

          <div className="questionnaire-progress">
            <div className="progress-heading">
              <span>Question {currentIndex + 1} of {questions.length}</span>
              <span>{completed} answered</span>
            </div>
            <progress aria-label="Assessment completion" max={questions.length} value={completed} />
            <span className="sr-only" aria-live="polite">{progressPercent(questions, answers)}% complete</span>
          </div>

          <AssessmentQuestion
            question={question}
            selectedChoiceId={answers[question.questionId]}
            onChoiceSelect={selectAnswer}
          />

          <div className="questionnaire-actions">
            <button className="secondary-button" type="button" onClick={() => setCurrentIndex((index) => index - 1)} disabled={currentIndex === 0 || pending}>
              Previous
            </button>
            {currentIndex < questions.length - 1 ? (
              <button className="primary-button" type="button" onClick={() => setCurrentIndex((index) => index + 1)} disabled={pending}>
                Next question
              </button>
            ) : (
              <button className="primary-button" type="button" onClick={handleSubmit} disabled={!isComplete(questions, answers) || pending}>
                {pending ? "Submitting…" : "Submit responses"}
              </button>
            )}
          </div>
        </div>
      )}
    </section>
  );
}
