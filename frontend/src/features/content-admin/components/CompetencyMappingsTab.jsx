import { useEffect, useState } from "react";
import {
  contentAdminError,
  createAdminCompetency,
  deleteCompetencyModule,
  listAdminCompetencies,
  listCompetencyModules,
  upsertCompetencyModule,
} from "../api/contentAdminApi";
import {
  parsePositiveInt,
  validateCompetencyForm,
  validateMappingForm,
} from "../lib/contentValidation";
import ConfirmDeleteDialog from "./ConfirmDeleteDialog";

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

  // Create competency form
  const [competencyName, setCompetencyName] = useState("");
  const [competencyErrors, setCompetencyErrors] = useState({});
  const [savingCompetency, setSavingCompetency] = useState(false);

  // Assign module form
  const [assignModuleId, setAssignModuleId] = useState("");
  const [assignDisplayOrder, setAssignDisplayOrder] = useState("1");
  const [assignErrors, setAssignErrors] = useState({});
  const [savingMapping, setSavingMapping] = useState(false);

  // Inline display-order edits keyed by moduleId
  const [orderDrafts, setOrderDrafts] = useState({});
  const [updatingModuleId, setUpdatingModuleId] = useState(null);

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
    setOrderDrafts({});
    setAssignErrors({});
  }

  async function handleCreateCompetency(event) {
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
      const created = await createAdminCompetency(check.payload);
      setCompetencyName("");
      setChosenCompetencyId(created?.competencyId ?? null);
      setCompetencyReload(value => value + 1);
      onFeedback("success", `Created competency “${created.name}”.`);
    } catch (error) {
      onFeedback("error", contentAdminError(error, "create-competency"));
    } finally {
      setSavingCompetency(false);
    }
  }

  async function handleAssignModule(event) {
    event.preventDefault();
    const check = validateMappingForm({
      competencyId: selectedCompetencyId,
      moduleId: activeAssignModuleId,
      displayOrder: assignDisplayOrder,
    });
    if (!check.valid) {
      setAssignErrors(check.errors);
      onFeedback("error", "Please select a module and valid display order.");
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
      setAssignDisplayOrder(String(mappings.length + 2));
      onFeedback("success", `Assigned “${saved.title}” to ${selectedCompetency?.name || "competency"}.`);
    } catch (error) {
      onFeedback("error", contentAdminError(error, "save-mapping"));
    } finally {
      setSavingMapping(false);
    }
  }

  async function handleUpdateOrder(mapping) {
    const rawValue = orderDrafts[mapping.id] ?? String(mapping.displayOrder);
    const parsed = parsePositiveInt(rawValue);
    if (!parsed.ok || parsed.value === null) {
      onFeedback("error", "Display order must be a whole number greater than 0.");
      return;
    }
    setUpdatingModuleId(mapping.id);
    try {
      await upsertCompetencyModule(selectedCompetencyId, mapping.id, parsed.value);
      setMappingsReload(value => value + 1);
      onFeedback("success", `Updated display order for “${mapping.title}”.`);
    } catch (error) {
      onFeedback("error", contentAdminError(error, "update-mapping"));
    } finally {
      setUpdatingModuleId(null);
    }
  }

  async function confirmDelete() {
    if (!pendingDelete) return;
    setDeleting(true);
    try {
      await deleteCompetencyModule(selectedCompetencyId, pendingDelete.moduleId);
      setMappingsReload(value => value + 1);
      onFeedback(
        "success",
        `Removed “${pendingDelete.label}” from ${selectedCompetency?.name || "competency"}.`,
      );
      setPendingDelete(null);
    } catch (error) {
      onFeedback("error", contentAdminError(error, "delete-mapping"));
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
                </li>
              );
            })}
          </ul>
        )}

        <form className="form admin-subform" onSubmit={handleCreateCompetency} noValidate>
          <h3>Add competency</h3>
          <div className="form-field">
            <label htmlFor="competency-name">Competency name</label>
            <input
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
              {savingCompetency ? "Adding…" : "Add competency"}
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
              Ordered by display priority. Teachers see these modules when this competency needs support.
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
                {mappings.map(mapping => {
                  const draftValue = orderDrafts[mapping.id] ?? String(mapping.displayOrder);
                  return (
                    <li key={mapping.id} className="admin-item-card">
                      <div className="admin-item-summary">
                        <div className="admin-item-title-row">
                          <span className="admin-order-pill">Priority {mapping.displayOrder}</span>
                          <strong>{mapping.title}</strong>
                        </div>
                        {mapping.description && (
                          <p className="admin-item-excerpt">{mapping.description}</p>
                        )}
                      </div>
                      <div className="admin-mapping-controls">
                        <label className="admin-inline-order">
                          <span>Order</span>
                          <input
                            type="number"
                            min={1}
                            step={1}
                            value={draftValue}
                            aria-label={`Display order for ${mapping.title}`}
                            onChange={event => setOrderDrafts(current => ({
                              ...current,
                              [mapping.id]: event.target.value,
                            }))}
                          />
                        </label>
                        <button
                          type="button"
                          className="secondary-button admin-small-button"
                          disabled={updatingModuleId === mapping.id}
                          onClick={() => handleUpdateOrder(mapping)}
                        >
                          {updatingModuleId === mapping.id ? "Saving…" : "Update order"}
                        </button>
                        <button
                          type="button"
                          className="danger-outline-button admin-small-button"
                          onClick={() => setPendingDelete({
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
                  );
                })}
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
                  <div className="admin-two-col">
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

                    <div className="form-field">
                      <label htmlFor="mapping-display-order">Display order</label>
                      <input
                        id="mapping-display-order"
                        type="number"
                        min={1}
                        step={1}
                        required
                        value={assignDisplayOrder}
                        aria-invalid={Boolean(assignErrors.displayOrder)}
                        onChange={event => {
                          setAssignDisplayOrder(event.target.value);
                          setAssignErrors(current => ({ ...current, displayOrder: undefined }));
                        }}
                      />
                      {assignErrors.displayOrder && (
                        <span className="field-error" role="alert">{assignErrors.displayOrder}</span>
                      )}
                    </div>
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
        confirmLabel="Remove mapping"
        busy={deleting}
        onCancel={() => setPendingDelete(null)}
        onConfirm={confirmDelete}
      />
    </div>
  );
}
