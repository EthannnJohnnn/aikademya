import { apiClient } from "../../../lib/apiClient";
import { getCsrfHeaders } from "../../auth/api/sessionApi";

export const getMe = (options) => apiClient.get("/api/account/me", options);
export const updateMe = async ({ email }) => apiClient.patch("/api/account/me", { email }, {
  headers: await getCsrfHeaders(),
});
