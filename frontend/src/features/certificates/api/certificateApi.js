import { apiClient, ApiError } from "../../../lib/apiClient";

const root = "/api/my-certificates";
export function getCertificates(signal) { return apiClient.get(root, { signal }); }
export async function issueCertificate(moduleId, recipientName) {
  const csrf = await apiClient.get("/api/auth/csrf");
  if (!csrf?.token || csrf.headerName !== "X-CSRF-TOKEN") {
    throw new ApiError("Unable to prepare a secure request. Refresh and try again.", { code: "INVALID_RESPONSE" });
  }
  return apiClient.post(`${root}/modules/${moduleId}`, { recipientName }, { headers: { [csrf.headerName]: csrf.token } });
}
export function getCertificatePdf(id) { return apiClient.get(`${root}/${id}/pdf`, { responseType: "pdf" }); }
export function certificateError(error) {
  if (error.code === "NETWORK_ERROR" || error.code === "INVALID_RESPONSE") return error.message;
  return ({
    400: "Check the recipient name (up to 120 characters). The name and module title must use characters supported by the certificate font.",
    401: "Your session has expired. Sign in again to continue.",
    403: "A current Teacher role and valid session are required. Refresh or sign in again.",
    404: "The module or certificate is no longer available to this account. Refresh to check again.",
    409: "This module is not eligible for a new certificate. Refresh to check its recorded progress.",
  })[error.status] || "Certificates are temporarily unavailable. Please try again.";
}
