import { apiClient } from "../../../lib/apiClient";

export const getAssessments = () => apiClient.get("/api/assessments");
export const getQuestions = (assessmentId) => apiClient.get(`/api/assessments/${assessmentId}/questions`);
export const createAttempt = ({ userId, assessmentId }) =>
  apiClient.post("/api/assessment-attempts", { userId, assessmentId });
export const submitResponses = (attemptId, responses) =>
  apiClient.post(`/api/assessment-attempts/${attemptId}/responses`, { responses });
