import { useEffect, useState } from "react";
import {
  contentAdminError,
  createAdminLesson,
  createAdminModule,
  deleteAdminLesson,
  deleteAdminModule,
  listAdminLessons,
  listAdminModules,
  updateAdminLesson,
  updateAdminModule,
} from "../api/contentAdminApi";
import { validateLessonForm, validateModuleForm } from "../lib/contentValidation";
import ConfirmDeleteDialog from "./ConfirmDeleteDialog";

const emptyModuleForm = { title: "", description: "" };
const emptyLessonForm = {
  title: "",
  contentText: "",
  imageUrl: "",
  imageAlt: "",
  lessonOrder: "",
};

export default function ModulesLessonsTab({
  modules,
  onModulesChanged,
  onFeedback,
}) {
  const [chosenModuleId, setChosenModuleId] = useState(null);
  const selectedModuleId = modules.some(item => item.id === chosenModuleId)
    ? chosenModuleId
    : (modules[0]?.id ?? null);
  const selectedModule = modules.find(item => item.id === selectedModuleId) ?? null;

  // Module form state
  const [editingModuleId, setEditingModuleId] = useState(null);
  const [moduleForm, setModuleForm] = useState(emptyModuleForm);
  const [moduleErrors, setModuleErrors] = useState({});
  const [savingModule, setSavingModule] = useState(false);

  // Lessons state for selected module
  const [lessonsReload, setLessonsReload] = useState(0);
  const [lessonsState, setLessonsState] = useState({
    moduleId: null,
    items: [],
    error: "",
  });

  // Lesson form state
  const [editingLessonId, setEditingLessonId] = useState(null);
  const [lessonForm, setLessonForm] = useState(emptyLessonForm);
  const [lessonErrors, setLessonErrors] = useState({});
  const [savingLesson, setSavingLesson] = useState(false);

  // Delete confirmation dialog state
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
  }, [selectedModuleId, lessonsReload]);

  const lessonsLoading = selectedModuleId !== null && lessonsState.moduleId !== selectedModuleId;
  const lessons = lessonsLoading ? [] : lessonsState.items;
  const lessonsError = lessonsLoading ? "" : lessonsState.error;

  function selectModule(moduleId) {
    setChosenModuleId(moduleId);
    setEditingLessonId(null);
    setLessonForm(emptyLessonForm);
    setLessonErrors({});
  }

  function startEditModule(mod) {
    setEditingModuleId(mod.id);
    setModuleForm({
      title: mod.title || "",
      description: mod.description || "",
    });
    setModuleErrors({});
  }

  function resetModuleForm() {
    setEditingModuleId(null);
    setModuleForm(emptyModuleForm);
    setModuleErrors({});
  }

  async function refreshModulesAndSelect(preferredId) {
    const fresh = await listAdminModules();
    onModulesChanged(fresh);
    if (preferredId && fresh.some(item => item.id === preferredId)) {
      setChosenModuleId(preferredId);
    }
  }

  async function handleModuleSubmit(event) {
    event.preventDefault();
    const check = validateModuleForm(moduleForm);
    if (!check.valid) {
      setModuleErrors(check.errors);
      onFeedback("error", "Please fix the highlighted module fields before saving.");
      return;
    }

    setSavingModule(true);
    setModuleErrors({});
    try {
      const saved = editingModuleId
        ? await updateAdminModule(editingModuleId, check.payload)
        : await createAdminModule(check.payload);
      await refreshModulesAndSelect(saved?.id ?? selectedModuleId);
      resetModuleForm();
      onFeedback(
        "success",
        editingModuleId
          ? `Updated module “${saved.title}”.`
          : `Created module “${saved.title}”.`,
      );
    } catch (error) {
      onFeedback("error", contentAdminError(error, editingModuleId ? "update-module" : "create-module"));
    } finally {
      setSavingModule(false);
    }
  }

  function startEditLesson(lesson) {
    setEditingLessonId(lesson.id);
    setLessonForm({
      title: lesson.title || "",
      contentText: lesson.contentText || "",
      imageUrl: lesson.imageUrl || "",
      imageAlt: lesson.imageAlt || "",
      lessonOrder: lesson.lessonOrder ? String(lesson.lessonOrder) : "",
    });
    setLessonErrors({});
  }

  function resetLessonForm() {
    setEditingLessonId(null);
    setLessonForm(emptyLessonForm);
    setLessonErrors({});
  }

  async function handleLessonSubmit(event) {
    event.preventDefault();
    const check = validateLessonForm({
      moduleId: selectedModuleId,
      ...lessonForm,
    });
    if (!check.valid) {
      setLessonErrors(check.errors);
      onFeedback("error", "Please fix the highlighted lesson fields before saving.");
      return;
    }

    setSavingLesson(true);
    setLessonErrors({});
    try {
      const saved = editingLessonId
        ? await updateAdminLesson(editingLessonId, check.payload)
        : await createAdminLesson(check.payload);
      setLessonsReload(value => value + 1);
      await refreshModulesAndSelect(selectedModuleId);
      resetLessonForm();
      onFeedback(
        "success",
        editingLessonId
          ? `Updated lesson “${saved.title}”.`
          : `Created lesson “${saved.title}”.`,
      );
    } catch (error) {
      onFeedback("error", contentAdminError(error, editingLessonId ? "update-lesson" : "create-lesson"));
    } finally {
      setSavingLesson(false);
    }
  }

  async function confirmDelete() {
    if (!pendingDelete) return;
    setDeleting(true);
    try {
      if (pendingDelete.kind === "module") {
        await deleteAdminModule(pendingDelete.id);
        if (editingModuleId === pendingDelete.id) resetModuleForm();
        await refreshModulesAndSelect(null);
        onFeedback("success", `Deleted module “${pendingDelete.label}”.`);
      } else {
        await deleteAdminLesson(pendingDelete.id);
        if (editingLessonId === pendingDelete.id) resetLessonForm();
        setLessonsReload(value => value + 1);
        await refreshModulesAndSelect(selectedModuleId);
        onFeedback("success", `Deleted lesson “${pendingDelete.label}”.`);
      }
      setPendingDelete(null);
    } catch (error) {
      onFeedback(
        "error",
        contentAdminError(error, pendingDelete.kind === "module" ? "delete-module" : "delete-lesson"),
      );
      setPendingDelete(null);
    } finally {
      setDeleting(false);
    }
  }

  return (
    <div className="admin-content-grid">
      <section className="settings-card admin-panel" aria-labelledby="admin-modules-heading">
        <div className="admin-panel-header">
          <div>
            <h2 id="admin-modules-heading">Learning modules</h2>
            <p className="muted">Select a module to inspect or manage its lessons.</p>
          </div>
          <span className="admin-count-badge">{modules.length} total</span>
        </div>

        {modules.length === 0 ? (
          <div className="admin-empty-box">
            <p>No learning modules yet. Create your first module below.</p>
          </div>
        ) : (
          <ul className="admin-item-list">
            {modules.map(mod => {
              const isSelected = mod.id === selectedModuleId;
              return (
                <li key={mod.id} className={`admin-item-card${isSelected ? " is-selected" : ""}`}>
                  <button
                    type="button"
                    className="admin-item-select"
                    aria-pressed={isSelected}
                    onClick={() => selectModule(mod.id)}
                  >
                    <strong>{mod.title}</strong>
                    <span className="admin-item-meta">
                      {mod.lessonCount === 1 ? "1 lesson" : `${mod.lessonCount ?? 0} lessons`}
                    </span>
                    {mod.description && <p className="admin-item-excerpt">{mod.description}</p>}
                  </button>
                  <div className="admin-item-actions">
                    <button
                      type="button"
                      className="secondary-button admin-small-button"
                      onClick={() => startEditModule(mod)}
                    >
                      Edit
                    </button>
                    <button
                      type="button"
                      className="danger-outline-button admin-small-button"
                      onClick={() => setPendingDelete({
                        kind: "module",
                        id: mod.id,
                        label: mod.title,
                        title: `Delete “${mod.title}”?`,
                        description: "This removes the module and its competency mappings. Modules that still contain lessons or teacher progress cannot be deleted.",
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

        <form className="form admin-subform" onSubmit={handleModuleSubmit} noValidate>
          <div className="admin-form-header">
            <h3>{editingModuleId ? "Edit learning module" : "Create learning module"}</h3>
            {editingModuleId && (
              <button type="button" className="secondary-button admin-small-button" onClick={resetModuleForm}>
                Cancel edit
              </button>
            )}
          </div>

          <div className="form-field">
            <label htmlFor="module-title">Module title</label>
            <input
              id="module-title"
              name="title"
              type="text"
              required
              maxLength={255}
              value={moduleForm.title}
              aria-invalid={Boolean(moduleErrors.title)}
              aria-describedby={moduleErrors.title ? "module-title-error" : undefined}
              onChange={event => {
                setModuleForm(current => ({ ...current, title: event.target.value }));
                setModuleErrors(current => ({ ...current, title: undefined }));
              }}
            />
            {moduleErrors.title && (
              <span id="module-title-error" className="field-error" role="alert">
                {moduleErrors.title}
              </span>
            )}
          </div>

          <div className="form-field">
            <label htmlFor="module-description">Description</label>
            <textarea
              id="module-description"
              name="description"
              rows={3}
              maxLength={4000}
              value={moduleForm.description}
              aria-invalid={Boolean(moduleErrors.description)}
              aria-describedby={moduleErrors.description ? "module-description-error" : undefined}
              onChange={event => {
                setModuleForm(current => ({ ...current, description: event.target.value }));
                setModuleErrors(current => ({ ...current, description: undefined }));
              }}
            />
            {moduleErrors.description && (
              <span id="module-description-error" className="field-error" role="alert">
                {moduleErrors.description}
              </span>
            )}
          </div>

          <div className="admin-form-actions">
            <button type="submit" className="primary-button" disabled={savingModule}>
              {savingModule ? "Saving…" : editingModuleId ? "Save module changes" : "Create module"}
            </button>
          </div>
        </form>
      </section>

      <section className="settings-card admin-panel" aria-labelledby="admin-lessons-heading">
        <div className="admin-panel-header">
          <div>
            <h2 id="admin-lessons-heading">
              {selectedModule ? `Lessons in ${selectedModule.title}` : "Module lessons"}
            </h2>
            <p className="muted">
              {selectedModule
                ? "Add, reorder, edit, or delete lessons for the selected module."
                : "Create or select a module to manage its lessons."}
            </p>
          </div>
          {selectedModule && !lessonsLoading && (
            <span className="admin-count-badge">{lessons.length} lessons</span>
          )}
        </div>

        {!selectedModule ? (
          <div className="admin-empty-box">
            <p>Select a module on the left to manage its lessons.</p>
          </div>
        ) : lessonsLoading ? (
          <p className="muted" role="status" aria-busy="true">Loading lessons…</p>
        ) : lessonsError ? (
          <div className="admin-error-stack">
            <p className="message message-error" role="alert">{lessonsError}</p>
            <button
              type="button"
              className="secondary-button"
              onClick={() => setLessonsReload(value => value + 1)}
            >
              Try again
            </button>
          </div>
        ) : (
          <>
            {lessons.length === 0 ? (
              <div className="admin-empty-box">
                <p>No lessons in this module yet. Add the first lesson below.</p>
              </div>
            ) : (
              <ol className="admin-item-list">
                {lessons.map((lesson, index) => (
                  <li key={lesson.id} className="admin-item-card">
                    <div className="admin-item-summary">
                      <div className="admin-item-title-row">
                        <span className="admin-order-pill">
                          Order {lesson.lessonOrder ?? index + 1}
                        </span>
                        <strong>{lesson.title}</strong>
                      </div>
                      <span className="admin-item-meta">
                        {lesson.scenarioCount === 1
                          ? "1 scenario"
                          : `${lesson.scenarioCount ?? 0} scenarios`}
                        {lesson.imageUrl ? " · includes image" : ""}
                      </span>
                      {lesson.contentText && (
                        <p className="admin-item-excerpt">{lesson.contentText}</p>
                      )}
                    </div>
                    <div className="admin-item-actions">
                      <button
                        type="button"
                        className="secondary-button admin-small-button"
                        onClick={() => startEditLesson(lesson)}
                      >
                        Edit
                      </button>
                      <button
                        type="button"
                        className="danger-outline-button admin-small-button"
                        onClick={() => setPendingDelete({
                          kind: "lesson",
                          id: lesson.id,
                          label: lesson.title,
                          title: `Delete “${lesson.title}”?`,
                          description: "This permanently deletes the lesson. Lessons that still contain interactive scenarios must have their scenarios deleted first.",
                        })}
                      >
                        Delete
                      </button>
                    </div>
                  </li>
                ))}
              </ol>
            )}

            <form className="form admin-subform" onSubmit={handleLessonSubmit} noValidate>
              <div className="admin-form-header">
                <h3>{editingLessonId ? "Edit lesson" : "Add lesson"}</h3>
                {editingLessonId && (
                  <button type="button" className="secondary-button admin-small-button" onClick={resetLessonForm}>
                    Cancel edit
                  </button>
                )}
              </div>

              <div className="admin-two-col">
                <div className="form-field">
                  <label htmlFor="lesson-title">Lesson title</label>
                  <input
                    id="lesson-title"
                    name="lessonTitle"
                    type="text"
                    required
                    maxLength={255}
                    value={lessonForm.title}
                    aria-invalid={Boolean(lessonErrors.title)}
                    aria-describedby={lessonErrors.title ? "lesson-title-error" : undefined}
                    onChange={event => {
                      setLessonForm(current => ({ ...current, title: event.target.value }));
                      setLessonErrors(current => ({ ...current, title: undefined }));
                    }}
                  />
                  {lessonErrors.title && (
                    <span id="lesson-title-error" className="field-error" role="alert">
                      {lessonErrors.title}
                    </span>
                  )}
                </div>

                <div className="form-field">
                  <label htmlFor="lesson-order">Lesson order</label>
                  <input
                    id="lesson-order"
                    name="lessonOrder"
                    type="number"
                    min={1}
                    step={1}
                    placeholder={String(lessons.length + 1)}
                    value={lessonForm.lessonOrder}
                    aria-invalid={Boolean(lessonErrors.lessonOrder)}
                    aria-describedby={lessonErrors.lessonOrder ? "lesson-order-error" : undefined}
                    onChange={event => {
                      setLessonForm(current => ({ ...current, lessonOrder: event.target.value }));
                      setLessonErrors(current => ({ ...current, lessonOrder: undefined }));
                    }}
                  />
                  {lessonErrors.lessonOrder && (
                    <span id="lesson-order-error" className="field-error" role="alert">
                      {lessonErrors.lessonOrder}
                    </span>
                  )}
                </div>
              </div>

              <div className="form-field">
                <label htmlFor="lesson-content">Lesson content</label>
                <textarea
                  id="lesson-content"
                  name="contentText"
                  rows={5}
                  maxLength={16000}
                  value={lessonForm.contentText}
                  aria-invalid={Boolean(lessonErrors.contentText)}
                  aria-describedby={lessonErrors.contentText ? "lesson-content-error" : undefined}
                  onChange={event => {
                    setLessonForm(current => ({ ...current, contentText: event.target.value }));
                    setLessonErrors(current => ({ ...current, contentText: undefined }));
                  }}
                />
                {lessonErrors.contentText && (
                  <span id="lesson-content-error" className="field-error" role="alert">
                    {lessonErrors.contentText}
                  </span>
                )}
              </div>

              <div className="admin-two-col">
                <div className="form-field">
                  <label htmlFor="lesson-image-url">HTTPS image URL (optional)</label>
                  <input
                    id="lesson-image-url"
                    name="imageUrl"
                    type="url"
                    maxLength={2048}
                    placeholder="https://example.org/diagram.png"
                    value={lessonForm.imageUrl}
                    aria-invalid={Boolean(lessonErrors.imageUrl)}
                    aria-describedby={lessonErrors.imageUrl ? "lesson-image-url-error" : undefined}
                    onChange={event => {
                      setLessonForm(current => ({ ...current, imageUrl: event.target.value }));
                      setLessonErrors(current => ({ ...current, imageUrl: undefined }));
                    }}
                  />
                  {lessonErrors.imageUrl && (
                    <span id="lesson-image-url-error" className="field-error" role="alert">
                      {lessonErrors.imageUrl}
                    </span>
                  )}
                </div>

                <div className="form-field">
                  <label htmlFor="lesson-image-alt">Image alt text (optional)</label>
                  <input
                    id="lesson-image-alt"
                    name="imageAlt"
                    type="text"
                    maxLength={255}
                    value={lessonForm.imageAlt}
                    aria-invalid={Boolean(lessonErrors.imageAlt)}
                    aria-describedby={lessonErrors.imageAlt ? "lesson-image-alt-error" : undefined}
                    onChange={event => {
                      setLessonForm(current => ({ ...current, imageAlt: event.target.value }));
                      setLessonErrors(current => ({ ...current, imageAlt: undefined }));
                    }}
                  />
                  {lessonErrors.imageAlt && (
                    <span id="lesson-image-alt-error" className="field-error" role="alert">
                      {lessonErrors.imageAlt}
                    </span>
                  )}
                </div>
              </div>

              <div className="admin-form-actions">
                <button type="submit" className="primary-button" disabled={savingLesson}>
                  {savingLesson ? "Saving…" : editingLessonId ? "Save lesson changes" : "Add lesson"}
                </button>
              </div>
            </form>
          </>
        )}
      </section>

      <ConfirmDeleteDialog
        open={Boolean(pendingDelete)}
        title={pendingDelete?.title}
        description={pendingDelete?.description}
        confirmLabel={pendingDelete?.kind === "module" ? "Delete module" : "Delete lesson"}
        busy={deleting}
        onCancel={() => setPendingDelete(null)}
        onConfirm={confirmDelete}
      />
    </div>
  );
}
