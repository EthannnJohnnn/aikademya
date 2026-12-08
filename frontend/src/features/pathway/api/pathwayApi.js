import { ApiError, apiClient } from "../../../lib/apiClient";

export async function getPersonalizedPathway(resultId, options) {
  const pathway = await apiClient.get(
    "/api/my-learning-pathways/" + encodeURIComponent(resultId),
    options,
  );
  if (!pathway || !Array.isArray(pathway.modules)) {
    throw new ApiError("The pathway service returned an invalid response.", { code: "INVALID_RESPONSE" });
  }
  return pathway;
}
