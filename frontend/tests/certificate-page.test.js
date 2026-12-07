import assert from "node:assert/strict";
import { after, test } from "node:test";
import React from "react";
import { renderToStaticMarkup } from "react-dom/server";
import { MemoryRouter } from "react-router";
import { createServer } from "vite";

const server = await createServer({ server: { middlewareMode: true, hmr: false }, appType: "custom" });
after(() => server.close());
const { default: App } = await server.ssrLoadModule("/src/app/App.jsx");
const { AuthContext } = await server.ssrLoadModule("/src/features/auth/context/AuthContext.js");
const { loginDestination, navigationFor } = await server.ssrLoadModule("/src/features/auth/lib/roleAccess.js");
const teacher = { userId: 1, email: "teacher@example.com", roles: ["Teacher"] };
function render(user, initialLoading = false) {
  return renderToStaticMarkup(React.createElement(MemoryRouter, { initialEntries: ["/certificates"] },
    React.createElement(AuthContext.Provider, { value: { user, initialLoading } }, React.createElement(App))));
}

test("certificate page makes no eligibility claim and offers no working download", () => {
  const html = render(teacher);
  assert.match(html, /Your eligibility has not been checked/);
  assert.match(html, /Certificates are not available yet/);
  assert.match(html, /<button[^>]*disabled=""[^>]*aria-describedby="certificate-download-note"[^>]*>Download PDF/);
  assert.doesNotMatch(html, /href="[^"]*\.pdf|Congratulations|Certificate of completion|You are eligible|You are ineligible/);
  assert.match(html, /href="\/dashboard"[^>]*>Back to teacher dashboard/);
  assert.match(html, /href="\/modules"[^>]*>Browse learning modules/);
});

test("certificate route waits for authentication and denies non-teacher roles", () => {
  assert.equal(render(null), "");
  assert.match(render(null, true), /Checking your session/);
  for (const roles of [["Administrator"], [], ["Unsupported"]]) {
    const html = render({ ...teacher, roles });
    assert.match(html, /Access denied/);
    assert.doesNotMatch(html, /Your eligibility has not been checked|href="\/certificates"/);
  }
  assert.match(render({ ...teacher, roles: ["Teacher", "Administrator"] }), /Your eligibility has not been checked/);
});

test("certificate navigation and login return stay limited to teachers", () => {
  assert.ok(navigationFor(teacher).some(item => item.path === "/certificates"));
  assert.equal(loginDestination(teacher, { pathname: "/certificates" }), "/certificates");
  assert.equal(loginDestination({ ...teacher, roles: ["Administrator"] }, { pathname: "/certificates" }), "/admin/dashboard");
});
