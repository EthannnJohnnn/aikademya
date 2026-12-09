import { useEffect, useState } from "react";
import { getLessonScenarios, scenarioError, submitScenarioResponse } from "../api/scenarioApi";
import { isValidOption, isValidScenario, summarizeScenarios } from "../lib/scenarioActivity";

function optionLetter(idx) {
  return String.fromCharCode(65 + (idx % 26));
}

function ScenarioCard({
  scenario,
  position,
  total,
  selectedOptionId,
  saving,
  saveError,
  onSelect,
  onSubmit,
}) {
  if (!isValidScenario(scenario)) {
    return (
      <article className="scenario-activity-card">
        <p className="message message-error" role="alert">This scenario is unavailable.</p>
      </article>
    );
  }

  const validOptions = scenario.options.filter(isValidOption);
  const attempt = scenario.attempt;
  const activeSelection = selectedOptionId ?? attempt?.selectedOptionId ?? null;
  const alreadyCheckedSelection = Boolean(attempt && activeSelection === attempt.selectedOptionId);
  const statusLabel = attempt
    ? (attempt.recommended ? "Recommended choice" : "Feedback reviewed")
    : "Not attempted";
  const statusClass = attempt
    ? (attempt.recommended ? " is-recommended" : " is-reviewed")
    : "";
  const buttonLabel = saving
    ? "Checking…"
    : alreadyCheckedSelection
      ? "Response checked"
      : attempt
        ? "Check new response"
        : "Check response";

  return (
    <article className="scenario-activity-card">
      <div className="scenario-card-header">
        <div>
          <span className="eyebrow">
            {total > 1 ? `Classroom scenario ${position} of ${total}` : "Classroom scenario"}
          </span>
          {scenario.title?.trim() && <h5 className="scenario-card-title">{scenario.title.trim()}</h5>}
        </div>
        {validOptions.length > 0 && (
          <span className={`scenario-status-pill${statusClass}`}>{statusLabel}</span>
        )}
      </div>

      <div className="scenario-situation-box">
        <p className="scenario-situation-label">Classroom situation</p>
        <p className="scenario-situation-text">{scenario.situation}</p>
      </div>

      {validOptions.length > 0 ? (
        <div className="scenario-interaction">
          <fieldset className="scenario-options-fieldset">
            <legend>{scenario.prompt?.trim() || "How would you handle this classroom situation?"}</legend>
            <div className="scenario-options-list">
              {validOptions.map((option, idx) => {
                const isSelected = activeSelection === option.id;
                const isLastSubmitted = attempt?.selectedOptionId === option.id;
                return (
                  <label
                    key={option.id}
                    className={`scenario-option-card${isSelected ? " is-selected" : ""}${isLastSubmitted && attempt.recommended ? " is-recommended" : ""}`}
                  >
                    <input
                      type="radio"
                      name={`lesson-scenario-${scenario.id}`}
                      value={option.id}
                      checked={isSelected}
                      disabled={saving}
                      onChange={() => onSelect?.(scenario.id, option.id)}
                    />
                    <span className="scenario-option-key" aria-hidden="true">{optionLetter(idx)}</span>
                    <span className="scenario-option-label">{option.label}</span>
                  </label>
                );
              })}
            </div>
          </fieldset>

          <div className="scenario-submit-row">
            <span className="scenario-submit-hint">
              {!activeSelection
                ? "Pick one option to view immediate guidance"
                : alreadyCheckedSelection
                  ? "Your latest response is recorded"
                  : "Ready to review guidance for your choice"}
            </span>
            <button
              type="button"
              className="primary-button scenario-submit-button"
              disabled={saving || !activeSelection || alreadyCheckedSelection}
              onClick={() => onSubmit?.(scenario.id, activeSelection)}
            >{buttonLabel}</button>
          </div>

          {saveError && <p className="message message-error scenario-save-error" role="alert">{saveError}</p>}

          {attempt && (
            <div
              className={`scenario-feedback${attempt.recommended ? " is-recommended" : " is-guidance"}`}
              role="status"
              aria-live="polite"
            >
              <p className="scenario-feedback-heading">
                {attempt.recommended ? "Recommended practice" : "Consider another approach"}
              </p>
              <p className="scenario-feedback-text">{attempt.feedback}</p>
              {!attempt.recommended && (
                <p className="scenario-feedback-hint">
                  Select another option above to compare the predefined classroom guidance.
                </p>
              )}
            </div>
          )}
        </div>
      ) : (
        <div className="lesson-unavailable-box" role="status">
          <p>Response options are unavailable for this scenario yet.</p>
        </div>
      )}
    </article>
  );
}

export function ScenarioList({
  scenarios,
  selections = {},
  savingById = {},
  errorsById = {},
  onSelect,
  onSubmit,
}) {
  if (!Array.isArray(scenarios) || !scenarios.length) return null;
  const summary = summarizeScenarios(scenarios);
  const summaryText = summary.total === 0
    ? null
    : summary.recommended === summary.total
      ? (summary.total === 1
        ? "Recommended practice found"
        : `All ${summary.total} recommended practices found`)
      : `${summary.attempted} of ${summary.total} practiced`;

  return (
    <section className="lesson-scenarios" aria-label="Practice scenarios">
      <div className="lesson-scenarios-header">
        <div>
          <h4>Practice scenarios</h4>
          <p className="muted">Apply this lesson to realistic classroom situations and review immediate guidance.</p>
        </div>
        {summaryText && (
          <span className={`scenario-summary-pill${summary.recommended === summary.total ? " is-complete" : ""}`}>
            {summaryText}
          </span>
        )}
      </div>

      <div className="lesson-scenarios-list">
        {scenarios.map((scenario, idx) => (
          <ScenarioCard
            key={isValidScenario(scenario) ? scenario.id : `invalid-scenario-${idx}`}
            scenario={scenario}
            position={idx + 1}
            total={scenarios.length}
            selectedOptionId={isValidScenario(scenario) ? selections[scenario.id] : null}
            saving={isValidScenario(scenario) ? Boolean(savingById[scenario.id]) : false}
            saveError={isValidScenario(scenario) ? errorsById[scenario.id] : ""}
            onSelect={onSelect}
            onSubmit={onSubmit}
          />
        ))}
      </div>
    </section>
  );
}

export default function LessonScenarios({ moduleId, lessonId, onSummaryChange }) {
  const [result, setResult] = useState({});
  const [attempt, setAttempt] = useState(0);
  const [selections, setSelections] = useState({});
  const [savingById, setSavingById] = useState({});
  const [errorsById, setErrorsById] = useState({});

  useEffect(() => {
    const controller = new AbortController();
    getLessonScenarios(moduleId, lessonId, controller.signal).then(scenarios => {
      if (!controller.signal.aborted) {
        setResult({ scenarios });
        onSummaryChange?.(summarizeScenarios(scenarios));
      }
    }).catch(error => {
      if (!controller.signal.aborted) setResult({ error: scenarioError(error) });
    });
    return () => controller.abort();
  }, [moduleId, lessonId, attempt, onSummaryChange]);

  function handleSelect(scenarioId, optionId) {
    setSelections(current => ({ ...current, [scenarioId]: optionId }));
    setErrorsById(current => ({ ...current, [scenarioId]: "" }));
  }

  async function handleSubmit(scenarioId, optionId) {
    setSavingById(current => ({ ...current, [scenarioId]: true }));
    setErrorsById(current => ({ ...current, [scenarioId]: "" }));
    try {
      const savedAttempt = await submitScenarioResponse(moduleId, lessonId, scenarioId, optionId);
      setResult(current => {
        const nextScenarios = current.scenarios.map(item =>
          item?.id === scenarioId ? { ...item, attempt: savedAttempt } : item);
        onSummaryChange?.(summarizeScenarios(nextScenarios));
        return { scenarios: nextScenarios };
      });
      setSelections(current => ({ ...current, [scenarioId]: savedAttempt.selectedOptionId }));
    } catch (error) {
      setErrorsById(current => ({ ...current, [scenarioId]: scenarioError(error, true) }));
    } finally {
      setSavingById(current => ({ ...current, [scenarioId]: false }));
    }
  }

  if (result.error) {
    return (
      <section className="lesson-scenarios lesson-scenarios-error" role="alert">
        <p className="message message-error">{result.error}</p>
        <button
          type="button"
          className="secondary-button"
          onClick={() => {
            setResult({});
            setAttempt(n => n + 1);
          }}
        >Try again</button>
      </section>
    );
  }

  if (!result.scenarios) {
    return <p className="muted lesson-scenarios-loading" role="status">Loading practice scenarios…</p>;
  }

  return (
    <ScenarioList
      scenarios={result.scenarios}
      selections={selections}
      savingById={savingById}
      errorsById={errorsById}
      onSelect={handleSelect}
      onSubmit={handleSubmit}
    />
  );
}
