import assert from "node:assert/strict";
import { after, test } from "node:test";
import React from "react";
import { renderToStaticMarkup } from "react-dom/server";
import { MemoryRouter } from "react-router";
import { createServer } from "vite";

const server = await createServer({ server: { middlewareMode: true, hmr: false }, appType: "custom" });
after(() => server.close());
const { progressSummary } = await server.ssrLoadModule("/src/features/progress/lib/teacherProgress.js");
const { getTeacherProgress, validateTeacherProgress, progressError } = await server.ssrLoadModule("/src/features/progress/api/teacherProgressApi.js");
const { default: ProgressOverview } = await server.ssrLoadModule("/src/features/progress/components/ProgressOverview.jsx");
const { ProgressMessage } = await server.ssrLoadModule("/src/features/progress/pages/TeacherProgressPage.jsx");
const modules = ["NOT_STARTED", "IN_PROGRESS", "COMPLETED"].map((status, i) => ({ moduleId: i + 1, title: `Module ${i + 1}`, status, updatedAt: null }));
const render = element => renderToStaticMarkup(React.createElement(MemoryRouter, {}, element));

test("completion uses completed tracked modules and handles zero, partial and full completion", () => {
  assert.deepEqual(progressSummary([]), { total: 0, completed: 0, inProgress: 0, notStarted: 0, percentage: 0 });
  assert.deepEqual(progressSummary(modules), { total: 3, completed: 1, inProgress: 1, notStarted: 1, percentage: 33 });
  assert.equal(progressSummary([modules[1]]).percentage, 0);
  assert.equal(progressSummary([modules[2]]).percentage, 100);
});
test("recorded states render with accessible completion and relevant module links", () => {
  const html = render(React.createElement(ProgressOverview, { modules }));
  for (const text of ["33%", "Not started", "In progress", "Completed", "Continue module", "Review module", 'href="/modules/2"', 'aria-label="Overall module completion"', "No update time recorded"]) assert.ok(html.includes(text), text);
  assert.doesNotMatch(html, /Invalid Date|50%|Mark complete/);
});
test("empty, loading and failure states do not fabricate progress", () => {
  const empty = render(React.createElement(ProgressOverview, { modules: [] }));
  assert.match(empty, /No recorded progress yet/); assert.match(empty, /0%/);
  assert.match(empty, /href="\/modules"/);
  assert.match(render(React.createElement(ProgressMessage)), /aria-busy="true"/);
  const error = render(React.createElement(ProgressMessage, { error: "Unavailable", onRetry() {} }));
  assert.match(error, /role="alert"/); assert.match(error, /Try again/);
});
test("teacher retrieval is credentialed, cancellable and has no caller-controlled identity", async () => {
  const original = globalThis.fetch;
  const controller = new AbortController();
  try {
    globalThis.fetch = async (url, options) => {
      assert.equal(new URL(url).pathname, "/api/module-progress/mine"); assert.equal(new URL(url).search, "");
      assert.equal(options.credentials, "include"); assert.equal(options.signal, controller.signal);
      return new Response(JSON.stringify({ modules }), { status: 200 });
    };
    assert.deepEqual(await getTeacherProgress({ signal: controller.signal }), { modules });
    globalThis.fetch = async () => { throw new DOMException("Aborted", "AbortError"); };
    await assert.rejects(getTeacherProgress(), { name: "AbortError" });
  } finally { globalThis.fetch = original; }
});
test("invalid or duplicate records are rejected rather than double counted", () => {
  for (const data of [null, {}, { modules: [modules[0], modules[0]] }, { modules: [{ ...modules[0], status: "UNKNOWN" }] },
    { modules: [{ ...modules[0], updatedAt: "yesterday" }] }, { modules: [null] }, { modules: [{ ...modules[0], moduleId: -1 }] }]) {
    assert.throws(() => validateTeacherProgress(data), { code: "INVALID_RESPONSE" });
  }
  assert.deepEqual(validateTeacherProgress({ modules: [] }), { modules: [] });
});
test("API failures stay failures and display safe session/permission/retry guidance", async () => {
  const original = globalThis.fetch;
  try {
    for (const status of [401, 403, 500]) {
      globalThis.fetch = async () => new Response("private server error", { status });
      await assert.rejects(getTeacherProgress(), error => {
        assert.equal(error.status, status); assert.doesNotMatch(progressError(error), /private server error/); return true;
      });
    }
  } finally { globalThis.fetch = original; }
  assert.match(progressError({ status: 401 }), /session has expired/);
  assert.match(progressError({ status: 403 }), /Teacher role/);
});
