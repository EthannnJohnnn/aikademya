import assert from "node:assert/strict";
import { after, test } from "node:test";
import React from "react";
import { renderToStaticMarkup } from "react-dom/server";
import { MemoryRouter } from "react-router";
import { createServer } from "vite";

const server = await createServer({ server: { middlewareMode: true, hmr: false }, appType: "custom" });
after(() => server.close());
const { homeFor, loginDestination, navigationFor } = await server.ssrLoadModule("/src/features/auth/lib/roleAccess.js");
const { AuthContext } = await server.ssrLoadModule("/src/features/auth/context/AuthContext.js");
const { default: App } = await server.ssrLoadModule("/src/app/App.jsx");
const teacher = { userId: 1, email: "teacher@example.com", roles: ["Teacher"] };
const admin = { userId: 2, email: "administrator@example.com", roles: ["Administrator"] };
const both = { ...teacher, roles: ["Teacher", "Administrator"] };
const unknown = { ...teacher, roles: ["Unsupported"] };

function render(path, user, initialLoading = false) {
  return renderToStaticMarkup(React.createElement(MemoryRouter, { initialEntries: [path] },
    React.createElement(AuthContext.Provider, { value: { user, initialLoading } }, React.createElement(App))));
}

test("role defaults and navigation respect individual and combined assignments", () => {
  assert.equal(homeFor(teacher), "/dashboard");
  assert.equal(homeFor(admin), "/admin/dashboard");
  assert.equal(homeFor(both), "/admin/dashboard");
  assert.deepEqual(navigationFor(teacher).map(item => item.path), ["/dashboard", "/account", "/diagnostic", "/pathway", "/modules", "/certificates"]);
  assert.deepEqual(navigationFor(admin).map(item => item.path), ["/admin/dashboard", "/admin/content", "/account"]);
  assert.equal(navigationFor(both).length, 8);
  for (const roles of [[], null, ["Unsupported"], [null], [{ roleName: "Administrator" }], ["ROLE_ADMIN"], ["teacher"]]) {
    assert.equal(homeFor({ roles }), "/access-denied");
    assert.deepEqual(navigationFor({ roles }), []);
  }
});

test("login returns only to a permitted local route and otherwise uses the role default", () => {
  assert.equal(loginDestination(teacher, { pathname: "/diagnostic", search: "?assessment=2", hash: "#question" }), "/diagnostic?assessment=2#question");
  assert.equal(loginDestination(teacher, { pathname: "/admin/dashboard" }), "/dashboard");
  assert.equal(loginDestination(teacher, { pathname: "/admin/content" }), "/dashboard");
  assert.equal(loginDestination(admin, { pathname: "/admin/content" }), "/admin/content");
  assert.equal(loginDestination(admin, { pathname: "/diagnostic" }), "/admin/dashboard");
  assert.equal(loginDestination(both, { pathname: "/dashboard" }), "/dashboard");
  assert.equal(loginDestination(teacher, { pathname: "/modules/7", search: "?source=pathway", hash: "#details" }), "/modules/7?source=pathway#details");
  assert.equal(loginDestination(both, { pathname: "/modules/7" }), "/modules/7");
  assert.equal(loginDestination(admin, { pathname: "/modules/7" }), "/admin/dashboard");
  assert.equal(loginDestination(unknown, { pathname: "/modules/7" }), "/access-denied");
  for (const pathname of ["https://example.com", "//example.com", "/unimplemented", "/dashboard/../admin/dashboard", "/modules/7/../../admin/dashboard", "/modules/not-an-id"]) {
    assert.equal(loginDestination(teacher, { pathname }), "/dashboard");
  }
  assert.equal(loginDestination(unknown, { pathname: "/account" }), "/access-denied");
  assert.equal(loginDestination(admin, { pathname: "/account", search: "//example.com", hash: {} }), "/account");
});

test("direct routes render the permitted page and deny the opposite role", () => {
  assert.match(render("/dashboard", teacher), /Welcome, teacher@example.com/);
  assert.match(render("/admin/dashboard", admin), /Loading your school overview/);
  assert.match(render("/admin/content", admin), /Learning content management/);
  assert.match(render("/admin/dashboard", teacher), /Access denied/);
  assert.match(render("/admin/content", teacher), /Access denied/);
  assert.doesNotMatch(render("/admin/content", teacher), /Learning content management/);
  assert.doesNotMatch(render("/admin/dashboard", teacher), /Loading your school overview/);
  assert.match(render("/dashboard", admin), /Access denied/);
  assert.match(render("/diagnostic", admin), /Access denied/);
  assert.match(render("/pathway", admin), /Access denied/);
  assert.match(render("/pathway", teacher), /Your personalized learning pathway/);
  assert.match(render("/modules", admin), /Access denied/);
  assert.match(render("/modules/7", admin), /Access denied/);
  assert.match(render("/modules", teacher), /Module catalog/);
  assert.match(render("/modules/7", teacher), /Back to module catalog/);
  assert.doesNotMatch(render("/dashboard", admin), /Your learning journey/);
  assert.match(render("/dashboard", both), /Your learning journey/);
  assert.match(render("/admin/dashboard", both), /Loading your school overview/);
  assert.match(render("/admin/content", both), /Learning content management/);
});

test("navigation hides inaccessible links and missing roles cannot open account or learning pages", () => {
  const teacherHtml = render("/dashboard", teacher);
  assert.match(teacherHtml, /href="\/diagnostic"/);
  assert.match(teacherHtml, /href="\/pathway"/);
  assert.doesNotMatch(teacherHtml, /href="\/admin\/dashboard"/);
  assert.doesNotMatch(teacherHtml, /href="\/admin\/content"/);
  const adminHtml = render("/admin/dashboard", admin);
  assert.match(adminHtml, /href="\/admin\/content"/);
  assert.match(adminHtml, /href="\/account"/);
  assert.doesNotMatch(adminHtml, /href="\/diagnostic"/);
  assert.doesNotMatch(adminHtml, /href="\/pathway"/);
  for (const path of ["/dashboard", "/admin/dashboard", "/admin/content", "/account", "/diagnostic", "/pathway", "/modules", "/modules/7"]) {
    const html = render(path, unknown);
    assert.match(html, /Access denied/);
    assert.match(html, /Logout/);
    assert.doesNotMatch(html, /href="\/account"/);
  }
});

test("session checking never renders protected content and registration/recovery remain available", () => {
  for (const path of ["/dashboard", "/admin/dashboard", "/admin/content", "/account", "/diagnostic", "/modules", "/modules/7"]) {
    assert.match(render(path, admin, true), /Checking your session/);
    assert.equal(render(path, null), "");
  }
  assert.match(render("/register", null), /Create a teacher account/);
  assert.match(render("/register", null), /name="confirmation"/);
  for (const path of ["/forgot-password", "/reset-password"]) {
    assert.match(render(path, null), /This feature is under development/);
  }
});
