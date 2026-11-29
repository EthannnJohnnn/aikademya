import { apiClient, ApiError } from "../../../lib/apiClient";

async function sessionPost(path, data) {
  // Obtain a fresh session-bound token; login/logout rotate or remove it.
  const csrf = await apiClient.get("/api/auth/csrf");
  if (!csrf?.token || csrf.headerName !== "X-CSRF-TOKEN") {
    throw new ApiError("The backend did not return a valid security token. Please try again.", { code: "INVALID_RESPONSE" });
  }
  return apiClient.post(path, data, { headers: { [csrf.headerName]: csrf.token } });
}

export const register = ({ email, password }) => sessionPost("/api/auth/register", { email: email.trim(), password });
export const login = (credentials) => sessionPost("/api/auth/login", credentials);
export const me = (options) => apiClient.get("/api/auth/me", options);
export const logout = () => sessionPost("/api/auth/logout");
