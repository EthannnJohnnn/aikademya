import { ApiError, apiClient } from "../../../lib/apiClient";

const RECOMMENDED_LEVELS = new Set(["IMPROVEMENT", "DEVELOPING"]);

export async function getRecommendedModules(resultId, signal) {
  const result = await apiClient.get(
    `/api/diagnostic-results/${encodeURIComponent(resultId)}/summary`,
    { signal },
  );
  if (!result || !Array.isArray(result.competencies)) {
    throw new ApiError("The backend returned an invalid diagnostic result.", { code: "INVALID_RESPONSE" });
  }

  const eligible = result.competencies
    .filter((competency) => RECOMMENDED_LEVELS.has(competency.level)
      && competency.score != null
      && Number.isFinite(Number(competency.score)))
    .map((competency) => ({ ...competency, score: Number(competency.score) }))
    .sort((left, right) => left.score - right.score
      || Number(left.competencyId) - Number(right.competencyId));

  if (eligible.length === 0) {
    const emptyMessage = result.evaluationStatus === "NOT_EVALUATED"
      ? "Your submitted responses are saved, but no competency scores are available for recommendations yet."
      : "No modules are recommended for the currently evaluated competency levels.";
    return { result, modules: [], emptyMessage };
  }

  const mappingLists = await Promise.all(eligible.map(async (competency) => {
    const modules = await apiClient.get(
      `/api/competencies/${encodeURIComponent(competency.competencyId)}/modules`,
      { signal },
    );
    if (!Array.isArray(modules)) {
      throw new ApiError("The recommendation service returned an invalid module list.", { code: "INVALID_RESPONSE" });
    }
    return { competency, modules };
  }));

  const recommendationsById = new Map();
  for (const { competency, modules } of mappingLists) {
    const orderedModules = modules.map((module, index) => ({ module, index }))
      .sort((left, right) => {
        const leftOrder = Number.isFinite(Number(left.module.displayOrder))
          ? Number(left.module.displayOrder) : Number.MAX_SAFE_INTEGER;
        const rightOrder = Number.isFinite(Number(right.module.displayOrder))
          ? Number(right.module.displayOrder) : Number.MAX_SAFE_INTEGER;
        return leftOrder - rightOrder || left.index - right.index;
      });

    for (const { module } of orderedModules) {
      if (module.id == null || typeof module.title !== "string") {
        throw new ApiError("The recommendation service returned an invalid module.", { code: "INVALID_RESPONSE" });
      }
      const key = String(module.id);
      const existing = recommendationsById.get(key);
      if (existing) {
        existing.recommendedCompetencies.push(competency.name);
      } else {
        recommendationsById.set(key, {
          id: module.id,
          title: module.title,
          description: module.description,
          displayOrder: module.displayOrder,
          recommendedCompetencies: [competency.name],
        });
      }
    }
  }

  const modules = [...recommendationsById.values()];
  return {
    result,
    modules,
    emptyMessage: modules.length === 0
      ? "No learning modules are currently mapped to these improvement areas."
      : "",
  };
}
