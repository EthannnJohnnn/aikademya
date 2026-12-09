import assert from "node:assert/strict";
import { after, test } from "node:test";
import React from "react";
import { renderToStaticMarkup } from "react-dom/server";
import { MemoryRouter } from "react-router";
import { createServer } from "vite";

const server = await createServer({ server: { middlewareMode: true, hmr: false }, appType: "custom" });
after(() => server.close());
const { getModules, getModule } = await server.ssrLoadModule("/src/features/modules/api/moduleApi.js");
const { default: ModuleCard } = await server.ssrLoadModule("/src/features/modules/components/ModuleCard.jsx");

test("catalog and detail reads use the module endpoints and carry session credentials", async t => {
  const module = { id: 7, title: "Foundations", description: "Recognize AI in the classroom." };
  const fetch = t.mock.method(globalThis, "fetch", async url => {
    const path = new URL(url).pathname;
    if (path === "/api/modules") return Response.json([module]);
    if (path === "/api/modules/7") return Response.json(module);
    return new Response(null, { status: 404 });
  });
  assert.deepEqual(await getModules(), [module]);
  assert.deepEqual(await getModule(7), module);
  await assert.rejects(getModule(8), { status: 404 });
  assert.ok(fetch.mock.calls.every(call => call.arguments[1].credentials === "include"));
});

test("each module card links its title to its own detail page and handles legacy descriptions", () => {
  function render(description) {
    return renderToStaticMarkup(React.createElement(MemoryRouter, null,
      React.createElement(ModuleCard, { module: { id: 7, title: "Foundations", description } })));
  }
  assert.match(render("Learn AI"), /href="\/modules\/7"[^>]*>Foundations<\/a>/);
  assert.match(render("Learn AI"), /Learn AI/);
  assert.match(render(null), /No description available/);

  const completedHtml = renderToStaticMarkup(React.createElement(MemoryRouter, null,
    React.createElement(ModuleCard, {
      module: { id: 7, title: "Foundations", description: "Learn AI" },
      status: "COMPLETED",
    })));
  assert.match(completedHtml, /Completed/);
  assert.match(completedHtml, /Review module/);

  const inProgressHtml = renderToStaticMarkup(React.createElement(MemoryRouter, null,
    React.createElement(ModuleCard, {
      module: { id: 7, title: "Foundations", description: "Learn AI" },
      status: "IN_PROGRESS",
    })));
  assert.match(inProgressHtml, /In progress/);
  assert.match(inProgressHtml, /Continue learning/);
});
