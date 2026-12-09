import { ApiError, apiClient } from "../../../lib/apiClient";

function validatePathwayResponse(pathway) {
  if (!pathway || !Array.isArray(pathway.modules)) {
    throw new ApiError("The pathway service returned an invalid response.", { code: "INVALID_RESPONSE" });
  }
  return pathway;
}

export async function getPersonalizedPathway(resultId, options) {
  const pathway = await apiClient.get(
    "/api/my-learning-pathways/" + encodeURIComponent(resultId),
    options,
  );
  return validatePathwayResponse(pathway);
}

export async function getLatestPersonalizedPathway(options) {
  const pathway = await apiClient.get("/api/my-learning-pathways/latest", options);
  return validatePathwayResponse(pathway);
}
