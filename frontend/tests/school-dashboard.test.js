import assert from "node:assert/strict";
import { after, test } from "node:test";
import React from "react";
import { renderToStaticMarkup } from "react-dom/server";
import { MemoryRouter } from "react-router";
import { createServer } from "vite";

const server = await createServer({ server: { middlewareMode: true, hmr: false }, appType: "custom" });
after(() => server.close());
const { schoolSummary, completion, progressStatus, visibleTeachers } = await server.ssrLoadModule("/src/features/school/lib/schoolProgress.js");
const { schoolDashboardDemo } = await server.ssrLoadModule("/src/features/school/demo/schoolDashboardDemo.js");
const { default: SchoolOverview } = await server.ssrLoadModule("/src/features/school/components/SchoolOverview.jsx");
const { default: SchoolDashboardPage, DashboardMessage } = await server.ssrLoadModule("/src/features/school/pages/SchoolDashboardPage.jsx");
const { getSchoolDashboard, validateSchoolDashboard, dashboardError } = await server.ssrLoadModule("/src/features/school/api/schoolDashboardApi.js");

test("school metrics reconcile with the sample teacher records", () => {
  assert.deepEqual(schoolSummary(schoolDashboardDemo.teachers), {
    total: 8, started: 6, completed: 2, notStarted: 2, inProgress: 4, average: 54,
  });
  assert.deepEqual(schoolSummary([]), { total: 0, started: 0, completed: 0, notStarted: 0, inProgress: 0, average: 0 });
  assert.equal(completion({ completed: 0, total: 0 }), 0);
  assert.equal(progressStatus({ completed: 0, total: 0 }), "Not started");
  assert.equal(progressStatus({ completed: 0, started: 1, total: 3 }), "In progress");
});

test("search and status filters combine without changing school-wide metrics or source records", () => {
  const before = JSON.stringify(schoolDashboardDemo);
  const teachers = schoolDashboardDemo.teachers;
  assert.deepEqual(visibleTeachers(teachers, { query: "  NINA@EXAMPLE  ", status: "Not started" }).map(row => row.name), ["Nina Flores"]);
  assert.equal(visibleTeachers(teachers, { query: "Nina", status: "Completed" }).length, 0);
  assert.equal(visibleTeachers(teachers, { status: "In progress" }).length, 4);
  const ordered = visibleTeachers(teachers, { sort: "progress" });
  assert.equal(ordered[0].name, "Andrea Santos");
  assert.equal(ordered[1].name, "Marco Reyes");
  assert.equal(schoolSummary(teachers).total, 8);
  assert.equal(JSON.stringify(schoolDashboardDemo), before);
});

test("overview renders accessible progress, status labels, filters and teacher detail controls", () => {
  const html = renderToStaticMarkup(React.createElement(SchoolOverview, { data: schoolDashboardDemo, preview: true }));
  for (const expected of ["54%", "Teacher progress", "Learning at a glance", 'type="search"', "All statuses", "Highest progress", 'scope="col"', 'scope="row"', 'aria-label="Andrea Santos module completion"', 'aria-label="View progress for Andrea Santos"', 'aria-expanded="false"', "Not started", "Completed", "Sample snapshot"]) {
    assert.ok(html.includes(expected), `Missing ${expected}`);
  }
  assert.equal((html.match(/<progress /g) || []).length, 8);
});

test("default mode never renders fictional school data even with a preview URL", () => {
  const html = renderToStaticMarkup(React.createElement(MemoryRouter, { initialEntries: ["/admin/dashboard?preview=populated"] }, React.createElement(SchoolDashboardPage)));
  assert.match(html, /Loading your school overview/);
  assert.doesNotMatch(html, /Andrea Santos|Mapag-asa Demo School|Preview states/);
});

const liveData = {
  schoolId: 1, schoolName: "Test school", generatedAt: "2026-12-05T00:00:00Z",
  teachers: [{ id: 1, email: "test@example.com", total: 3, started: 1, completed: 0, lastUpdated: null }],
};

test("dashboard API uses credentialed reads, preserves cancellation and accepts real empty results", async () => {
  const original = globalThis.fetch;
  const controller = new AbortController();
  try {
    globalThis.fetch = async (url, options) => {
      assert.equal(new URL(url).pathname, "/api/school-dashboard");
      assert.equal(new URL(url).search, "");
      assert.equal(options.credentials, "include");
      assert.equal(options.signal, controller.signal);
      return new Response(JSON.stringify({ ...liveData, teachers: [] }), { status: 200 });
    };
    assert.deepEqual((await getSchoolDashboard({ signal: controller.signal })).teachers, []);
    globalThis.fetch = async () => { throw new DOMException("Aborted", "AbortError"); };
    await assert.rejects(getSchoolDashboard({ signal: controller.signal }), { name: "AbortError" });
  } finally { globalThis.fetch = original; }
});

test("invalid counts and server failures cannot turn into successful school data", async () => {
  for (const data of [null, {}, { ...liveData, teachers: [null] },
    { ...liveData, teachers: [{ ...liveData.teachers[0], completed: 4 }] },
    { ...liveData, teachers: [{ ...liveData.teachers[0], total: -1 }] }]) {
    assert.throws(() => validateSchoolDashboard(data), { code: "INVALID_RESPONSE" });
  }
  const original = globalThis.fetch;
  try {
    for (const status of [401, 403, 500]) {
      globalThis.fetch = async () => new Response("private server details", { status });
      await assert.rejects(getSchoolDashboard(), error => {
        assert.equal(error.status, status);
        assert.doesNotMatch(dashboardError(error), /private server details/);
        return true;
      });
    }
  } finally { globalThis.fetch = original; }
  assert.match(dashboardError({ status: 401 }), /session has expired/);
  assert.match(dashboardError({ status: 403 }), /school assignment/);
});

test("live rendering uses persisted identity and in-progress state without sample labels", () => {
  const data = validateSchoolDashboard(liveData);
  const html = renderToStaticMarkup(React.createElement(SchoolOverview, { data }));
  assert.match(html, /test@example.com/);
  assert.match(html, /In progress/);
  assert.doesNotMatch(html, /Fictional|Sample snapshot|Invalid Date/);
});

test("loading, empty and failure states are explicit and retry is available", () => {
  const render = kind => renderToStaticMarkup(React.createElement(DashboardMessage, { kind, onRetry: () => {} }));
  assert.match(render("loading"), /aria-busy="true"/);
  assert.match(render("empty"), /There are no teachers to display yet/);
  assert.match(render("error"), /role="alert"/);
  assert.match(render("error"), /Try again/);
  assert.doesNotMatch(render("unavailable"), /Try again/);
});
