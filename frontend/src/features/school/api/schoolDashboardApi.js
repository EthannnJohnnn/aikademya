import { apiClient, ApiError } from "../../../lib/apiClient";

export function validateSchoolDashboard(data) {
  const validCount = value => Number.isInteger(value) && value >= 0;
  if (!data || !Number.isInteger(data.schoolId) || typeof data.schoolName !== "string"
      || !data.schoolName.trim() || typeof data.generatedAt !== "string" || !Number.isFinite(Date.parse(data.generatedAt))
      || !Array.isArray(data.teachers) || data.teachers.some(row => !row || !Number.isInteger(row.id)
        || typeof row.email !== "string" || !row.email.trim()
        || !validCount(row.total) || !validCount(row.started) || !validCount(row.completed)
        || row.completed > row.started || row.started > row.total
        || (row.lastUpdated !== null && (typeof row.lastUpdated !== "string" || !Number.isFinite(Date.parse(row.lastUpdated)))))) {
    throw new ApiError("The school overview response was invalid. Please try again.", { code: "INVALID_RESPONSE" });
  }
  return { ...data, teachers: data.teachers.map(row => ({ ...row, name: row.email })) };
}

export async function getSchoolDashboard(options) {
  return validateSchoolDashboard(await apiClient.get("/api/school-dashboard", options));
}

export function dashboardError(error) {
  if (error.status === 401) return "Your session has expired. Sign out and sign in again.";
  if (error.status === 403) return "A current Administrator role and school assignment are required. Contact your project administrator.";
  if (error.code === "NETWORK_ERROR" || error.code === "INVALID_RESPONSE") return error.message;
  return "The school overview could not be loaded. Please try again.";
}
