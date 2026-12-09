import { apiClient, ApiError, request } from "../../../lib/apiClient";
import { getCsrfHeaders } from "../../auth/api/sessionApi";

function assertArray(value, label) {
  if (!Array.isArray(value)) {
    throw new ApiError(`The backend returned an invalid ${label} list.`, { code: "INVALID_RESPONSE" });
  }
  return value;
}

async function adminWrite(path, method, data) {
  const headers = await getCsrfHeaders();
  return request(path, { method, data, headers });
}

// --- Modules ---

export async function listAdminModules(signal) {
  return assertArray(await apiClient.get("/api/admin/content/modules", { signal }), "module");
}

export function createAdminModule(payload) {
  return adminWrite("/api/admin/content/modules", "POST", payload);
}

export function updateAdminModule(moduleId, payload) {
  return adminWrite(`/api/admin/content/modules/${encodeURIComponent(moduleId)}`, "PUT", payload);
}

export function deleteAdminModule(moduleId) {
  return adminWrite(`/api/admin/content/modules/${encodeURIComponent(moduleId)}`, "DELETE");
}

// --- Lessons ---

export async function listAdminLessons(moduleId, signal) {
  return assertArray(
    await apiClient.get(`/api/admin/content/modules/${encodeURIComponent(moduleId)}/lessons`, { signal }),
    "lesson",
  );
}

export function createAdminLesson(payload) {
  return adminWrite("/api/admin/content/lessons", "POST", payload);
}

export function updateAdminLesson(lessonId, payload) {
  return adminWrite(`/api/admin/content/lessons/${encodeURIComponent(lessonId)}`, "PUT", payload);
}

export function deleteAdminLesson(lessonId) {
  return adminWrite(`/api/admin/content/lessons/${encodeURIComponent(lessonId)}`, "DELETE");
}

export async function reorderAdminLessons(moduleId, ids) {
  return assertArray(
    await adminWrite(`/api/admin/content/modules/${encodeURIComponent(moduleId)}/lessons/reorder`, "PUT", { ids }),
    "lesson",
  );
}

// --- Uploaded Images ---

export async function uploadAdminImage(file) {
  const formData = new FormData();
  formData.append("file", file);
  const uploaded = await adminWrite("/api/admin/content/images", "POST", formData);
  if (!uploaded || typeof uploaded.url !== "string" || !uploaded.url) {
    throw new ApiError("The backend did not return an uploaded image URL.", { code: "INVALID_RESPONSE" });
  }
  return uploaded;
}

// --- Scenarios ---

export async function listAdminScenarios(lessonId, signal) {
  return assertArray(
    await apiClient.get(`/api/admin/content/lessons/${encodeURIComponent(lessonId)}/scenarios`, { signal }),
    "scenario",
  );
}

export function createAdminScenario(payload) {
  return adminWrite("/api/admin/content/scenarios", "POST", payload);
}

export function updateAdminScenario(scenarioId, payload) {
  return adminWrite(`/api/admin/content/scenarios/${encodeURIComponent(scenarioId)}`, "PUT", payload);
}

export function deleteAdminScenario(scenarioId) {
  return adminWrite(`/api/admin/content/scenarios/${encodeURIComponent(scenarioId)}`, "DELETE");
}

// --- Competencies & Module Mappings ---

export async function listAdminCompetencies(signal) {
  return assertArray(await apiClient.get("/api/admin/content/competencies", { signal }), "competency");
}

export function createAdminCompetency(payload) {
  return adminWrite("/api/admin/content/competencies", "POST", payload);
}

export function updateAdminCompetency(competencyId, payload) {
  return adminWrite(`/api/admin/content/competencies/${encodeURIComponent(competencyId)}`, "PUT", payload);
}

export function deleteAdminCompetency(competencyId) {
  return adminWrite(`/api/admin/content/competencies/${encodeURIComponent(competencyId)}`, "DELETE");
}

export async function listCompetencyModules(competencyId, signal) {
  return assertArray(
    await apiClient.get(`/api/admin/content/competencies/${encodeURIComponent(competencyId)}/modules`, { signal }),
    "competency module",
  );
}

export function upsertCompetencyModule(competencyId, moduleId, displayOrder) {
  return adminWrite(
    `/api/admin/content/competencies/${encodeURIComponent(competencyId)}/modules/${encodeURIComponent(moduleId)}`,
    "PUT",
    { displayOrder },
  );
}

export async function reorderCompetencyModules(competencyId, ids) {
  return assertArray(
    await adminWrite(
      `/api/admin/content/competencies/${encodeURIComponent(competencyId)}/modules/reorder`,
      "PUT",
      { ids },
    ),
    "competency module",
  );
}

export function deleteCompetencyModule(competencyId, moduleId) {
  return adminWrite(
    `/api/admin/content/competencies/${encodeURIComponent(competencyId)}/modules/${encodeURIComponent(moduleId)}`,
    "DELETE",
  );
}

// --- Diagnostic Assessments & Questions ---

export async function listAdminAssessments(signal) {
  return assertArray(await apiClient.get("/api/admin/content/assessments", { signal }), "assessment");
}

export function createAdminAssessment(payload) {
  return adminWrite("/api/admin/content/assessments", "POST", payload);
}

export function updateAdminAssessment(assessmentId, payload) {
  return adminWrite(`/api/admin/content/assessments/${encodeURIComponent(assessmentId)}`, "PUT", payload);
}

export function deleteAdminAssessment(assessmentId) {
  return adminWrite(`/api/admin/content/assessments/${encodeURIComponent(assessmentId)}`, "DELETE");
}

export async function listAdminQuestions(assessmentId, signal) {
  return assertArray(
    await apiClient.get(`/api/admin/content/assessments/${encodeURIComponent(assessmentId)}/questions`, { signal }),
    "question",
  );
}

export function createAdminQuestion(payload) {
  return adminWrite("/api/admin/content/questions", "POST", payload);
}

export function updateAdminQuestion(questionId, payload) {
  return adminWrite(`/api/admin/content/questions/${encodeURIComponent(questionId)}`, "PUT", payload);
}

export function deleteAdminQuestion(questionId) {
  return adminWrite(`/api/admin/content/questions/${encodeURIComponent(questionId)}`, "DELETE");
}

export function contentAdminError(error, action = "load") {
  if (error?.code === "NETWORK_ERROR" || error?.code === "INVALID_RESPONSE") {
    return error.message;
  }
  if (error?.status === 400) {
    if (action === "upload-image") {
      return "Please upload a PNG, JPEG, WebP, or GIF image up to 2 MB.";
    }
    return "Please check the required fields and valid values, then try again.";
  }
  if (error?.status === 401) {
    return "Your session has expired. Sign in again to manage learning content.";
  }
  if (error?.status === 403) {
    return "Access denied. Administrator access is required to manage learning content.";
  }
  if (error?.status === 404) {
    return "The requested item could not be found. Refresh the list and try again.";
  }
  if (error?.status === 409) {
    if (action === "delete-module") {
      return "This module cannot be deleted yet. Delete its lessons first, or keep modules that have teacher progress or pathway records.";
    }
    if (action === "delete-lesson") {
      return "This lesson cannot be deleted while it still has interactive scenarios. Delete its scenarios first.";
    }
    if (action === "delete-competency") {
      return "This competency cannot be deleted while diagnostic questions or scores reference it.";
    }
    if (action === "create-competency" || action === "update-competency") {
      return "A competency with that name already exists.";
    }
    if (action === "create-assessment" || action === "update-assessment") {
      return "A diagnostic assessment with that title already exists.";
    }
    if (action === "delete-assessment") {
      return "This diagnostic cannot be deleted while it still has questions or recorded teacher attempts.";
    }
    if (action === "delete-question") {
      return "This question cannot be deleted because teachers have already submitted responses to it.";
    }
    return "This change conflicts with existing learning records.";
  }
  if (action === "upload-image") {
    return "Couldn’t upload the image. Please try again.";
  }
  if (action.startsWith("delete")) {
    return "Couldn’t delete this item. Please try again.";
  }
  if (action.startsWith("save") || action.startsWith("create") || action.startsWith("update") || action.startsWith("reorder")) {
    return "Couldn’t save your changes. Please try again.";
  }
  return "Couldn’t load learning content. Please try again.";
}
