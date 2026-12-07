import { useEffect, useState } from "react";
import useAuth from "../../auth/hooks/useAuth";
import AssessmentQuestion from "../components/AssessmentQuestion";
import { createAttempt, getAssessments, getQuestions, submitResponses } from "../api/diagnosticApi";
import { answeredCount, isComplete, progressPercent, responsePayload } from "../lib/questionnaireState";

function diagnosticErrorMessage(error) {
  if (error.code === "NETWORK_ERROR" || error.code === "INVALID_RESPONSE") return error.message;
  if (error.status === 404) return "The selected assessment or questionnaire endpoint could not be found.";
  if (error.status === 409) return "This assessment is not ready for a new submission.";
  if (error.status === 400) return "Please answer every question and try again.";
  return "The diagnostic service is temporarily unavailable. Please try again.";
}

export default function DiagnosticQuestionnairePage() {
  const { user } = useAuth();
  const [assessments, setAssessments] = useState([]);
  const [loadingAssessments, setLoadingAssessments] = useState(true);
  const [selectedAssessmentId, setSelectedAssessmentId] = useState("");
  const [attemptId, setAttemptId] = useState(null);
  const [questions, setQuestions] = useState([]);
  const [answers, setAnswers] = useState({});
  const [currentIndex, setCurrentIndex] = useState(0);
  const [pending, setPending] = useState(false);
  const [submitted, setSubmitted] = useState(false);
  const [error, setError] = useState("");

  useEffect(() => {
    let active = true;
    getAssessments()
      .then((items) => { if (active) setAssessments(Array.isArray(items) ? items : []); })
      .catch((failure) => { if (active) setError(`${diagnosticErrorMessage(failure)} Assessments could not be loaded.`); })
      .finally(() => { if (active) setLoadingAssessments(false); });
    return () => { active = false; };
  }, []);

  async function startAssessment(event) {
    event.preventDefault();
    if (!selectedAssessmentId || !user?.userId || pending) return;
    setPending(true);
    setError("");
    try {
      const assessmentId = Number(selectedAssessmentId);
      const items = await getQuestions(assessmentId);
      if (!Array.isArray(items) || items.length === 0) {
        setError("This assessment does not have any diagnostic questions yet.");
        return;
      }
      const attempt = await createAttempt({ userId: user.userId, assessmentId });
      if (attempt?.attemptId == null) throw new Error("The backend did not return an assessment attempt.");
      setAttemptId(attempt.attemptId);
      setQuestions(items);
      setAnswers({});
      setCurrentIndex(0);
      setSubmitted(false);
    } catch (failure) {
      setError(`${diagnosticErrorMessage(failure)} The questionnaire could not be started.`);
    } finally {
      setPending(false);
    }
  }

  function selectAnswer(choiceId) {
    const questionId = questions[currentIndex]?.questionId;
    if (questionId == null) return;
    setAnswers((previous) => ({ ...previous, [questionId]: choiceId }));
  }

  async function handleSubmit() {
    if (!attemptId || !isComplete(questions, answers) || pending) return;
    setPending(true);
    setError("");
    try {
      await submitResponses(attemptId, responsePayload(questions, answers));
      setSubmitted(true);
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
      <span className="eyebrow">ASSESSMENT</span>
      <h1 id="diagnostic-title">Diagnostic questionnaire</h1>
      <p className="muted">Answer each question to complete your diagnostic assessment.</p>

      {error && <div className="message message-error" role="alert">{error}</div>}

      {submitted ? (
        <div className="questionnaire-confirmation" role="status">
          <span className="confirmation-icon" aria-hidden="true">✓</span>
          <h2>Responses submitted</h2>
          <p>Your diagnostic answers have been recorded.</p>
        </div>
      ) : questions.length === 0 ? (
        <form className="assessment-picker" onSubmit={startAssessment}>
          <label className="form-field" htmlFor="diagnostic-assessment">
            Choose an assessment
            <select
              id="diagnostic-assessment"
              value={selectedAssessmentId}
              onChange={(event) => setSelectedAssessmentId(event.target.value)}
              disabled={loadingAssessments || pending || assessments.length === 0}
              required
            >
              <option value="">Select an assessment</option>
              {assessments.map((assessment) => (
                <option key={assessment.assessmentId} value={assessment.assessmentId}>{assessment.title}</option>
              ))}
            </select>
          </label>
          {assessments.length === 0 && !loadingAssessments && <p className="muted">No assessments are available yet.</p>}
          <button className="primary-button" type="submit" disabled={!selectedAssessmentId || pending || loadingAssessments || !user?.userId}>
            {pending ? "Loading questions…" : "Start assessment"}
          </button>
        </form>
      ) : (
        <div className="questionnaire-panel">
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
