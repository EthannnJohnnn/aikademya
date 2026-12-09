import { apiClient } from "../../../lib/apiClient";
import { getCsrfHeaders } from "../../auth/api/sessionApi";

export const getMe = (options) => apiClient.get("/api/account/me", options);
export const updateMe = async ({ email, fullName }) => {
  const payload = fullName === undefined ? { email } : { email, fullName };
  return apiClient.patch("/api/account/me", payload, {
    headers: await getCsrfHeaders(),
  });
};
export const changePassword = async ({ currentPassword, newPassword }) =>
  apiClient.patch("/api/account/me/password", { currentPassword, newPassword }, {
    headers: await getCsrfHeaders(),
  });
