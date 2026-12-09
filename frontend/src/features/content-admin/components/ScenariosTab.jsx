import { useEffect, useRef, useState } from "react";
import {
  contentAdminError,
  createAdminScenario,
  deleteAdminScenario,
  listAdminLessons,
  listAdminScenarios,
  updateAdminScenario,
} from "../api/contentAdminApi";
import { createOptionDraft, validateScenarioForm } from "../lib/contentValidation";
import ConfirmDeleteDialog from "./ConfirmDeleteDialog";

function makeInitialScenarioForm() {
  return {
    title: "",
    situation: "",
    prompt: "",
    scenarioOrder: "",
    options: [
      createOptionDraft(1, true),
      createOptionDraft(2, false),
    ],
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

export default function ScenariosTab({
  modules,
  selectedModuleId: controlledModuleId = null,
  selectedLessonId: controlledLessonId = null,
  onSelectModule,
  onSelectLesson,
  onFeedback,
}) {
  const [localModuleId, setLocalModuleId] = useState(null);
  const chosenModuleId = onSelectModule ? controlledModuleId : localModuleId;
  const selectedModuleId = modules.some(item => item.id === chosenModuleId)
    ? chosenModuleId
    : (modules[0]?.id ?? null);

  const [lessonsState, setLessonsState] = useState({
    moduleId: null,
    items: [],
    error: "",
  });

  const [localLessonId, setLocalLessonId] = useState(null);
  const chosenLessonId = onSelectLesson ? controlledLessonId : localLessonId;
  const lessonsLoading = selectedModuleId !== null && lessonsState.moduleId !== selectedModuleId;
  const lessons = lessonsLoading ? [] : lessonsState.items;
  const selectedLessonId = lessons.some(item => item.id === chosenLessonId)
    ? chosenLessonId
    : (lessons[0]?.id ?? null);

  const [scenariosReload, setScenariosReload] = useState(0);
  const [scenariosState, setScenariosState] = useState({
    lessonId: null,
    items: [],
    error: "",
  });

  const [editingScenarioId, setEditingScenarioId] = useState(null);
  const [scenarioForm, setScenarioForm] = useState(makeInitialScenarioForm);
  const [scenarioErrors, setScenarioErrors] = useState({});
  const [savingScenario, setSavingScenario] = useState(false);
  const scenarioTitleRef = useRef(null);

  const [pendingDelete, setPendingDelete] = useState(null);
  const [deleting, setDeleting] = useState(false);

  useEffect(() => {
    if (!selectedModuleId) return undefined;
    let active = true;
    const controller = new AbortController();
    listAdminLessons(selectedModuleId, controller.signal)
      .then(items => {
        if (active) setLessonsState({ moduleId: selectedModuleId, items, error: "" });
      })
      .catch(error => {
        if (active && error.name !== "AbortError") {
          setLessonsState({
            moduleId: selectedModuleId,
            items: [],
            error: contentAdminError(error, "load"),
          });
        }
      });
    return () => {
      active = false;
      controller.abort();
    };
  }, [selectedModuleId]);

  useEffect(() => {
    if (!selectedLessonId) return undefined;
    let active = true;
    const controller = new AbortController();
    listAdminScenarios(selectedLessonId, controller.signal)
      .then(items => {
        if (active) setScenariosState({ lessonId: selectedLessonId, items, error: "" });
      })
      .catch(error => {
        if (active && error.name !== "AbortError") {
          setScenariosState({
            lessonId: selectedLessonId,
            items: [],
            error: contentAdminError(error, "load"),
          });
        }
      });
    return () => {
      active = false;
      controller.abort();
    };
  }, [selectedLessonId, scenariosReload]);

  const scenariosLoading = selectedLessonId !== null && scenariosState.lessonId !== selectedLessonId;
  const scenarios = scenariosLoading ? [] : scenariosState.items;
  const scenariosError = scenariosLoading ? "" : scenariosState.error;

  function resetScenarioForm() {
    setEditingScenarioId(null);
    setScenarioForm(makeInitialScenarioForm());
    setScenarioErrors({});
  }

  function handleModuleChange(nextModuleId) {
    if (onSelectModule) {
      onSelectModule(nextModuleId);
    } else {
      setLocalModuleId(nextModuleId);
      setLocalLessonId(null);
    }
    resetScenarioForm();
  }

  function handleLessonChange(nextLessonId) {
    if (onSelectLesson) {
      onSelectLesson(nextLessonId);
    } else {
      setLocalLessonId(nextLessonId);
    }
    resetScenarioForm();
  }

  function startEditScenario(scenario) {
    setEditingScenarioId(scenario.id);
    setScenarioForm({
      title: scenario.title || "",
      situation: scenario.situation || "",
      prompt: scenario.prompt || "",
      scenarioOrder: scenario.scenarioOrder ? String(scenario.scenarioOrder) : "",
      options: (scenario.options || []).map((option, index) => ({
        id: `existing-${option.id ?? index}`,
        label: option.label || "",
        feedback: option.feedback || "",
        recommended: Boolean(option.recommended),
        optionOrder: option.optionOrder ? String(option.optionOrder) : String(index + 1),
      })),
    });
    setScenarioErrors({});
    focusAndScroll(scenarioTitleRef);
  }

  function updateOption(index, field, value) {
    setScenarioForm(current => ({
      ...current,
      options: current.options.map((opt, idx) => (idx === index ? { ...opt, [field]: value } : opt)),
    }));
    setScenarioErrors(current => ({ ...current, options: undefined, optionRows: undefined }));
  }

  function addOptionRow() {
    setScenarioForm(current => ({
      ...current,
      options: [...current.options, createOptionDraft(current.options.length + 1, false)],
    }));
    setScenarioErrors(current => ({ ...current, options: undefined }));
  }

  function removeOptionRow(index) {
    if (scenarioForm.options.length <= 2) return;
    setScenarioForm(current => ({
      ...current,
      options: current.options.filter((_, idx) => idx !== index),
    }));
    setScenarioErrors(current => ({ ...current, options: undefined, optionRows: undefined }));
  }

  async function handleScenarioSubmit(event) {
    event.preventDefault();
    const check = validateScenarioForm({
      lessonId: selectedLessonId,
      ...scenarioForm,
    });
    if (!check.valid) {
      setScenarioErrors(check.errors);
      onFeedback("error", "Please fix the highlighted scenario fields before saving.");
      return;
    }

    setSavingScenario(true);
    setScenarioErrors({});
    try {
      const saved = editingScenarioId
        ? await updateAdminScenario(editingScenarioId, check.payload)
        : await createAdminScenario(check.payload);
      setScenariosReload(value => value + 1);
      resetScenarioForm();
      const label = saved.title || "Interactive scenario";
      onFeedback(
        "success",
        editingScenarioId ? `Updated scenario “${label}”.` : `Created scenario “${label}”.`,
      );
    } catch (error) {
      onFeedback("error", contentAdminError(error, editingScenarioId ? "update-scenario" : "create-scenario"));
    } finally {
      setSavingScenario(false);
    }
  }

  async function confirmDelete() {
    if (!pendingDelete) return;
    setDeleting(true);
    try {
      await deleteAdminScenario(pendingDelete.id);
      if (editingScenarioId === pendingDelete.id) resetScenarioForm();
      setScenariosReload(value => value + 1);
      onFeedback("success", `Deleted scenario “${pendingDelete.label}”.`);
      setPendingDelete(null);
    } catch (error) {
      onFeedback("error", contentAdminError(error, "delete-scenario"));
      setPendingDelete(null);
    } finally {
      setDeleting(false);
    }
  }

  return (
    <section className="settings-card admin-panel" aria-labelledby="admin-scenarios-heading">
      <div className="admin-panel-header">
        <div>
          <h2 id="admin-scenarios-heading">Interactive classroom scenarios</h2>
          <p className="muted">
            Choose a module and lesson to author scenario situations, choices, and immediate feedback.
          </p>
        </div>
      </div>

      {modules.length === 0 ? (
        <div className="admin-empty-box">
          <p>Create a learning module and at least one lesson before authoring scenarios.</p>
        </div>
      ) : (
        <>
          <div className="admin-selector-bar">
            <div className="form-field">
              <label htmlFor="scenario-module-select">Module</label>
              <select
                id="scenario-module-select"
                value={selectedModuleId ?? ""}
                onChange={event => handleModuleChange(Number(event.target.value))}
              >
                {modules.map(mod => (
                  <option key={mod.id} value={mod.id}>
                    {mod.title}
                  </option>
                ))}
              </select>
            </div>

            <div className="form-field">
              <label htmlFor="scenario-lesson-select">Lesson</label>
              <select
                id="scenario-lesson-select"
                value={selectedLessonId ?? ""}
                disabled={lessonsLoading || lessons.length === 0}
                onChange={event => handleLessonChange(Number(event.target.value))}
              >
                {lessons.length === 0 ? (
                  <option value="">No lessons in this module</option>
                ) : (
                  lessons.map(lesson => (
                    <option key={lesson.id} value={lesson.id}>
                      {lesson.lessonOrder ? `${lesson.lessonOrder}. ` : ""}
                      {lesson.title}
                    </option>
                  ))
                )}
              </select>
            </div>
          </div>

          {lessonsState.error && !lessonsLoading && (
            <p className="message message-error" role="alert">{lessonsState.error}</p>
          )}

          {!selectedLessonId && !lessonsLoading ? (
            <div className="admin-empty-box">
              <p>This module has no lessons yet. Add a lesson in the Modules &amp; Lessons tab first.</p>
            </div>
          ) : scenariosLoading ? (
            <p className="muted" role="status" aria-busy="true">Loading scenarios…</p>
          ) : scenariosError ? (
            <div className="admin-error-stack">
              <p className="message message-error" role="alert">{scenariosError}</p>
              <button
                type="button"
                className="secondary-button"
                onClick={() => setScenariosReload(value => value + 1)}
              >
                Try again
              </button>
            </div>
          ) : (
            <div className="admin-content-grid">
              <div className="admin-column">
                <div className="admin-form-header">
                  <h3>Existing scenarios</h3>
                  <span className="admin-count-badge">{scenarios.length} total</span>
                </div>
                {scenarios.length === 0 ? (
                  <div className="admin-empty-box">
                    <p>No interactive scenarios for this lesson yet.</p>
                  </div>
                ) : (
                  <ol className="admin-item-list">
                    {scenarios.map((scenario, index) => (
                      <li key={scenario.id} className="admin-item-card">
                        <div className="admin-item-summary">
                          <div className="admin-item-title-row">
                            <span className="admin-order-pill">
                              Order {scenario.scenarioOrder ?? index + 1}
                            </span>
                            <strong>{scenario.title || `Scenario ${index + 1}`}</strong>
                          </div>
                          <p className="admin-item-excerpt">{scenario.situation}</p>
                          <span className="admin-item-meta">
                            {scenario.options?.length === 1
                              ? "1 response option"
                              : `${scenario.options?.length || 0} response options`}
                          </span>
                          {scenario.options?.length > 0 && (
                            <details className="admin-scenario-preview">
                              <summary>Preview options &amp; feedback</summary>
                              <ul className="admin-scenario-preview-list">
                                {scenario.options.map((option, optIdx) => (
                                  <li key={option.id ?? optIdx}>
                                    <div className="admin-scenario-preview-head">
                                      <strong>{option.label}</strong>
                                      {option.recommended && (
                                        <span className="admin-recommended-pill">Recommended</span>
                                      )}
                                    </div>
                                    <p className="muted">{option.feedback}</p>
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
                            onClick={() => startEditScenario(scenario)}
                          >
                            Edit
                          </button>
                          <button
                            type="button"
                            className="danger-outline-button admin-small-button"
                            onClick={() => setPendingDelete({
                              id: scenario.id,
                              label: scenario.title || `Scenario ${index + 1}`,
                              title: `Delete “${scenario.title || `Scenario ${index + 1}`}”?`,
                              description: "This permanently removes the scenario, its response options, and any saved teacher responses for it.",
                            })}
                          >
                            Delete
                          </button>
                        </div>
                      </li>
                    ))}
                  </ol>
                )}
              </div>

              <form className="form admin-subform admin-column" onSubmit={handleScenarioSubmit} noValidate>
                <div className="admin-form-header">
                  <h3>{editingScenarioId ? "Edit scenario" : "Create scenario"}</h3>
                  {editingScenarioId && (
                    <button
                      type="button"
                      className="secondary-button admin-small-button"
                      onClick={resetScenarioForm}
                    >
                      Cancel edit
                    </button>
                  )}
                </div>

                <div className="admin-two-col">
                  <div className="form-field">
                    <label htmlFor="scenario-title">Scenario title (optional)</label>
                    <input
                      ref={scenarioTitleRef}
                      id="scenario-title"
                      type="text"
                      maxLength={255}
                      value={scenarioForm.title}
                      aria-invalid={Boolean(scenarioErrors.title)}
                      onChange={event => {
                        setScenarioForm(current => ({ ...current, title: event.target.value }));
                        setScenarioErrors(current => ({ ...current, title: undefined }));
                      }}
                    />
                    {scenarioErrors.title && (
                      <span className="field-error" role="alert">{scenarioErrors.title}</span>
                    )}
                  </div>

                  <div className="form-field">
                    <label htmlFor="scenario-order">Scenario order</label>
                    <input
                      id="scenario-order"
                      type="number"
                      min={1}
                      step={1}
                      placeholder={String(scenarios.length + 1)}
                      value={scenarioForm.scenarioOrder}
                      aria-invalid={Boolean(scenarioErrors.scenarioOrder)}
                      onChange={event => {
                        setScenarioForm(current => ({ ...current, scenarioOrder: event.target.value }));
                        setScenarioErrors(current => ({ ...current, scenarioOrder: undefined }));
                      }}
                    />
                    {scenarioErrors.scenarioOrder && (
                      <span className="field-error" role="alert">{scenarioErrors.scenarioOrder}</span>
                    )}
                  </div>
                </div>

                <div className="form-field">
                  <label htmlFor="scenario-situation">Classroom situation</label>
                  <textarea
                    id="scenario-situation"
                    rows={3}
                    required
                    maxLength={2000}
                    value={scenarioForm.situation}
                    aria-invalid={Boolean(scenarioErrors.situation)}
                    onChange={event => {
                      setScenarioForm(current => ({ ...current, situation: event.target.value }));
                      setScenarioErrors(current => ({ ...current, situation: undefined }));
                    }}
                  />
                  {scenarioErrors.situation && (
                    <span className="field-error" role="alert">{scenarioErrors.situation}</span>
                  )}
                </div>

                <div className="form-field">
                  <label htmlFor="scenario-prompt">Decision prompt (optional)</label>
                  <input
                    id="scenario-prompt"
                    type="text"
                    maxLength={1000}
                    placeholder="What should the teacher do next?"
                    value={scenarioForm.prompt}
                    aria-invalid={Boolean(scenarioErrors.prompt)}
                    onChange={event => {
                      setScenarioForm(current => ({ ...current, prompt: event.target.value }));
                      setScenarioErrors(current => ({ ...current, prompt: undefined }));
                    }}
                  />
                  {scenarioErrors.prompt && (
                    <span className="field-error" role="alert">{scenarioErrors.prompt}</span>
                  )}
                </div>

                <fieldset className="admin-options-fieldset">
                  <legend>Response options &amp; immediate feedback</legend>
                  <p className="muted admin-options-hint">
                    Provide at least two choices with feedback and mark at least one recommended option.
                    {editingScenarioId ? " Saving updated options replaces the existing choice list." : ""}
                  </p>
                  {scenarioErrors.options && (
                    <p className="field-error" role="alert">{scenarioErrors.options}</p>
                  )}

                  <div className="admin-options-list">
                    {scenarioForm.options.map((option, index) => {
                      const rowError = scenarioErrors.optionRows?.[index] || {};
                      const atMinOptions = scenarioForm.options.length <= 2;
                      return (
                        <div key={option.id} className="admin-option-editor">
                          <div className="admin-form-header">
                            <strong>Option {index + 1}</strong>
                            <button
                              type="button"
                              className="danger-outline-button admin-small-button"
                              disabled={atMinOptions}
                              title={atMinOptions ? "Interactive scenarios require at least two options." : undefined}
                              onClick={() => removeOptionRow(index)}
                            >
                              Remove
                            </button>
                          </div>

                          <div className="form-field">
                            <label htmlFor={`option-label-${index}`}>Choice label</label>
                            <input
                              id={`option-label-${index}`}
                              type="text"
                              maxLength={500}
                              value={option.label}
                              aria-invalid={Boolean(rowError.label)}
                              onChange={event => updateOption(index, "label", event.target.value)}
                            />
                            {rowError.label && (
                              <span className="field-error" role="alert">{rowError.label}</span>
                            )}
                          </div>

                          <div className="form-field">
                            <label htmlFor={`option-feedback-${index}`}>Immediate feedback</label>
                            <textarea
                              id={`option-feedback-${index}`}
                              rows={2}
                              maxLength={2000}
                              value={option.feedback}
                              aria-invalid={Boolean(rowError.feedback)}
                              onChange={event => updateOption(index, "feedback", event.target.value)}
                            />
                            {rowError.feedback && (
                              <span className="field-error" role="alert">{rowError.feedback}</span>
                            )}
                          </div>

                          <div className="admin-option-footer">
                            <label className="admin-checkbox-label">
                              <input
                                type="checkbox"
                                checked={Boolean(option.recommended)}
                                onChange={event => updateOption(index, "recommended", event.target.checked)}
                              />
                              <span>Recommended choice</span>
                            </label>

                            <label className="admin-inline-order">
                              <span>Order</span>
                              <input
                                type="number"
                                min={1}
                                step={1}
                                value={option.optionOrder}
                                aria-invalid={Boolean(rowError.optionOrder)}
                                onChange={event => updateOption(index, "optionOrder", event.target.value)}
                              />
                            </label>
                          </div>
                          {rowError.optionOrder && (
                            <span className="field-error" role="alert">{rowError.optionOrder}</span>
                          )}
                        </div>
                      );
                    })}
                  </div>

                  <button type="button" className="secondary-button admin-small-button" onClick={addOptionRow}>
                    Add response option
                  </button>
                </fieldset>

                <div className="admin-form-actions">
                  <button type="submit" className="primary-button" disabled={savingScenario}>
                    {savingScenario ? "Saving…" : editingScenarioId ? "Save scenario changes" : "Create scenario"}
                  </button>
                </div>
              </form>
            </div>
          )}
        </>
      )}

      <ConfirmDeleteDialog
        open={Boolean(pendingDelete)}
        title={pendingDelete?.title}
        description={pendingDelete?.description}
        confirmLabel="Delete scenario"
        busy={deleting}
        onCancel={() => setPendingDelete(null)}
        onConfirm={confirmDelete}
      />
    </section>
  );
}
