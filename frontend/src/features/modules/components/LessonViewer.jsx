import { useEffect, useId, useRef, useState } from "react";
import { Link, useInRouterContext } from "react-router";
import { completeLesson, getLessons, lessonError } from "../api/lessonApi";
import {
  estimateReadMinutes,
  initialLessonIndex,
  isValidLesson,
  safeImage,
} from "../lib/lessonViewer";
import { PanelRightIcon } from "../../../components/ui/Icons";
import { ProgressRing } from "../../../components/ui/Visuals";
import LessonContent from "./LessonContent";
import LessonScenarios from "./LessonScenarios";

function SafeLink({ to, className, children }) {
  const inRouter = useInRouterContext();
  if (inRouter) {
    return <Link to={to} className={className}>{children}</Link>;
  }
  return <a href={to} className={className}>{children}</a>;
}

function readRequestedLessonId() {
  if (typeof window === "undefined") return null;
  const raw = new URLSearchParams(window.location.search).get("lesson");
  if (!raw || !/^\d+$/.test(raw)) return null;
  const parsed = Number(raw);
  return Number.isSafeInteger(parsed) && parsed > 0 ? parsed : null;
}

function syncLessonQuery(lesson) {
  if (typeof window === "undefined" || !isValidLesson(lesson)) return;
  const url = new URL(window.location.href);
  url.searchParams.set("lesson", String(lesson.id));
  window.history.replaceState(null, "", `${url.pathname}${url.search}${url.hash}`);
}

export function LessonReader({
  lessons,
  index,
  moduleId,
  onNavigate,
  onComplete,
  saving,
  saveError,
  readerRef,
  scenarioSummary = null,
  onScenarioSummaryChange,
  outlineVisible = true,
  onToggleOutline,
}) {
  const progressLabelId = useId();
  if (!lessons.length) {
    return (
      <div className="lesson-empty-state">
        <p>No lessons are available in this module yet.</p>
        <p className="muted">Lessons will appear here once learning content is published.</p>
      </div>
    );
  }

  const safeIndex = index >= 0 && index < lessons.length ? index : 0;
  const lesson = lessons[safeIndex];
  const valid = isValidLesson(lesson);
  const text = typeof lesson?.contentText === "string" && lesson.contentText.trim();
  const image = safeImage(lesson?.imageUrl);
  const readMinutes = text ? estimateReadMinutes(lesson.contentText) : null;
  const completedCount = lessons.filter(item => isValidLesson(item) && item.completed).length;
  const validCount = lessons.filter(isValidLesson).length;
  const completionPercent = Math.round((completedCount / lessons.length) * 100);
  const allCompleted = validCount > 0 && completedCount === lessons.length;
  const nextIncompleteIndex = lessons.findIndex(item => isValidLesson(item) && !item.completed);
  const showResumeShortcut = nextIncompleteIndex >= 0 && nextIncompleteIndex !== safeIndex;
  const prevLesson = safeIndex > 0 ? lessons[safeIndex - 1] : null;
  const nextLesson = safeIndex < lessons.length - 1 ? lessons[safeIndex + 1] : null;
  const prevTitle = isValidLesson(prevLesson) ? prevLesson.title : null;
  const nextTitle = isValidLesson(nextLesson) ? nextLesson.title : null;
  const scenarioLocked = Boolean(
    valid
    && !lesson.completed
    && scenarioSummary
    && scenarioSummary.total > 0
    && scenarioSummary.recommended < scenarioSummary.total
  );
  const hasUnattemptedScenarios = Boolean(
    scenarioLocked && scenarioSummary.attempted < scenarioSummary.total
  );

  return (
    <div className="lesson-reader-shell">
      <div className="lesson-progress-summary">
        <div className="lesson-progress-heading">
          <div className="lesson-progress-overview">
            <ProgressRing value={completionPercent} size={38} strokeWidth={3.8} tone="emerald" />
            <div className="lesson-progress-copy">
              <span id={progressLabelId} className="lesson-progress-label">Module lessons progress</span>
              <span className="lesson-progress-stats">
                {completedCount} of {lessons.length} completed ({completionPercent}%)
              </span>
            </div>
          </div>
          <div className="lesson-progress-actions">
            {showResumeShortcut && (
              <button
                type="button"
                className="lesson-resume-button"
                disabled={saving}
                onClick={() => onNavigate?.(nextIncompleteIndex)}
              >
                Resume: {lessons[nextIncompleteIndex].title}
              </button>
            )}
            {onToggleOutline && (
              <button
                type="button"
                className="lesson-outline-toggle"
                aria-pressed={!outlineVisible}
                onClick={onToggleOutline}
              >
                <PanelRightIcon size={15} />
                <span>{outlineVisible ? "Focus mode" : "Show outline"}</span>
              </button>
            )}
          </div>
        </div>
        <progress
          className={`lesson-progress-bar${allCompleted ? " is-complete" : ""}`}
          value={completedCount}
          max={lessons.length}
          aria-labelledby={progressLabelId}
        />
        <p className="lesson-completion-note">
          To complete this module and unlock its certificate, finish every lesson and pass each interactive scenario with the recommended choice.
        </p>
        {allCompleted && (
          <div className="message message-success lesson-all-complete" role="status">
            <p>All lessons in this module are marked complete.</p>
            <div className="lesson-next-steps">
              <SafeLink to="/certificates" className="primary-button lesson-next-step-cta">
                View certificates
              </SafeLink>
              <SafeLink to="/dashboard" className="secondary-button lesson-next-step-link">
                Teacher dashboard
              </SafeLink>
              <SafeLink to="/modules" className="secondary-button lesson-next-step-link">
                Browse more modules
              </SafeLink>
            </div>
          </div>
        )}
      </div>

      {/* Content-first workspace: Primary Reader LEFT, Slim Sticky Outline RIGHT */}
      <div className={`lesson-workspace${outlineVisible ? "" : " is-focus"}`}>
        <div className="lesson-reader-pane" ref={readerRef}>
          <div className="lesson-meta-bar">
            <p className="lesson-counter" aria-live="polite">Lesson {safeIndex + 1} of {lessons.length}</p>
            <div className="lesson-meta-pills">
              {readMinutes && (
                <span className="lesson-meta-pill">{readMinutes} min read</span>
              )}
              {valid && (
                <span className={`lesson-status-pill${lesson.completed ? " is-completed" : ""}`}>
                  {lesson.completed ? "Completed" : "In progress"}
                </span>
              )}
            </div>
          </div>

          {valid ? (
            <article className="lesson-article">
              <h3>{lesson.title}</h3>
              {text && <LessonContent text={lesson.contentText} />}
              {image && (
                <figure className="lesson-figure">
                  <LessonImage
                    key={image}
                    src={image}
                    alt={typeof lesson.imageAlt === "string" && lesson.imageAlt.trim() || `Illustration for ${lesson.title}`}
                  />
                </figure>
              )}
              {!text && !image && (
                <div className="lesson-unavailable-box" role="status">
                  <p>Learning content is unavailable for this lesson.</p>
                </div>
              )}
              {saveError && <p className="message message-error lesson-save-error" role="alert">{saveError}</p>}
            </article>
          ) : (
            <p className="message message-error" role="alert">This lesson is unavailable.</p>
          )}

          {valid && moduleId && (
            <LessonScenarios
              key={`${moduleId}/${lesson.id}`}
              moduleId={moduleId}
              lessonId={lesson.id}
              onSummaryChange={onScenarioSummaryChange}
            />
          )}

          <div className="lesson-footer">
            {valid && (
              <div className={`lesson-completion-bar${lesson.completed ? " is-completed" : ""}`}>
                <div className="lesson-completion-info">
                  {lesson.completed ? (
                    <>
                      <strong className="lesson-completion-heading">Lesson completed</strong>
                      <span className="lesson-completion-note">Saved to your lesson progress.</span>
                    </>
                  ) : scenarioLocked ? (
                    <span className="lesson-practice-nudge">
                      <span className="lesson-nudge-dot" aria-hidden="true" />
                      <span>
                        {hasUnattemptedScenarios
                          ? `Complete the practice ${scenarioSummary.total === 1 ? "scenario" : "scenarios"} above with the recommended choice to unlock completion.`
                          : `Select the recommended practice choice above to unlock completion.`}
                      </span>
                    </span>
                  ) : (
                    <>
                      <strong className="lesson-completion-heading">Finished reading this lesson?</strong>
                      <span className="lesson-completion-note">Mark it complete to update your module progress.</span>
                    </>
                  )}
                </div>
                <button
                  className={lesson.completed ? "lesson-complete-button is-completed" : "primary-button lesson-complete-button"}
                  type="button"
                  disabled={saving || lesson.completed || (!text && !image) || scenarioLocked}
                  onClick={() => onComplete?.(lesson.id)}
                >{lesson.completed ? "Completed" : saving ? "Saving…" : "Mark as Complete"}</button>
              </div>
            )}

            <nav className="lesson-navigation" aria-label="Lesson sequence">
              <button
                className="secondary-button lesson-nav-button lesson-nav-prev"
                type="button"
                disabled={saving || safeIndex <= 0}
                onClick={() => onNavigate?.(safeIndex - 1)}
              >Previous lesson{prevTitle && <><span className="sr-only">: </span><span className="lesson-nav-title">{prevTitle}</span></>}</button>

              <button
                className="secondary-button lesson-nav-button lesson-nav-next"
                type="button"
                disabled={saving || safeIndex >= lessons.length - 1}
                onClick={() => onNavigate?.(safeIndex + 1)}
              >Next lesson{nextTitle && <><span className="sr-only">: </span><span className="lesson-nav-title">{nextTitle}</span></>}</button>

              {safeIndex >= lessons.length - 1 && (
                <SafeLink to="/modules" className="secondary-button lesson-nav-catalog">
                  Back to module catalog
                </SafeLink>
              )}
            </nav>
          </div>
        </div>

        {outlineVisible && (
          <nav className="lesson-outline" aria-label="Lesson outline">
            <div className="lesson-outline-top">
              <p className="lesson-outline-heading">Module outline</p>
              <span className="lesson-outline-count">
                {lessons.length === 1 ? "1 lesson" : `${lessons.length} lessons`}
              </span>
            </div>
            <ol className="lesson-outline-list" role="list">
              {lessons.map((item, itemIndex) => {
                const itemValid = isValidLesson(item);
                const isCurrent = itemIndex === safeIndex;
                const isDone = itemValid && item.completed;
                return (
                  <li key={itemValid ? item.id : `invalid-${itemIndex}`}>
                    <button
                      type="button"
                      className={`lesson-outline-item${isCurrent ? " is-active" : ""}${isDone ? " is-completed" : ""}`}
                      aria-current={isCurrent ? "step" : undefined}
                      disabled={saving}
                      onClick={() => onNavigate?.(itemIndex)}
                    >
                      <span className="lesson-outline-marker" aria-hidden="true">
                        {isDone ? "✓" : itemIndex + 1}
                      </span>
                      <span className="lesson-outline-title">
                        {itemValid ? item.title : "Unavailable lesson"}
                      </span>
                      <span className="sr-only">
                        {isDone ? " (Completed)" : " (Not completed)"}
                      </span>
                    </button>
                  </li>
                );
              })}
            </ol>
          </nav>
        )}
      </div>
    </div>
  );
}

function LessonImage({ src, alt }) {
  const [failed, setFailed] = useState(false);
  return failed ? (
    <p className="lesson-image-fallback" role="status">Image unavailable. {alt}</p>
  ) : (
    <img
      className="lesson-image"
      src={src}
      alt={alt}
      decoding="async"
      referrerPolicy="no-referrer"
      onError={() => setFailed(true)}
    />
  );
}

export default function LessonViewer({ moduleId }) {
  const [result, setResult] = useState({});
  const [attempt, setAttempt] = useState(0);
  const [index, setIndex] = useState(0);
  const [saving, setSaving] = useState(false);
  const [saveError, setSaveError] = useState("");
  const [scenarioSummary, setScenarioSummary] = useState(null);
  const [outlineVisible, setOutlineVisible] = useState(true);
  const readerRef = useRef(null);

  useEffect(() => {
    const controller = new AbortController();
    getLessons(moduleId, controller.signal).then(lessons => {
      if (controller.signal.aborted) return;
      setIndex(initialLessonIndex(lessons, readRequestedLessonId()));
      setResult({ lessons });
    }).catch(error => {
      if (!controller.signal.aborted) setResult({ error: lessonError(error) });
    });
    return () => controller.abort();
  }, [moduleId, attempt]);

  function navigateTo(nextIndex) {
    setSaveError("");
    setScenarioSummary(null);
    setIndex(nextIndex);
    if (Array.isArray(result.lessons) && result.lessons[nextIndex]) {
      syncLessonQuery(result.lessons[nextIndex]);
    }
    if (typeof window !== "undefined" && readerRef.current?.scrollIntoView) {
      const reducedMotion = window.matchMedia?.("(prefers-reduced-motion: reduce)").matches;
      readerRef.current.scrollIntoView({ behavior: reducedMotion ? "auto" : "smooth", block: "nearest" });
    }
  }

  async function markComplete(lessonId) {
    setSaving(true);
    setSaveError("");
    try {
      await completeLesson(moduleId, lessonId);
      const completedLesson = result.lessons?.find(lesson => lesson?.id === lessonId);
      if (completedLesson) syncLessonQuery(completedLesson);
      setResult(current => ({
        lessons: current.lessons.map(lesson =>
          lesson?.id === lessonId ? { ...lesson, completed: true } : lesson),
      }));
    } catch (error) {
      setSaveError(lessonError(error, true));
    } finally {
      setSaving(false);
    }
  }

  return (
    <section className="lesson-viewer-shell">
      {result.error ? (
        <div className="settings-card lesson-error-state" role="alert">
          <p className="message message-error">{result.error}</p>
          <button className="secondary-button" type="button" onClick={() => {
            setResult({});
            setAttempt(n => n + 1);
          }}>Try again</button>
        </div>
      ) : result.lessons ? (
        <LessonReader
          lessons={result.lessons}
          index={index}
          moduleId={moduleId}
          saving={saving}
          saveError={saveError}
          onComplete={markComplete}
          onNavigate={navigateTo}
          readerRef={readerRef}
          scenarioSummary={scenarioSummary}
          onScenarioSummaryChange={setScenarioSummary}
          outlineVisible={outlineVisible}
          onToggleOutline={() => setOutlineVisible(value => !value)}
        />
      ) : (
        <div className="settings-card">
          <p className="muted lesson-loading-state" role="status">Loading lessons…</p>
        </div>
      )}
    </section>
  );
}
