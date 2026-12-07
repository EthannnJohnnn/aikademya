import { useEffect, useState } from "react";
import { completeLesson, getLessons, lessonError } from "../api/lessonApi";

function safeImage(value) {
  if (!value) return null;
  try {
    const url = new URL(value);
    return url.protocol === "https:" && !url.username && !url.password ? url.href : null;
  } catch {
    return null;
  }
}

export function LessonReader({ lessons, index, onNavigate, onComplete, saving, saveError }) {
  if (!lessons.length) return <p>No lessons are available in this module yet.</p>;
  const lesson = lessons[index];
  const valid = Number.isSafeInteger(lesson?.id) && lesson.id > 0
    && typeof lesson.title === "string" && lesson.title.trim()
    && typeof lesson.completed === "boolean";
  const text = typeof lesson?.contentText === "string" && lesson.contentText.trim();
  const image = safeImage(lesson?.imageUrl);
  return <>
    <p className="muted" aria-live="polite">Lesson {index + 1} of {lessons.length}</p>
    {valid ? <article>
      <h3>{lesson.title}</h3>
      {text && <p>{lesson.contentText}</p>}
      {image && <LessonImage key={image} src={image} alt={
        typeof lesson.imageAlt === "string" && lesson.imageAlt.trim() || `Illustration for ${lesson.title}`
      } />}
      {!text && !image && <p role="status">Learning content is unavailable for this lesson.</p>}
      <button className="primary-button" type="button" disabled={saving || lesson.completed || (!text && !image)}
        onClick={() => onComplete(lesson.id)}>
        {lesson.completed ? "Completed" : saving ? "Saving…" : "Mark as Complete"}
      </button>
      {saveError && <p role="alert">{saveError}</p>}
    </article> : <p role="alert">This lesson is unavailable.</p>}
    <nav className="lesson-navigation" aria-label="Lesson navigation">
      <button className="secondary-button" type="button" disabled={saving || index <= 0}
        onClick={() => onNavigate(index - 1)}>Previous lesson</button>
      <button className="secondary-button" type="button" disabled={saving || index >= lessons.length - 1}
        onClick={() => onNavigate(index + 1)}>Next lesson</button>
    </nav>
  </>;
}

function LessonImage({ src, alt }) {
  const [failed, setFailed] = useState(false);
  return failed ? <p role="status">Image unavailable. {alt}</p> :
    <img className="lesson-image" src={src} alt={alt} referrerPolicy="no-referrer" onError={() => setFailed(true)} />;
}

export default function LessonViewer({ moduleId }) {
  const [result, setResult] = useState({});
  const [attempt, setAttempt] = useState(0);
  const [index, setIndex] = useState(0);
  const [saving, setSaving] = useState(false);
  const [saveError, setSaveError] = useState("");

  useEffect(() => {
    const controller = new AbortController();
    getLessons(moduleId, controller.signal).then(lessons => {
      if (!controller.signal.aborted) setResult({ lessons });
    }).catch(error => {
      if (!controller.signal.aborted) setResult({ error: lessonError(error) });
    });
    return () => controller.abort();
  }, [moduleId, attempt]);

  async function markComplete(lessonId) {
    setSaving(true);
    setSaveError("");
    try {
      await completeLesson(moduleId, lessonId);
      setResult(current => ({ lessons: current.lessons.map(lesson =>
        lesson?.id === lessonId ? { ...lesson, completed: true } : lesson) }));
    } catch (error) {
      setSaveError(lessonError(error, true));
    } finally {
      setSaving(false);
    }
  }

  return <section className="settings-card lesson-viewer" aria-label="Module lessons">
    <h2>Lessons</h2>
    {result.error ? <div role="alert">{result.error} <button type="button" onClick={() => {
      setResult({});
      setAttempt(n => n + 1);
    }}>Try again</button></div> : result.lessons ? <LessonReader lessons={result.lessons} index={index}
      saving={saving} saveError={saveError} onComplete={markComplete}
      onNavigate={next => { setSaveError(""); setIndex(next); }} />
      : <p role="status">Loading lessons…</p>}
  </section>;
}
