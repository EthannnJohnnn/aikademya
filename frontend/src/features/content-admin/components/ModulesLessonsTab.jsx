import { useEffect, useRef, useState } from "react";
import {
  contentAdminError,
  createAdminLesson,
  createAdminModule,
  deleteAdminLesson,
  deleteAdminModule,
  listAdminLessons,
  listAdminModules,
  reorderAdminLessons,
  updateAdminLesson,
  updateAdminModule,
  uploadAdminImage,
} from "../api/contentAdminApi";
import {
  moveItemInList,
  validateImageUploadFile,
  validateLessonForm,
  validateModuleForm,
} from "../lib/contentValidation";
import { safeImage } from "../../modules/lib/lessonViewer";
import LessonContent from "../../modules/components/LessonContent";
import ConfirmDeleteDialog from "./ConfirmDeleteDialog";

const emptyModuleForm = { title: "", description: "" };
const emptyLessonForm = {
  title: "",
  contentText: "",
  imageUrl: "",
  imageAlt: "",
  lessonOrder: "",
};

function focusAndScroll(ref) {
  if (!ref.current) return;
  if (typeof window !== "undefined" && typeof ref.current.scrollIntoView === "function") {
    const reduced = window.matchMedia?.("(prefers-reduced-motion: reduce)").matches;
    ref.current.scrollIntoView({ behavior: reduced ? "auto" : "smooth", block: "center" });
  }
  ref.current.focus?.();
}

export default function ModulesLessonsTab({
  modules,
  selectedModuleId: controlledModuleId = null,
  onSelectModule,
  onOpenScenarios,
  onModulesChanged,
  onFeedback,
}) {
  const [localModuleId, setLocalModuleId] = useState(null);
  const chosenModuleId = onSelectModule ? controlledModuleId : localModuleId;
  const selectedModuleId = modules.some(item => item.id === chosenModuleId)
    ? chosenModuleId
    : (modules[0]?.id ?? null);
  const selectedModule = modules.find(item => item.id === selectedModuleId) ?? null;

  // Module search
  const [moduleQuery, setModuleQuery] = useState("");
  const normalizedQuery = moduleQuery.trim().toLowerCase();
  const visibleModules = normalizedQuery
    ? modules.filter(mod =>
      (mod.title || "").toLowerCase().includes(normalizedQuery)
      || (mod.description || "").toLowerCase().includes(normalizedQuery))
    : modules;

  // Module form state
  const [editingModuleId, setEditingModuleId] = useState(null);
  const [moduleForm, setModuleForm] = useState(emptyModuleForm);
  const [moduleErrors, setModuleErrors] = useState({});
  const [savingModule, setSavingModule] = useState(false);
  const moduleTitleRef = useRef(null);

  // Lessons state for selected module
  const [lessonsReload, setLessonsReload] = useState(0);
  const [lessonsState, setLessonsState] = useState({
    moduleId: null,
    items: [],
    error: "",
  });
  const [reorderingLessons, setReorderingLessons] = useState(false);

  // Lesson form state
  const [editingLessonId, setEditingLessonId] = useState(null);
  const [lessonForm, setLessonForm] = useState(emptyLessonForm);
  const [lessonErrors, setLessonErrors] = useState({});
  const [savingLesson, setSavingLesson] = useState(false);
  const [uploadingImage, setUploadingImage] = useState(false);
  const [contentMode, setContentMode] = useState("write");
  const lessonTitleRef = useRef(null);
  const fileInputRef = useRef(null);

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
  const previewImageSrc = safeImage(lessonForm.imageUrl);

  function setActiveModule(moduleId) {
    if (onSelectModule) {
      onSelectModule(moduleId);
    } else {
      setLocalModuleId(moduleId);
    }
  }

  function selectModule(moduleId) {
    setActiveModule(moduleId);
    setEditingLessonId(null);
    setLessonForm(emptyLessonForm);
    setLessonErrors({});
    setContentMode("write");
  }

  function startEditModule(mod) {
    setEditingModuleId(mod.id);
    setModuleForm({
      title: mod.title || "",
      description: mod.description || "",
    });
    setModuleErrors({});
    focusAndScroll(moduleTitleRef);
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
      setActiveModule(preferredId);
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
    setContentMode("write");
    focusAndScroll(lessonTitleRef);
  }

  function resetLessonForm() {
    setEditingLessonId(null);
    setLessonForm(emptyLessonForm);
    setLessonErrors({});
    setContentMode("write");
    if (fileInputRef.current) fileInputRef.current.value = "";
  }

  async function handleImageFileChange(event) {
    const file = event.target.files?.[0];
    if (!file) return;
    const problem = validateImageUploadFile(file);
    if (problem) {
      setLessonErrors(current => ({ ...current, imageUrl: problem }));
      onFeedback("error", problem);
      event.target.value = "";
      return;
    }

    setUploadingImage(true);
    setLessonErrors(current => ({ ...current, imageUrl: undefined }));
    try {
      const uploaded = await uploadAdminImage(file);
      setLessonForm(current => ({
        ...current,
        imageUrl: uploaded.url,
        imageAlt: current.imageAlt || uploaded.filename.replace(/\.[^.]+$/, "").replace(/[_-]+/g, " "),
      }));
      onFeedback("success", `Uploaded image “${uploaded.filename}”. Save the lesson to apply it.`);
    } catch (error) {
      const msg = contentAdminError(error, "upload-image");
      setLessonErrors(current => ({ ...current, imageUrl: msg }));
      onFeedback("error", msg);
    } finally {
      setUploadingImage(false);
      event.target.value = "";
    }
  }

  async function handleMoveLesson(index, direction) {
    const reordered = moveItemInList(lessons, index, direction);
    if (!reordered || !selectedModuleId) return;
    setReorderingLessons(true);
    try {
      const updated = await reorderAdminLessons(
        selectedModuleId,
        reordered.map(item => item.id),
      );
      setLessonsState({ moduleId: selectedModuleId, items: updated, error: "" });
      onFeedback("success", "Updated lesson order.");
    } catch (error) {
      onFeedback("error", contentAdminError(error, "reorder-lessons"));
    } finally {
      setReorderingLessons(false);
    }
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

        {modules.length > 0 && (
          <div className="admin-search-row">
            <label htmlFor="admin-module-search" className="sr-only">Search learning modules</label>
            <input
              id="admin-module-search"
              type="search"
              placeholder="Search modules…"
              value={moduleQuery}
              onChange={event => setModuleQuery(event.target.value)}
            />
            {moduleQuery && (
              <button
                type="button"
                className="secondary-button admin-small-button"
                onClick={() => setModuleQuery("")}
              >
                Clear
              </button>
            )}
          </div>
        )}

        {modules.length === 0 ? (
          <div className="admin-empty-box">
            <p>No learning modules yet. Create your first module below.</p>
          </div>
        ) : visibleModules.length === 0 ? (
          <div className="admin-empty-box">
            <p>No modules match “{moduleQuery.trim()}”.</p>
          </div>
        ) : (
          <ul className="admin-item-list">
            {visibleModules.map(mod => {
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
              ref={moduleTitleRef}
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
            <span className="admin-count-badge">
              {lessons.length === 1 ? "1 lesson" : `${lessons.length} lessons`}
            </span>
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
                {lessons.map((lesson, index) => {
                  const thumbSrc = safeImage(lesson.imageUrl);
                  return (
                    <li key={lesson.id} className="admin-item-card">
                      <div className="admin-lesson-row">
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
                            {thumbSrc ? " · includes image" : ""}
                          </span>
                          {lesson.contentText && (
                            <p className="admin-item-excerpt">{lesson.contentText}</p>
                          )}
                        </div>
                        {thumbSrc && (
                          <img
                            src={thumbSrc}
                            alt={lesson.imageAlt || `Thumbnail for ${lesson.title}`}
                            className="admin-lesson-thumb"
                            loading="lazy"
                            referrerPolicy="no-referrer"
                          />
                        )}
                      </div>
                      <div className="admin-item-actions">
                        <button
                          type="button"
                          className="secondary-button admin-small-button"
                          disabled={reorderingLessons || index === 0}
                          aria-label={`Move ${lesson.title} up`}
                          onClick={() => handleMoveLesson(index, -1)}
                        >
                          ↑ Up
                        </button>
                        <button
                          type="button"
                          className="secondary-button admin-small-button"
                          disabled={reorderingLessons || index === lessons.length - 1}
                          aria-label={`Move ${lesson.title} down`}
                          onClick={() => handleMoveLesson(index, 1)}
                        >
                          ↓ Down
                        </button>
                        {onOpenScenarios && (
                          <button
                            type="button"
                            className="secondary-button admin-small-button"
                            onClick={() => onOpenScenarios(selectedModuleId, lesson.id)}
                          >
                            Scenarios ({lesson.scenarioCount ?? 0})
                          </button>
                        )}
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
                  );
                })}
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
                    ref={lessonTitleRef}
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
                <div className="admin-editor-header">
                  <label htmlFor="lesson-content">Lesson content</label>
                  <div className="admin-mode-toggle" role="group" aria-label="Lesson content view">
                    <button
                      type="button"
                      className={`admin-mode-button${contentMode === "write" ? " is-active" : ""}`}
                      aria-pressed={contentMode === "write"}
                      onClick={() => setContentMode("write")}
                    >
                      Write
                    </button>
                    <button
                      type="button"
                      className={`admin-mode-button${contentMode === "preview" ? " is-active" : ""}`}
                      aria-pressed={contentMode === "preview"}
                      onClick={() => setContentMode("preview")}
                    >
                      Preview
                    </button>
                  </div>
                </div>
                {contentMode === "write" ? (
                  <>
                    <textarea
                      id="lesson-content"
                      name="contentText"
                      rows={5}
                      maxLength={16000}
                      placeholder="Supports # Headings, **bold**, *italic*, `code`, and - bullet lists."
                      value={lessonForm.contentText}
                      aria-invalid={Boolean(lessonErrors.contentText)}
                      aria-describedby={lessonErrors.contentText ? "lesson-content-error" : "lesson-content-hint"}
                      onChange={event => {
                        setLessonForm(current => ({ ...current, contentText: event.target.value }));
                        setLessonErrors(current => ({ ...current, contentText: undefined }));
                      }}
                    />
                    <small id="lesson-content-hint" className="muted">
                      Formatting supported: `# Heading`, `**bold**`, `*italic*`, `` `code` ``, `- bullets`, and `1. steps`.
                    </small>
                  </>
                ) : (
                  <div className="admin-lesson-preview" aria-live="polite">
                    {lessonForm.contentText.trim() ? (
                      <LessonContent text={lessonForm.contentText} />
                    ) : (
                      <p className="muted">Nothing to preview yet. Switch to Write to add lesson content.</p>
                    )}
                  </div>
                )}
                {lessonErrors.contentText && (
                  <span id="lesson-content-error" className="field-error" role="alert">
                    {lessonErrors.contentText}
                  </span>
                )}
              </div>

              <div className="admin-upload-box">
                <div className="admin-form-header">
                  <strong>Lesson illustration (optional)</strong>
                  {lessonForm.imageUrl && (
                    <button
                      type="button"
                      className="secondary-button admin-small-button"
                      onClick={() => setLessonForm(current => ({ ...current, imageUrl: "", imageAlt: "" }))}
                    >
                      Remove image
                    </button>
                  )}
                </div>

                <div className="admin-upload-controls">
                  <label className="secondary-button admin-small-button admin-upload-label">
                    <input
                      ref={fileInputRef}
                      type="file"
                      accept="image/png,image/jpeg,image/webp,image/gif"
                      disabled={uploadingImage || savingLesson}
                      className="sr-only"
                      onChange={handleImageFileChange}
                    />
                    {uploadingImage ? "Uploading image…" : "Upload image file"}
                  </label>
                  <span className="muted admin-upload-hint">PNG, JPEG, WebP, or GIF (max 2 MB), or paste an HTTPS URL below.</span>
                </div>

                <div className="admin-two-col">
                  <div className="form-field">
                    <label htmlFor="lesson-image-url">Image URL or uploaded path</label>
                    <input
                      id="lesson-image-url"
                      name="imageUrl"
                      type="text"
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
                    <label htmlFor="lesson-image-alt">Image alt text</label>
                    <input
                      id="lesson-image-alt"
                      name="imageAlt"
                      type="text"
                      maxLength={255}
                      placeholder="Describe the diagram for screen readers"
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

                {previewImageSrc && (
                  <figure className="admin-image-preview">
                    <img
                      src={previewImageSrc}
                      alt={lessonForm.imageAlt || "Lesson image preview"}
                      referrerPolicy="no-referrer"
                    />
                    <figcaption className="muted">Live image preview</figcaption>
                  </figure>
                )}
              </div>

              <div className="admin-form-actions">
                <button type="submit" className="primary-button" disabled={savingLesson || uploadingImage}>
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
