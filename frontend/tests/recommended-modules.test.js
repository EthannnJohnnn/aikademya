import assert from "node:assert/strict";
import { after, test } from "node:test";
import { createServer } from "vite";

const server = await createServer({ server: { middlewareMode: true, hmr: false }, appType: "custom" });
after(() => server.close());
const { getRecommendedModules } = await server.ssrLoadModule("/src/features/pathway/api/recommendationApi.js");

test("recommendations use only eligible competencies, score priority, display order, and real module IDs", async (t) => {
  const result = {
    resultId: 27,
    evaluationStatus: "PARTIAL",
    competencies: [
      { competencyId: 3, name: "Prompt Construction", score: 48, level: "IMPROVEMENT" },
      { competencyId: 5, name: "AI Output Verification", score: 72, level: "DEVELOPING" },
      { competencyId: 8, name: "Privacy Awareness", score: 92, level: "STRENGTH" },
      { competencyId: 9, name: "Scenario competency", score: null, level: null },
    ],
  };
  const paths = [];
  const mockFetch = t.mock.method(globalThis, "fetch", async (url, options) => {
    const path = new URL(url).pathname;
    paths.push(path);
    if (path === "/api/diagnostic-results/27/summary") return Response.json(result);
    if (path === "/api/competencies/3/modules") return Response.json([
      { id: 100, title: "Prompt Basics", description: "Build clearer prompts.", displayOrder: 2 },
      { id: 101, title: "Prompt Planning", description: "Plan before writing.", displayOrder: 1 },
    ]);
    if (path === "/api/competencies/5/modules") return Response.json([
      { id: 100, title: "Prompt Basics", description: "Build clearer prompts.", displayOrder: 1 },
      { id: 102, title: "Verify Results", description: "Check generated content.", displayOrder: 2 },
    ]);
    return new Response(null, { status: 404 });
  });

  const data = await getRecommendedModules(27);

  assert.deepEqual(paths, [
    "/api/diagnostic-results/27/summary",
    "/api/competencies/3/modules",
    "/api/competencies/5/modules",
  ]);
  assert.deepEqual(data.modules.map(({ id }) => id), [101, 100, 102]);
  assert.equal(data.modules[0].title, "Prompt Planning");
  assert.ok(mockFetch.mock.calls.every(call => call.arguments[1].credentials === "include"));
});

test("unevaluated results do not request module mappings or appear as zero scores", async (t) => {
  const paths = [];
  t.mock.method(globalThis, "fetch", async url => {
    paths.push(new URL(url).pathname);
    return Response.json({ resultId: 28, evaluationStatus: "NOT_EVALUATED", overallScore: null, competencies: [
      { competencyId: 5, name: "Responsible AI", score: null, level: null },
    ] });
  });

  const data = await getRecommendedModules(28);
  assert.deepEqual(paths, ["/api/diagnostic-results/28/summary"]);
  assert.deepEqual(data.modules, []);
  assert.match(data.emptyMessage, /no competency scores/i);
});

test("recommendation API failures reject instead of masquerading as no matches", async (t) => {
  t.mock.method(globalThis, "fetch", async () => Response.json({ message: "unavailable" }, { status: 503 }));
  await assert.rejects(getRecommendedModules(29), { status: 503 });
});
