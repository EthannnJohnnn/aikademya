import { apiClient, ApiError } from "../../../lib/apiClient";

export function validateTeacherProgress(data) {
  const ids = new Set();
  if (!data || !Array.isArray(data.modules) || data.modules.some(row => {
    if (!row || !Number.isSafeInteger(row.moduleId) || row.moduleId <= 0 || ids.has(row.moduleId)
        || typeof row.title !== "string" || !row.title.trim()
        || !["NOT_STARTED", "IN_PROGRESS", "COMPLETED"].includes(row.status)
        || (row.updatedAt !== null && (typeof row.updatedAt !== "string" || !Number.isFinite(Date.parse(row.updatedAt))))) return true;
    ids.add(row.moduleId);
    return false;
  })) throw new ApiError("The progress response was invalid. Please try again.", { code: "INVALID_RESPONSE" });
  return data;
}

export async function getTeacherProgress(options) {
  return validateTeacherProgress(await apiClient.get("/api/module-progress/mine", options));
}

export function progressError(error) {
  if (error.status === 401) return "Your session has expired. Sign out and sign in again.";
  if (error.status === 403) return "A current Teacher role is required to view your progress.";
  if (error.code === "NETWORK_ERROR" || error.code === "INVALID_RESPONSE") return error.message;
  return "We couldn’t load your progress. Please try again.";
}
