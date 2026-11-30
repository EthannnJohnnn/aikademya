import { apiClient } from "../../../lib/apiClient";

export function getModules(signal) {
  return apiClient.get("/api/modules", { signal });
}

export function getModule(id, signal) {
  return apiClient.get(`/api/modules/${encodeURIComponent(id)}`, { signal });
}
