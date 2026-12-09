import { apiClient, ApiError } from "../../../lib/apiClient";

export const getAssessments = () => apiClient.get("/api/assessments");
export const getMyDiagnosticResults = (options) => apiClient.get("/api/diagnostic-results/mine", options);
export const getQuestions = (assessmentId) => apiClient.get(`/api/assessments/${assessmentId}/questions`);
export const createAttempt = ({ userId, assessmentId }) =>
  apiClient.post("/api/assessment-attempts", { userId, assessmentId });
export const submitResponses = (attemptId, responses) =>
  apiClient.post(`/api/assessment-attempts/${attemptId}/responses`, { responses });

export async function createDiagnosticResult(attemptId) {
  const csrf = await apiClient.get("/api/auth/csrf");
  if (!csrf?.token || csrf.headerName !== "X-CSRF-TOKEN") {
    throw new ApiError("The backend did not return a valid security token. Please try again.", { code: "INVALID_RESPONSE" });
  }
  return apiClient.post(`/api/assessment-attempts/${attemptId}/diagnostic-result`, {}, {
    headers: { [csrf.headerName]: csrf.token },
  });
}

export const getDiagnosticResultSummary = (resultId, options) =>
  apiClient.get(`/api/diagnostic-results/${encodeURIComponent(resultId)}/summary`, options);
