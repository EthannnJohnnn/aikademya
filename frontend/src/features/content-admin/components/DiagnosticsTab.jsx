import { useEffect, useRef, useState } from "react";
import {
  contentAdminError,
  createAdminAssessment,
  createAdminQuestion,
  deleteAdminAssessment,
  deleteAdminQuestion,
  listAdminAssessments,
  listAdminCompetencies,
  listAdminQuestions,
  updateAdminAssessment,
  updateAdminQuestion,
} from "../api/contentAdminApi";
import {
  createDiagnosticChoiceDraft,
  validateAssessmentForm,
  validateDiagnosticQuestionForm,
} from "../lib/contentValidation";
import ConfirmDeleteDialog from "./ConfirmDeleteDialog";

function defaultStandardChoices() {
  return [
    createDiagnosticChoiceDraft(0),
    createDiagnosticChoiceDraft(1),
    createDiagnosticChoiceDraft(2),
    createDiagnosticChoiceDraft(3),
  ];
}

function emptyQuestionForm(competencyId = "") {
  return {
    competencyId: competencyId ? String(competencyId) : "",
    questionType: "STANDARD",
    prompt: "",
    choices: defaultStandardChoices(),
  };
}

function focusAndScroll(ref) {
  if (!ref.current) return;
  if (typeof window !== "undefined" && typeof ref.current.scrollIntoView === "function") {
    const reduced = window.matchMedia?.("(prefers-reduced-motion: reduce)").matches;
    ref.current.scrollIntoView({ behavior: reduced ? "auto" : "smooth", block: "center" });
  }
  ref.current.focus?.();
}

export default function DiagnosticsTab({ onFeedback }) {
  const [reloadTick, setReloadTick] = useState(0);
  const [assessmentsState, setAssessmentsState] = useState({ status: "loading", items: [], error: "" });
  const [competencies, setCompetencies] = useState([]);
  const [chosenAssessmentId, setChosenAssessmentId] = useState(null);

  const assessments = assessmentsState.items;
  const selectedAssessmentId = assessments.some(item => item.id === chosenAssessmentId)
    ? chosenAssessmentId
    : (assessments[0]?.id ?? null);
  const selectedAssessment = assessments.find(item => item.id === selectedAssessmentId) ?? null;

  const [questionsReload, setQuestionsReload] = useState(0);
  const [questionsState, setQuestionsState] = useState({ assessmentId: null, items: [], error: "" });

  // Assessment create/edit form
  const [editingAssessmentId, setEditingAssessmentId] = useState(null);
  const [assessmentTitle, setAssessmentTitle] = useState("");
  const [assessmentErrors, setAssessmentErrors] = useState({});
  const [savingAssessment, setSavingAssessment] = useState(false);
  const assessmentInputRef = useRef(null);

  // Question create/edit form
  const [editingQuestionId, setEditingQuestionId] = useState(null);
  const [questionForm, setQuestionForm] = useState(() => emptyQuestionForm(""));
  const [questionErrors, setQuestionErrors] = useState({});
  const [savingQuestion, setSavingQuestion] = useState(false);
  const questionPromptRef = useRef(null);

  // Delete confirmation dialog
  const [pendingDelete, setPendingDelete] = useState(null);
  const [deleting, setDeleting] = useState(false);

  useEffect(() => {
    let active = true;
    const controller = new AbortController();
    Promise.all([
      listAdminAssessments(controller.signal),
      listAdminCompetencies(controller.signal),
    ])
      .then(([assessmentItems, competencyItems]) => {
        if (!active) return;
        setAssessmentsState({ status: "ready", items: assessmentItems, error: "" });
        setCompetencies(competencyItems);
      })
      .catch(error => {
        if (active && error.name !== "AbortError") {
          setAssessmentsState({
            status: "error",
            items: [],
            error: contentAdminError(error, "load"),
          });
        }
      });
    return () => {
      active = false;
      controller.abort();
    };
  }, [reloadTick]);

  useEffect(() => {
    if (!selectedAssessmentId) return undefined;
    let active = true;
    const controller = new AbortController();
    listAdminQuestions(selectedAssessmentId, controller.signal)
      .then(items => {
        if (active) setQuestionsState({ assessmentId: selectedAssessmentId, items, error: "" });
      })
      .catch(error => {
        if (active && error.name !== "AbortError") {
          setQuestionsState({
            assessmentId: selectedAssessmentId,
            items: [],
            error: contentAdminError(error, "load"),
          });
        }
      });
    return () => {
      active = false;
      controller.abort();
    };
  }, [selectedAssessmentId, questionsReload]);

  const competencyNameById = new Map(competencies.map(item => [item.competencyId, item.name]));
  const questionsLoading = Boolean(selectedAssessmentId) && questionsState.assessmentId !== selectedAssessmentId;
  const questions = questionsState.assessmentId === selectedAssessmentId ? questionsState.items : [];
  const questionsError = questionsState.assessmentId === selectedAssessmentId ? questionsState.error : "";

  function resetAssessmentForm() {
    setEditingAssessmentId(null);
    setAssessmentTitle("");
    setAssessmentErrors({});
  }

  function startEditAssessment(item) {
    setEditingAssessmentId(item.id);
    setAssessmentTitle(item.title || "");
    setAssessmentErrors({});
    focusAndScroll(assessmentInputRef);
  }

  function resetQuestionForm() {
    setEditingQuestionId(null);
    setQuestionForm(emptyQuestionForm(competencies[0]?.competencyId ?? ""));
    setQuestionErrors({});
  }

  function startEditQuestion(question) {
    setEditingQuestionId(question.id);
    setQuestionForm({
      competencyId: String(question.competencyId ?? ""),
      questionType: question.questionType || "STANDARD",
      prompt: question.prompt || "",
      choices: Array.isArray(question.choices) && question.choices.length >= 2
        ? question.choices.map(choice => ({
          id: `choice-${choice.id}`,
          label: choice.label || "",
          rubricPoints: choice.rubricPoints == null ? "" : String(choice.rubricPoints),
        }))
        : defaultStandardChoices(),
    });
    setQuestionErrors({});
    focusAndScroll(questionPromptRef);
  }

  async function handleAssessmentSubmit(event) {
    event.preventDefault();
    if (savingAssessment) return;
    const result = validateAssessmentForm({ title: assessmentTitle });
    setAssessmentErrors(result.errors);
    if (!result.valid) {
      assessmentInputRef.current?.focus();
      return;
    }

    setSavingAssessment(true);
    try {
      if (editingAssessmentId) {
        const updated = await updateAdminAssessment(editingAssessmentId, result.payload);
        setAssessmentsState(current => ({
          ...current,
          items: current.items.map(item => item.id === updated.id ? updated : item),
        }));
        onFeedback("success", `Updated diagnostic “${updated.title}”.`);
        resetAssessmentForm();
      } else {
        const created = await createAdminAssessment(result.payload);
        setAssessmentsState(current => ({
          ...current,
          items: [...current.items, created],
        }));
        setChosenAssessmentId(created.id);
        onFeedback("success", `Created diagnostic “${created.title}”.`);
        resetAssessmentForm();
      }
    } catch (error) {
      onFeedback("error", contentAdminError(error, editingAssessmentId ? "update-assessment" : "create-assessment"));
    } finally {
      setSavingAssessment(false);
    }
  }

  function updateChoiceField(index, field, value) {
    setQuestionForm(current => ({
      ...current,
      choices: current.choices.map((item, idx) => idx === index ? { ...item, [field]: value } : item),
    }));
  }

  function addChoiceRow() {
    setQuestionForm(current => {
      if (current.choices.length >= 6) return current;
      const nextPoints = current.questionType === "STANDARD" ? current.choices.length : "";
      return {
        ...current,
        choices: [...current.choices, createDiagnosticChoiceDraft(nextPoints)],
      };
    });
  }

  function removeChoiceRow(index) {
    setQuestionForm(current => {
      if (current.choices.length <= 2) return current;
      return {
        ...current,
        choices: current.choices.filter((_, idx) => idx !== index),
      };
    });
  }

  async function handleQuestionSubmit(event) {
    event.preventDefault();
    if (savingQuestion || !selectedAssessmentId) return;

    const effectiveCompetencyId = questionForm.competencyId || (competencies[0]?.competencyId ? String(competencies[0].competencyId) : "");
    const result = validateDiagnosticQuestionForm({
      assessmentId: selectedAssessmentId,
      competencyId: effectiveCompetencyId,
      questionType: questionForm.questionType,
      prompt: questionForm.prompt,
      choices: questionForm.choices,
    });
    setQuestionErrors(result.errors);
    if (!result.valid) {
      questionPromptRef.current?.focus();
      return;
    }

    setSavingQuestion(true);
    try {
      if (editingQuestionId) {
        const updated = await updateAdminQuestion(editingQuestionId, result.payload);
        setQuestionsState(current => ({
          ...current,
          items: current.items.map(item => item.id === updated.id ? updated : item),
        }));
        onFeedback("success", "Updated diagnostic question.");
        resetQuestionForm();
      } else {
        const created = await createAdminQuestion(result.payload);
        setQuestionsState(current => ({
          assessmentId: selectedAssessmentId,
          items: [...(current.assessmentId === selectedAssessmentId ? current.items : []), created],
          error: "",
        }));
        setAssessmentsState(current => ({
          ...current,
          items: current.items.map(item =>
            item.id === selectedAssessmentId
              ? { ...item, questionCount: (item.questionCount || 0) + 1 }
              : item),
        }));
        onFeedback("success", "Added question to diagnostic.");
        resetQuestionForm();
      }
    } catch (error) {
      onFeedback("error", contentAdminError(error, editingQuestionId ? "update-question" : "create-question"));
    } finally {
      setSavingQuestion(false);
    }
  }

  async function handleConfirmDelete() {
    if (!pendingDelete || deleting) return;
    setDeleting(true);
    try {
      if (pendingDelete.kind === "assessment") {
        await deleteAdminAssessment(pendingDelete.item.id);
        setAssessmentsState(current => ({
          ...current,
          items: current.items.filter(item => item.id !== pendingDelete.item.id),
        }));
        if (editingAssessmentId === pendingDelete.item.id) resetAssessmentForm();
        onFeedback("success", `Deleted diagnostic “${pendingDelete.item.title}”.`);
      } else {
        await deleteAdminQuestion(pendingDelete.item.id);
        setQuestionsState(current => ({
          ...current,
          items: current.items.filter(item => item.id !== pendingDelete.item.id),
        }));
        setAssessmentsState(current => ({
          ...current,
          items: current.items.map(item =>
            item.id === selectedAssessmentId
              ? { ...item, questionCount: Math.max(0, (item.questionCount || 1) - 1) }
              : item),
        }));
        if (editingQuestionId === pendingDelete.item.id) resetQuestionForm();
        onFeedback("success", "Deleted diagnostic question.");
      }
      setPendingDelete(null);
    } catch (error) {
      onFeedback(
        "error",
        contentAdminError(error, pendingDelete.kind === "assessment" ? "delete-assessment" : "delete-question"),
      );
      setPendingDelete(null);
    } finally {
      setDeleting(false);
    }
  }

  return (
    <div className="admin-content-grid">
      {/* Left column: Diagnostic assessments */}
      <section className="settings-card admin-panel" aria-labelledby="admin-diagnostics-heading">
        <div className="admin-panel-header">
          <div>
            <h2 id="admin-diagnostics-heading">Diagnostic assessments</h2>
            <p className="muted">Create assessments teachers can take on the Diagnostic page.</p>
          </div>
          <span className="admin-count-badge">
            {assessments.length} {assessments.length === 1 ? "diagnostic" : "diagnostics"}
          </span>
        </div>

        {assessmentsState.status === "loading" ? (
          <p className="muted" role="status">Loading diagnostics…</p>
        ) : assessmentsState.status === "error" ? (
          <div className="admin-error-stack" role="alert">
            <p className="message message-error">{assessmentsState.error}</p>
            <button
              type="button"
              className="secondary-button"
              onClick={() => {
                setAssessmentsState({ status: "loading", items: [], error: "" });
                setReloadTick(value => value + 1);
              }}
            >
              Try again
            </button>
          </div>
        ) : assessments.length === 0 ? (
          <div className="admin-empty-box">
            <p>No diagnostic assessments yet. Create one below to start adding questions.</p>
          </div>
        ) : (
          <ul className="admin-item-list" role="list">
            {assessments.map(item => {
              const isSelected = item.id === selectedAssessmentId;
              return (
                <li
                  key={item.id}
                  className={`admin-item-card${isSelected ? " is-selected" : ""}`}
                >
                  <button
                    type="button"
                    className="admin-item-select"
                    aria-pressed={isSelected}
                    onClick={() => {
                      setChosenAssessmentId(item.id);
                      resetQuestionForm();
                    }}
                  >
                    <strong>{item.title}</strong>
                    <span className="admin-item-meta">
                      {item.questionCount} {item.questionCount === 1 ? "question" : "questions"}
                    </span>
                  </button>
                  <div className="admin-item-actions">
                    <button
                      type="button"
                      className="secondary-button admin-small-button"
                      onClick={() => startEditAssessment(item)}
                    >
                      Edit
                    </button>
                    <button
                      type="button"
                      className="danger-outline-button admin-small-button"
                      onClick={() => setPendingDelete({ kind: "assessment", item })}
                    >
                      Delete
                    </button>
                  </div>
                </li>
              );
            })}
          </ul>
        )}

        <form className="form admin-subform" onSubmit={handleAssessmentSubmit} noValidate>
          <div className="admin-form-header">
            <h3>{editingAssessmentId ? "Edit diagnostic" : "Create diagnostic"}</h3>
            {editingAssessmentId && (
              <button type="button" className="secondary-button admin-small-button" onClick={resetAssessmentForm}>
                Cancel edit
              </button>
            )}
          </div>

          <div className="form-field">
            <label htmlFor="admin-assessment-title">Diagnostic title</label>
            <input
              ref={assessmentInputRef}
              id="admin-assessment-title"
              type="text"
              value={assessmentTitle}
              onChange={event => setAssessmentTitle(event.target.value)}
              placeholder="e.g., AI Literacy Baseline Diagnostic"
              aria-invalid={Boolean(assessmentErrors.title)}
              disabled={savingAssessment}
            />
            {assessmentErrors.title && <span className="field-error">{assessmentErrors.title}</span>}
          </div>

          <div className="admin-form-actions">
            <button type="submit" className="primary-button" disabled={savingAssessment}>
              {savingAssessment
                ? "Saving…"
                : editingAssessmentId
                  ? "Save diagnostic"
                  : "Create diagnostic"}
            </button>
          </div>
        </form>
      </section>

      {/* Right column: Questions for selected diagnostic */}
      <section className="settings-card admin-panel" aria-labelledby="admin-questions-heading">
        <div className="admin-panel-header">
          <div>
            <h2 id="admin-questions-heading">
              {selectedAssessment ? `Questions · ${selectedAssessment.title}` : "Diagnostic questions"}
            </h2>
            <p className="muted">
              Add scored multiple-choice or reflection scenario questions mapped to competencies.
            </p>
          </div>
          {selectedAssessment && (
            <span className="admin-count-badge">
              {questions.length} {questions.length === 1 ? "question" : "questions"}
            </span>
          )}
        </div>

        {!selectedAssessment ? (
          <div className="admin-empty-box">
            <p>Select or create a diagnostic assessment on the left to manage its questions.</p>
          </div>
        ) : questionsLoading ? (
          <p className="muted" role="status">Loading questions…</p>
        ) : questionsError ? (
          <div className="admin-error-stack" role="alert">
            <p className="message message-error">{questionsError}</p>
            <button
              type="button"
              className="secondary-button"
              onClick={() => setQuestionsReload(value => value + 1)}
            >
              Try again
            </button>
          </div>
        ) : (
          <>
            {questions.length === 0 ? (
              <div className="admin-empty-box">
                <p>No questions in this diagnostic yet. Add at least one question below.</p>
              </div>
            ) : (
              <ul className="admin-item-list" role="list">
                {questions.map((question, idx) => (
                  <li key={question.id} className="admin-item-card">
                    <div className="admin-item-summary">
                      <div className="admin-item-title-row">
                        <span className="admin-order-pill">Q{idx + 1}</span>
                        <span className="admin-count-badge">
                          {question.questionType === "SCENARIO" ? "Scenario" : "Standard"}
                        </span>
                        <span className="admin-item-meta">
                          {competencyNameById.get(question.competencyId) || `Competency #${question.competencyId}`}
                        </span>
                      </div>
                      <p className="admin-item-excerpt">{question.prompt}</p>
                      {Array.isArray(question.choices) && question.choices.length > 0 && (
                        <details className="admin-scenario-preview">
                          <summary>
                            Preview {question.choices.length} choices
                          </summary>
                          <ul className="admin-scenario-preview-list" role="list">
                            {question.choices.map((choice, cIdx) => (
                              <li key={choice.id ?? cIdx}>
                                <div className="admin-scenario-preview-head">
                                  <strong>{choice.label}</strong>
                                  {choice.rubricPoints != null && (
                                    <span className="admin-recommended-pill">
                                      {choice.rubricPoints} pts
                                    </span>
                                  )}
                                </div>
                              </li>
                            ))}
                          </ul>
                        </details>
                      )}
                    </div>
                    <div className="admin-item-actions">
                      <button
                        type="button"
                        className="secondary-button admin-small-button"
                        onClick={() => startEditQuestion(question)}
                      >
                        Edit
                      </button>
                      <button
                        type="button"
                        className="danger-outline-button admin-small-button"
                        onClick={() => setPendingDelete({ kind: "question", item: question })}
                      >
                        Delete
                      </button>
                    </div>
                  </li>
                ))}
              </ul>
            )}

            <form className="form admin-subform" onSubmit={handleQuestionSubmit} noValidate>
              <div className="admin-form-header">
                <h3>{editingQuestionId ? "Edit question" : "Add question"}</h3>
                {editingQuestionId && (
                  <button type="button" className="secondary-button admin-small-button" onClick={resetQuestionForm}>
                    Cancel edit
                  </button>
                )}
              </div>

              {competencies.length === 0 ? (
                <div className="admin-empty-box">
                  <p>Create at least one competency in the Competency Mappings tab before adding diagnostic questions.</p>
                </div>
              ) : (
                <>
                  <div className="admin-two-col">
                    <div className="form-field">
                      <label htmlFor="admin-question-competency">Competency</label>
                      <select
                        id="admin-question-competency"
                        value={questionForm.competencyId || String(competencies[0]?.competencyId ?? "")}
                        onChange={event => setQuestionForm(current => ({ ...current, competencyId: event.target.value }))}
                        aria-invalid={Boolean(questionErrors.competencyId)}
                        disabled={savingQuestion}
                      >
                        {competencies.map(comp => (
                          <option key={comp.competencyId} value={comp.competencyId}>
                            {comp.name}
                          </option>
                        ))}
                      </select>
                      {questionErrors.competencyId && <span className="field-error">{questionErrors.competencyId}</span>}
                    </div>

                    <div className="form-field">
                      <label htmlFor="admin-question-type">Question type</label>
                      <select
                        id="admin-question-type"
                        value={questionForm.questionType}
                        onChange={event => {
                          const nextType = event.target.value;
                          setQuestionForm(current => ({
                            ...current,
                            questionType: nextType,
                            choices: current.choices.map((item, idx) => ({
                              ...item,
                              rubricPoints: nextType === "STANDARD"
                                ? (item.rubricPoints === "" ? String(idx) : item.rubricPoints)
                                : "",
                            })),
                          }));
                        }}
                        disabled={savingQuestion}
                      >
                        <option value="STANDARD">Standard (scored rubric)</option>
                        <option value="SCENARIO">Scenario (unscored reflection)</option>
                      </select>
                    </div>
                  </div>

                  <div className="form-field">
                    <label htmlFor="admin-question-prompt">Question prompt</label>
                    <textarea
                      ref={questionPromptRef}
                      id="admin-question-prompt"
                      rows={3}
                      value={questionForm.prompt}
                      onChange={event => setQuestionForm(current => ({ ...current, prompt: event.target.value }))}
                      placeholder="Write the diagnostic question or classroom situation…"
                      aria-invalid={Boolean(questionErrors.prompt)}
                      disabled={savingQuestion}
                    />
                    {questionErrors.prompt && <span className="field-error">{questionErrors.prompt}</span>}
                  </div>

                  <fieldset className="admin-options-fieldset">
                    <legend>Answer choices (2–6)</legend>
                    <p className="muted admin-options-hint">
                      {questionForm.questionType === "STANDARD"
                        ? "Assign numeric rubric points (e.g., 0 to 3) to score competency proficiency."
                        : "Scenario questions capture classroom judgment without numeric scoring."}
                    </p>
                    {questionErrors.choices && <span className="field-error">{questionErrors.choices}</span>}

                    <div className="admin-options-list">
                      {questionForm.choices.map((choice, idx) => {
                        const rowError = questionErrors.choiceRows?.[idx] || {};
                        return (
                          <div key={choice.id} className="admin-option-editor">
                            <div className="form-field">
                              <label htmlFor={`diag-choice-${idx}`}>Choice {idx + 1}</label>
                              <input
                                id={`diag-choice-${idx}`}
                                type="text"
                                value={choice.label}
                                onChange={event => updateChoiceField(idx, "label", event.target.value)}
                                placeholder="Enter choice label"
                                aria-invalid={Boolean(rowError.label)}
                                disabled={savingQuestion}
                              />
                              {rowError.label && <span className="field-error">{rowError.label}</span>}
                            </div>

                            <div className="admin-option-footer">
                              {questionForm.questionType === "STANDARD" ? (
                                <label className="admin-inline-order">
                                  <span>Rubric points</span>
                                  <input
                                    type="number"
                                    min="0"
                                    step="0.5"
                                    value={choice.rubricPoints}
                                    onChange={event => updateChoiceField(idx, "rubricPoints", event.target.value)}
                                    aria-invalid={Boolean(rowError.rubricPoints)}
                                    disabled={savingQuestion}
                                  />
                                </label>
                              ) : (
                                <span className="muted admin-options-hint">Unscored reflection choice</span>
                              )}

                              {questionForm.choices.length > 2 && (
                                <button
                                  type="button"
                                  className="danger-outline-button admin-small-button"
                                  onClick={() => removeChoiceRow(idx)}
                                  disabled={savingQuestion}
                                >
                                  Remove
                                </button>
                              )}
                            </div>
                            {rowError.rubricPoints && <span className="field-error">{rowError.rubricPoints}</span>}
                          </div>
                        );
                      })}
                    </div>

                    {questionForm.choices.length < 6 && (
                      <div>
                        <button
                          type="button"
                          className="secondary-button admin-small-button"
                          onClick={addChoiceRow}
                          disabled={savingQuestion}
                        >
                          Add choice
                        </button>
                      </div>
                    )}
                  </fieldset>

                  <div className="admin-form-actions">
                    <button type="submit" className="primary-button" disabled={savingQuestion}>
                      {savingQuestion
                        ? "Saving…"
                        : editingQuestionId
                          ? "Save question"
                          : "Add question"}
                    </button>
                  </div>
                </>
              )}
            </form>
          </>
        )}
      </section>

      <ConfirmDeleteDialog
        open={Boolean(pendingDelete)}
        title={pendingDelete?.kind === "assessment"
          ? `Delete “${pendingDelete.item.title}”?`
          : "Delete diagnostic question?"}
        description={pendingDelete?.kind === "assessment"
          ? "This removes the diagnostic assessment if it has no questions or teacher attempts."
          : "This removes the question and its answer choices if no teachers have responded to it yet."}
        confirmLabel={pendingDelete?.kind === "assessment" ? "Delete diagnostic" : "Delete question"}
        busy={deleting}
        onCancel={() => setPendingDelete(null)}
        onConfirm={handleConfirmDelete}
      />
    </div>
  );
}
