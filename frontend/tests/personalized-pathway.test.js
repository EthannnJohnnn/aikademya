import assert from "node:assert/strict";
import { after, test } from "node:test";
import React from "react";
import { renderToStaticMarkup } from "react-dom/server";
import { MemoryRouter } from "react-router";
import { createServer } from "vite";

const server = await createServer({ server: { middlewareMode: true, hmr: false }, appType: "custom" });
after(() => server.close());
const { getLatestPersonalizedPathway, getPersonalizedPathway } = await server.ssrLoadModule("/src/features/pathway/api/pathwayApi.js");
const { default: PathwayModuleList } = await server.ssrLoadModule("/src/features/pathway/components/PathwayModuleList.jsx");

test("pathway reads use the result-specific endpoint with session credentials", async t => {
  const fetch = t.mock.method(globalThis, "fetch", async () => Response.json({
    resultId: 17, pathwayId: 4, assessmentTitle: "AI Literacy",
    modules: [{ moduleId: 21, title: "Prompt Practice", description: "Practice clear prompts.",
      sequenceNumber: 1, status: "NOT_STARTED", updatedAt: null, isNext: true }],
  }));
  const pathway = await getPersonalizedPathway(17);
  assert.equal(pathway.modules[0].moduleId, 21);
  assert.equal(new URL(fetch.mock.calls[0].arguments[0]).pathname, "/api/my-learning-pathways/17");
  assert.equal(fetch.mock.calls[0].arguments[1].credentials, "include");
});

test("pathway list shows sequence, progress, next module, and module navigation", () => {
  const html = renderToStaticMarkup(React.createElement(MemoryRouter, null,
    React.createElement(PathwayModuleList, { modules: [
      { moduleId: 21, title: "Prompt Practice", description: "Practice clear prompts.",
        sequenceNumber: 1, status: "COMPLETED", isNext: false },
      { moduleId: 22, title: "Verify Content", description: "Check claims.",
        sequenceNumber: 2, status: "IN_PROGRESS", isNext: true },
    ] })));
  for (const expected of [
    "1 of 2 modules completed", "Step 1", "Completed", "Step 2",
    "In Progress", "Next learning module", 'href="/modules/22"',
  ]) assert.ok(html.includes(expected), "Missing " + expected);
});

test("latest pathway read uses the latest endpoint with session credentials", async t => {
  const fetch = t.mock.method(globalThis, "fetch", async () => Response.json({
    resultId: 17, pathwayId: 4, assessmentTitle: "AI Literacy", modules: [],
  }));
  const pathway = await getLatestPersonalizedPathway();
  assert.equal(pathway.resultId, 17);
  assert.equal(new URL(fetch.mock.calls[0].arguments[0]).pathname, "/api/my-learning-pathways/latest");
  assert.equal(fetch.mock.calls[0].arguments[1].credentials, "include");
});

test("pathway list explains when no pathway modules are assigned", () => {
  const html = renderToStaticMarkup(React.createElement(MemoryRouter, null,
    React.createElement(PathwayModuleList, { modules: [] })));
  assert.match(html, /No pathway assigned yet/);
  assert.match(html, /href="\/diagnostic"/);
});
