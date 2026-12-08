import { apiClient, ApiError, request } from "../../../lib/apiClient";
import { getCsrfHeaders } from "../../auth/api/sessionApi";

const scenarioPath = (moduleId, lessonId) =>
  `/api/modules/${encodeURIComponent(moduleId)}/lessons/${encodeURIComponent(lessonId)}/scenarios`;

export async function getLessonScenarios(moduleId, lessonId, signal) {
  const rows = await apiClient.get(scenarioPath(moduleId, lessonId), { signal });
  if (!Array.isArray(rows)) throw new ApiError("Invalid scenario list", { code: "INVALID_RESPONSE" });
  return rows;
}

export async function submitScenarioResponse(moduleId, lessonId, scenarioId, optionId) {
  const attempt = await request(
    `${scenarioPath(moduleId, lessonId)}/${encodeURIComponent(scenarioId)}/response`,
    {
      method: "PUT",
      headers: await getCsrfHeaders(),
      data: { optionId },
    },
  );
  if (
    !attempt
    || !Number.isSafeInteger(attempt.selectedOptionId)
    || typeof attempt.recommended !== "boolean"
    || typeof attempt.feedback !== "string"
  ) {
    throw new ApiError("Invalid scenario response", { code: "INVALID_RESPONSE" });
  }
  return attempt;
}

export function scenarioError(error, saving = false) {
  if (error.status === 401) return "Your session has expired. Sign in again to continue.";
  if (error.status === 403) return "Access denied. Sign in with a teacher account.";
  if (error.status === 404) return "This scenario is no longer available.";
  if (error.status === 409) return "This scenario has no response options yet.";
  return saving ? "Couldn’t check your response. Try again." : "Couldn’t load practice scenarios.";
}
