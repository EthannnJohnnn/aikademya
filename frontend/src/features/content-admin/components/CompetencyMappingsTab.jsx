import { useEffect, useRef, useState } from "react";
import {
  contentAdminError,
  createAdminCompetency,
  deleteAdminCompetency,
  deleteCompetencyModule,
  listAdminCompetencies,
  listCompetencyModules,
  reorderCompetencyModules,
  updateAdminCompetency,
  upsertCompetencyModule,
} from "../api/contentAdminApi";
import {
  moveItemInList,
  validateCompetencyForm,
  validateMappingForm,
} from "../lib/contentValidation";
import ConfirmDeleteDialog from "./ConfirmDeleteDialog";

function focusAndScroll(ref) {
  if (!ref.current) return;
  if (typeof window !== "undefined" && typeof ref.current.scrollIntoView === "function") {
    const reduced = window.matchMedia?.("(prefers-reduced-motion: reduce)").matches;
    ref.current.scrollIntoView({ behavior: reduced ? "auto" : "smooth", block: "center" });
  }
  ref.current.focus?.();
}

export default function CompetencyMappingsTab({ modules, onFeedback }) {
  const [competencyReload, setCompetencyReload] = useState(0);
  const [competenciesState, setCompetenciesState] = useState({
    status: "loading",
    items: [],
    error: "",
  });

  const [chosenCompetencyId, setChosenCompetencyId] = useState(null);
  const competencies = competenciesState.items;
  const selectedCompetencyId = competencies.some(item => item.competencyId === chosenCompetencyId)
    ? chosenCompetencyId
    : (competencies[0]?.competencyId ?? null);
  const selectedCompetency = competencies.find(item => item.competencyId === selectedCompetencyId) ?? null;

  const [mappingsReload, setMappingsReload] = useState(0);
  const [mappingsState, setMappingsState] = useState({
    competencyId: null,
    items: [],
    error: "",
  });
  const [reorderingMappings, setReorderingMappings] = useState(false);

  // Create / edit competency form
  const [editingCompetencyId, setEditingCompetencyId] = useState(null);
  const [competencyName, setCompetencyName] = useState("");
  const [competencyErrors, setCompetencyErrors] = useState({});
  const [savingCompetency, setSavingCompetency] = useState(false);
  const competencyInputRef = useRef(null);

  // Assign module form
  const [assignModuleId, setAssignModuleId] = useState("");
  const [assignErrors, setAssignErrors] = useState({});
  const [savingMapping, setSavingMapping] = useState(false);

  // Delete confirmation dialog state
  const [pendingDelete, setPendingDelete] = useState(null);
  const [deleting, setDeleting] = useState(false);

  useEffect(() => {
    let active = true;
    const controller = new AbortController();
    listAdminCompetencies(controller.signal)
      .then(items => {
        if (active) setCompetenciesState({ status: "ready", items, error: "" });
      })
      .catch(error => {
        if (active && error.name !== "AbortError") {
          setCompetenciesState({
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
  }, [competencyReload]);

  useEffect(() => {
    if (!selectedCompetencyId) return undefined;
    let active = true;
    const controller = new AbortController();
    listCompetencyModules(selectedCompetencyId, controller.signal)
      .then(items => {
        if (active) setMappingsState({ competencyId: selectedCompetencyId, items, error: "" });
      })
      .catch(error => {
        if (active && error.name !== "AbortError") {
          setMappingsState({
            competencyId: selectedCompetencyId,
            items: [],
            error: contentAdminError(error, "load"),
          });
        }
      });
    return () => {
      active = false;
      controller.abort();
    };
  }, [selectedCompetencyId, mappingsReload]);

  const mappingsLoading = selectedCompetencyId !== null && mappingsState.competencyId !== selectedCompetencyId;
  const mappings = mappingsLoading ? [] : mappingsState.items;
  const mappingsError = mappingsLoading ? "" : mappingsState.error;

  const assignedModuleIds = new Set(mappings.map(item => item.id));
  const unassignedModules = modules.filter(mod => !assignedModuleIds.has(mod.id));
  const activeAssignModuleId = unassignedModules.some(mod => String(mod.id) === String(assignModuleId))
    ? assignModuleId
    : (unassignedModules[0] ? String(unassignedModules[0].id) : "");

  function selectCompetency(competencyId) {
    setChosenCompetencyId(competencyId);
    setAssignErrors({});
  }

  function startEditCompetency(comp) {
    setEditingCompetencyId(comp.competencyId);
    setCompetencyName(comp.name || "");
    setCompetencyErrors({});
    focusAndScroll(competencyInputRef);
  }

  function resetCompetencyForm() {
    setEditingCompetencyId(null);
    setCompetencyName("");
    setCompetencyErrors({});
  }

  async function handleSaveCompetency(event) {
    event.preventDefault();
    const check = validateCompetencyForm({ name: competencyName });
    if (!check.valid) {
      setCompetencyErrors(check.errors);
      onFeedback("error", "Enter a competency name before saving.");
      return;
    }

    setSavingCompetency(true);
    setCompetencyErrors({});
    try {
      const saved = editingCompetencyId
        ? await updateAdminCompetency(editingCompetencyId, check.payload)
        : await createAdminCompetency(check.payload);
      resetCompetencyForm();
      setChosenCompetencyId(saved?.competencyId ?? selectedCompetencyId);
      setCompetencyReload(value => value + 1);
      onFeedback(
        "success",
        editingCompetencyId
          ? `Renamed competency to “${saved.name}”.`
          : `Created competency “${saved.name}”.`,
      );
    } catch (error) {
      onFeedback("error", contentAdminError(error, editingCompetencyId ? "update-competency" : "create-competency"));
    } finally {
      setSavingCompetency(false);
    }
  }

  async function handleAssignModule(event) {
    event.preventDefault();
    const nextOrder = mappings.length + 1;
    const check = validateMappingForm({
      competencyId: selectedCompetencyId,
      moduleId: activeAssignModuleId,
      displayOrder: nextOrder,
    });
    if (!check.valid) {
      setAssignErrors(check.errors);
      onFeedback("error", "Please select a module to assign.");
      return;
    }

    setSavingMapping(true);
    setAssignErrors({});
    try {
      const saved = await upsertCompetencyModule(
        check.payload.competencyId,
        check.payload.moduleId,
        check.payload.displayOrder,
      );
      setMappingsReload(value => value + 1);
      onFeedback("success", `Assigned “${saved.title}” to ${selectedCompetency?.name || "competency"}.`);
    } catch (error) {
      onFeedback("error", contentAdminError(error, "save-mapping"));
    } finally {
      setSavingMapping(false);
    }
  }

  async function handleMoveMapping(index, direction) {
    const reordered = moveItemInList(mappings, index, direction);
    if (!reordered || !selectedCompetencyId) return;
    setReorderingMappings(true);
    try {
      const updated = await reorderCompetencyModules(
        selectedCompetencyId,
        reordered.map(item => item.id),
      );
      setMappingsState({ competencyId: selectedCompetencyId, items: updated, error: "" });
      onFeedback("success", "Updated recommended module priority.");
    } catch (error) {
      onFeedback("error", contentAdminError(error, "reorder-mappings"));
    } finally {
      setReorderingMappings(false);
    }
  }

  async function confirmDelete() {
    if (!pendingDelete) return;
    setDeleting(true);
    try {
      if (pendingDelete.kind === "competency") {
        await deleteAdminCompetency(pendingDelete.competencyId);
        if (editingCompetencyId === pendingDelete.competencyId) resetCompetencyForm();
        if (selectedCompetencyId === pendingDelete.competencyId) setChosenCompetencyId(null);
        setCompetencyReload(value => value + 1);
        onFeedback("success", `Deleted competency “${pendingDelete.label}”.`);
      } else {
        await deleteCompetencyModule(selectedCompetencyId, pendingDelete.moduleId);
        setMappingsReload(value => value + 1);
        onFeedback(
          "success",
          `Removed “${pendingDelete.label}” from ${selectedCompetency?.name || "competency"}.`,
        );
      }
      setPendingDelete(null);
    } catch (error) {
      onFeedback(
        "error",
        contentAdminError(error, pendingDelete.kind === "competency" ? "delete-competency" : "delete-mapping"),
      );
      setPendingDelete(null);
    } finally {
      setDeleting(false);
    }
  }

  return (
    <div className="admin-content-grid">
      <section className="settings-card admin-panel" aria-labelledby="admin-competencies-heading">
        <div className="admin-panel-header">
          <div>
            <h2 id="admin-competencies-heading">Diagnostic competencies</h2>
            <p className="muted">
              Map competencies to recommended learning modules for teacher learning pathways.
            </p>
          </div>
          {competenciesState.status === "ready" && (
            <span className="admin-count-badge">{competencies.length} total</span>
          )}
        </div>

        {competenciesState.status === "loading" ? (
          <p className="muted" role="status" aria-busy="true">Loading competencies…</p>
        ) : competenciesState.status === "error" ? (
          <div className="admin-error-stack">
            <p className="message message-error" role="alert">{competenciesState.error}</p>
            <button
              type="button"
              className="secondary-button"
              onClick={() => {
                setCompetenciesState({ status: "loading", items: [], error: "" });
                setCompetencyReload(value => value + 1);
              }}
            >
              Try again
            </button>
          </div>
        ) : competencies.length === 0 ? (
          <div className="admin-empty-box">
            <p>No competencies defined yet. Add a competency below.</p>
          </div>
        ) : (
          <ul className="admin-item-list">
            {competencies.map(comp => {
              const isSelected = comp.competencyId === selectedCompetencyId;
              return (
                <li key={comp.competencyId} className={`admin-item-card${isSelected ? " is-selected" : ""}`}>
                  <button
                    type="button"
                    className="admin-item-select"
                    aria-pressed={isSelected}
                    onClick={() => selectCompetency(comp.competencyId)}
                  >
                    <strong>{comp.name}</strong>
                    <span className="admin-item-meta">Competency #{comp.competencyId}</span>
                  </button>
                  <div className="admin-item-actions">
                    <button
                      type="button"
                      className="secondary-button admin-small-button"
                      onClick={() => startEditCompetency(comp)}
                    >
                      Rename
                    </button>
                    <button
                      type="button"
                      className="danger-outline-button admin-small-button"
                      onClick={() => setPendingDelete({
                        kind: "competency",
                        competencyId: comp.competencyId,
                        label: comp.name,
                        title: `Delete “${comp.name}”?`,
                        description: "This removes the competency and its module mappings. Competencies referenced by diagnostic questions or scores cannot be deleted.",
                      })}
                    >
                      Delete
                    </button>
                  </div>
                </li>
              );
            })}
          </ul>
        )}

        <form className="form admin-subform" onSubmit={handleSaveCompetency} noValidate>
          <div className="admin-form-header">
            <h3>{editingCompetencyId ? "Rename competency" : "Add competency"}</h3>
            {editingCompetencyId && (
              <button
                type="button"
                className="secondary-button admin-small-button"
                onClick={resetCompetencyForm}
              >
                Cancel edit
              </button>
            )}
          </div>
          <div className="form-field">
            <label htmlFor="competency-name">Competency name</label>
            <input
              ref={competencyInputRef}
              id="competency-name"
              type="text"
              required
              maxLength={255}
              placeholder="e.g., Prompt Construction"
              value={competencyName}
              aria-invalid={Boolean(competencyErrors.name)}
              onChange={event => {
                setCompetencyName(event.target.value);
                setCompetencyErrors({});
              }}
            />
            {competencyErrors.name && (
              <span className="field-error" role="alert">{competencyErrors.name}</span>
            )}
          </div>
          <div className="admin-form-actions">
            <button type="submit" className="primary-button" disabled={savingCompetency}>
              {savingCompetency
                ? "Saving…"
                : editingCompetencyId
                  ? "Save competency name"
                  : "Add competency"}
            </button>
          </div>
        </form>
      </section>

      <section className="settings-card admin-panel" aria-labelledby="admin-mappings-heading">
        <div className="admin-panel-header">
          <div>
            <h2 id="admin-mappings-heading">
              {selectedCompetency
                ? `Recommended modules for ${selectedCompetency.name}`
                : "Recommended module mappings"}
            </h2>
            <p className="muted">
              Ordered by display priority. Use Up/Down to adjust recommendation order without conflicts.
            </p>
          </div>
          {selectedCompetency && !mappingsLoading && (
            <span className="admin-count-badge">{mappings.length} linked</span>
          )}
        </div>

        {!selectedCompetency ? (
          <div className="admin-empty-box">
            <p>Select or add a competency on the left to map recommended modules.</p>
          </div>
        ) : mappingsLoading ? (
          <p className="muted" role="status" aria-busy="true">Loading mapped modules…</p>
        ) : mappingsError ? (
          <div className="admin-error-stack">
            <p className="message message-error" role="alert">{mappingsError}</p>
            <button
              type="button"
              className="secondary-button"
              onClick={() => setMappingsReload(value => value + 1)}
            >
              Try again
            </button>
          </div>
        ) : (
          <>
            {mappings.length === 0 ? (
              <div className="admin-empty-box">
                <p>No modules mapped to this competency yet. Assign a module below.</p>
              </div>
            ) : (
              <ol className="admin-item-list">
                {mappings.map((mapping, index) => (
                  <li key={mapping.id} className="admin-item-card">
                    <div className="admin-item-summary">
                      <div className="admin-item-title-row">
                        <span className="admin-order-pill">Priority {index + 1}</span>
                        <strong>{mapping.title}</strong>
                      </div>
                      {mapping.description && (
                        <p className="admin-item-excerpt">{mapping.description}</p>
                      )}
                    </div>
                    <div className="admin-mapping-controls">
                      <button
                        type="button"
                        className="secondary-button admin-small-button"
                        disabled={reorderingMappings || index === 0}
                        aria-label={`Move ${mapping.title} up`}
                        onClick={() => handleMoveMapping(index, -1)}
                      >
                        ↑ Up
                      </button>
                      <button
                        type="button"
                        className="secondary-button admin-small-button"
                        disabled={reorderingMappings || index === mappings.length - 1}
                        aria-label={`Move ${mapping.title} down`}
                        onClick={() => handleMoveMapping(index, 1)}
                      >
                        ↓ Down
                      </button>
                      <button
                        type="button"
                        className="danger-outline-button admin-small-button"
                        onClick={() => setPendingDelete({
                          kind: "mapping",
                          moduleId: mapping.id,
                          label: mapping.title,
                          title: `Remove “${mapping.title}” mapping?`,
                          description: `This unlinks “${mapping.title}” from “${selectedCompetency.name}”. The learning module itself will not be deleted.`,
                        })}
                      >
                        Remove
                      </button>
                    </div>
                  </li>
                ))}
              </ol>
            )}

            <form className="form admin-subform" onSubmit={handleAssignModule} noValidate>
              <h3>Assign module to competency</h3>
              {unassignedModules.length === 0 ? (
                <p className="muted">
                  {modules.length === 0
                    ? "Create a learning module first in the Modules & Lessons tab."
                    : "All existing modules are already linked to this competency."}
                </p>
              ) : (
                <>
                  <div className="form-field">
                    <label htmlFor="mapping-module-select">Learning module</label>
                    <select
                      id="mapping-module-select"
                      value={activeAssignModuleId}
                      aria-invalid={Boolean(assignErrors.moduleId)}
                      onChange={event => {
                        setAssignModuleId(event.target.value);
                        setAssignErrors(current => ({ ...current, moduleId: undefined }));
                      }}
                    >
                      {unassignedModules.map(mod => (
                        <option key={mod.id} value={mod.id}>
                          {mod.title}
                        </option>
                      ))}
                    </select>
                    {assignErrors.moduleId && (
                      <span className="field-error" role="alert">{assignErrors.moduleId}</span>
                    )}
                  </div>
                  <div className="admin-form-actions">
                    <button type="submit" className="primary-button" disabled={savingMapping}>
                      {savingMapping ? "Assigning…" : "Assign module"}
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
        title={pendingDelete?.title}
        description={pendingDelete?.description}
        confirmLabel={pendingDelete?.kind === "competency" ? "Delete competency" : "Remove mapping"}
        busy={deleting}
        onCancel={() => setPendingDelete(null)}
        onConfirm={confirmDelete}
      />
    </div>
  );
}
