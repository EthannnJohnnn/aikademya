import assert from "node:assert/strict";
import { after, test } from "node:test";
import React from "react";
import { renderToStaticMarkup } from "react-dom/server";
import { createServer } from "vite";

const server = await createServer({ server: { middlewareMode: true, hmr: false }, appType: "custom" });
after(() => server.close());
const { default: LessonScenarios, ScenarioList } = await server.ssrLoadModule("/src/features/modules/components/LessonScenarios.jsx");
const { getLessonScenarios, submitScenarioResponse, scenarioError } = await server.ssrLoadModule("/src/features/modules/api/scenarioApi.js");
const { summarizeScenarios } = await server.ssrLoadModule("/src/features/modules/lib/scenarioActivity.js");

const scenarios = [
  {
    id: 15,
    title: "Checking AI citations",
    situation: "An AI assistant generated three citations for a <Grade 8> handout.",
    prompt: "What should you do before distributing the handout?",
    scenarioOrder: 1,
    options: [
      { id: 101, label: "Verify each citation against the original source", optionOrder: 1 },
      { id: 102, label: "Share immediately to save time", optionOrder: 2 },
    ],
    attempt: null,
  },
];

const renderList = props => renderToStaticMarkup(React.createElement(ScenarioList, { scenarios, ...props }));

test("scenario list renders situation safely, radio options, disabled initial submit and feedback states", () => {
  const initial = renderList({});
  assert.match(initial, /Practice scenarios/);
  assert.match(initial, /Checking AI citations/);
  assert.match(initial, /for a &lt;Grade 8&gt; handout\./);
  assert.match(initial, /What should you do before distributing the handout\?/);
  assert.match(initial, /Verify each citation against the original source/);
  assert.match(initial, /0 of 1 practiced/);
  assert.match(initial, /<button[^>]*disabled=""[^>]*>Check response/);

  const selected = renderList({ selections: { 15: 102 } });
  assert.doesNotMatch(selected, /<button[^>]*disabled=""[^>]*>Check response/);

  const guidance = renderList({
    scenarios: [{
      ...scenarios[0],
      attempt: {
        selectedOptionId: 102,
        recommended: false,
        feedback: "Unverified AI citations can be fabricated.",
        respondedAt: "2026-12-08T01:00:00Z",
      },
    }],
  });
  assert.match(guidance, /Feedback reviewed/);
  assert.match(guidance, /Consider another approach/);
  assert.match(guidance, /Unverified AI citations can be fabricated\./);
  assert.match(guidance, /Select another option above/);
  assert.match(guidance, /<button[^>]*disabled=""[^>]*>Response checked/);

  const retrySelected = renderList({
    scenarios: [{
      ...scenarios[0],
      attempt: {
        selectedOptionId: 102,
        recommended: false,
        feedback: "Unverified AI citations can be fabricated.",
        respondedAt: "2026-12-08T01:00:00Z",
      },
    }],
    selections: { 15: 101 },
  });
  assert.match(retrySelected, />Check new response<\/button>/);

  const recommended = renderList({
    scenarios: [{
      ...scenarios[0],
      attempt: {
        selectedOptionId: 101,
        recommended: true,
        feedback: "Verifying citations protects accuracy.",
        respondedAt: "2026-12-08T01:05:00Z",
      },
    }],
  });
  assert.match(recommended, /Recommended choice/);
  assert.match(recommended, /Recommended practice/);
  assert.match(recommended, /All 1 recommended practice found/);
  assert.doesNotMatch(recommended, /Select another option above/);
});

test("loading, empty, malformed and legacy option-less scenarios have distinct states", () => {
  assert.match(renderToStaticMarkup(React.createElement(LessonScenarios, { moduleId: 2, lessonId: 7 })), /Loading practice scenarios/);
  assert.equal(renderList({ scenarios: [] }), "");
  assert.match(renderList({ scenarios: [null] }), /This scenario is unavailable/);
  const legacy = renderList({
    scenarios: [{ id: 20, situation: "Legacy prompt only.", options: [], attempt: null }],
  });
  assert.match(legacy, /Legacy prompt only\./);
  assert.match(legacy, /Response options are unavailable/);
  assert.doesNotMatch(legacy, /Check response/);
  assert.deepEqual(summarizeScenarios([{ id: 20, situation: "Legacy", options: [], attempt: null }]), {
    total: 0,
    attempted: 0,
    recommended: 0,
  });
});

test("scenario API reads and responses use session credentials, JSON body and fresh CSRF header", async t => {
  const calls = [];
  const attempt = {
    selectedOptionId: 101,
    recommended: true,
    feedback: "Verifying citations protects accuracy.",
    respondedAt: "2026-12-08T01:05:00Z",
  };
  t.mock.method(globalThis, "fetch", async (url, options) => {
    calls.push([new URL(url).pathname, options]);
    if (options.method === "PUT") return Response.json(attempt);
    if (url.endsWith("/csrf")) return Response.json({ headerName: "X-CSRF-TOKEN", token: "fixture-csrf" });
    return Response.json(scenarios);
  });

  assert.deepEqual(await getLessonScenarios(5, 7), scenarios);
  assert.deepEqual(await submitScenarioResponse(5, 7, 15, 101), attempt);
  assert.deepEqual(calls.map(([path]) => path), [
    "/api/modules/5/lessons/7/scenarios",
    "/api/auth/csrf",
    "/api/modules/5/lessons/7/scenarios/15/response",
  ]);
  assert.ok(calls.every(([, options]) => options.credentials === "include"));
  assert.equal(calls[2][1].headers["X-CSRF-TOKEN"], "fixture-csrf");
  assert.equal(calls[2][1].headers["Content-Type"], "application/json");
  assert.equal(calls[2][1].body, JSON.stringify({ optionId: 101 }));
});

test("malformed scenario payloads and HTTP failures remain explicit errors", async t => {
  const fetch = t.mock.method(globalThis, "fetch", async url => url.endsWith("/csrf")
    ? Response.json({ headerName: "X-CSRF-TOKEN", token: "fixture-csrf" })
    : Response.json({}));
  await assert.rejects(getLessonScenarios(5, 7), { code: "INVALID_RESPONSE" });
  await assert.rejects(submitScenarioResponse(5, 7, 15, 101), { code: "INVALID_RESPONSE" });

  fetch.mock.mockImplementation(async url => url.endsWith("/csrf")
    ? Response.json({ headerName: "X-CSRF-TOKEN", token: "fixture-csrf" })
    : new Response(null, { status: 409 }));
  await assert.rejects(submitScenarioResponse(5, 7, 15, 101), { status: 409 });

  assert.match(scenarioError({ status: 401 }), /session has expired/);
  assert.match(scenarioError({ status: 403 }), /teacher account/);
  assert.match(scenarioError({ status: 404 }), /no longer available/);
  assert.match(scenarioError({ status: 409 }), /no response options/);
  assert.match(scenarioError({ status: 500 }, true), /check your response/);
});
