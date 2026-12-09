import { apiBaseUrl } from "../../../lib/apiClient";

const UPLOADED_IMAGE_PATH = /^\/api\/images\/[1-9]\d*$/;

export function safeImage(value) {
  if (typeof value !== "string") return null;
  const trimmed = value.trim();
  if (!trimmed) return null;
  if (UPLOADED_IMAGE_PATH.test(trimmed)) {
    return `${apiBaseUrl}${trimmed}`;
  }
  try {
    const url = new URL(trimmed);
    return url.protocol === "https:" && !url.username && !url.password ? url.href : null;
  } catch {
    return null;
  }
}

export function isValidLesson(lesson) {
  return Number.isSafeInteger(lesson?.id) && lesson.id > 0
    && typeof lesson.title === "string" && lesson.title.trim().length > 0
    && typeof lesson.completed === "boolean";
}

export function estimateReadMinutes(text) {
  if (typeof text !== "string" || !text.trim()) return null;
  const words = text.trim().split(/\s+/).length;
  return Math.max(1, Math.round(words / 180));
}

export function initialLessonIndex(lessons, requestedLessonId = null) {
  if (!Array.isArray(lessons) || !lessons.length) return 0;
  if (requestedLessonId) {
    const matchedIndex = lessons.findIndex(item => item?.id === requestedLessonId);
    if (matchedIndex >= 0) return matchedIndex;
  }
  const firstIncomplete = lessons.findIndex(item => isValidLesson(item) && !item.completed);
  return firstIncomplete >= 0 ? firstIncomplete : 0;
}
