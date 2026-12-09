import { apiClient, ApiError, request } from "../../../lib/apiClient";
import { getCsrfHeaders } from "../../auth/api/sessionApi";

const lessonPath = moduleId => `/api/modules/${encodeURIComponent(moduleId)}/lessons`;

export async function getLessons(moduleId, signal) {
  const rows = await apiClient.get(lessonPath(moduleId), { signal });
  if (!Array.isArray(rows)) throw new ApiError("Invalid lesson list", { code: "INVALID_RESPONSE" });
  return rows;
}

export async function completeLesson(moduleId, lessonId) {
  await request(`${lessonPath(moduleId)}/${encodeURIComponent(lessonId)}/completion`, {
    method: "PUT",
    headers: await getCsrfHeaders(),
  });
}

export function lessonError(error, saving = false) {
  if (error.status === 401) return "Your session has expired. Sign in again to continue.";
  if (error.status === 403) return "Access denied. Sign in with a teacher account.";
  if (error.status === 404) return "This learning content is no longer available.";
  if (error.status === 409) {
    return saving
      ? "Complete this lesson’s content and practice scenarios with the recommended choice first."
      : "This lesson has no learning content yet.";
  }
  return saving ? "Couldn’t save completion. Try again." : "Couldn’t load the lessons.";
}
