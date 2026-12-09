import assert from "node:assert/strict";
import { after, test } from "node:test";
import { createServer } from "vite";
import React from "react";
import { renderToStaticMarkup } from "react-dom/server";

// Load application modules through Vite so import.meta.env and JSX use the
// same configuration as the application. Fixtures never enable app authentication.
const server = await createServer({ server: { middlewareMode: true }, appType: "custom" });
const originalFetch = globalThis.fetch;
after(async () => { globalThis.fetch = originalFetch; await server.close(); });
const { apiClient, ApiError, errorMessage } = await server.ssrLoadModule("/src/lib/apiClient.js");
const { emailError } = await server.ssrLoadModule("/src/lib/validation.js");
const { login, me, logout } = await server.ssrLoadModule("/src/features/auth/api/sessionApi.js");
const { getMe, updateMe, changePassword } = await server.ssrLoadModule("/src/features/account/api/accountApi.js");

test("API methods use credentialed requests and fresh CSRF tokens for auth and account mutations", async () => {
  const calls = [];
  globalThis.fetch = async (url, options) => {
    calls.push({ url, ...options });
    return new URL(url).pathname === "/api/auth/csrf"
      ? Response.json({ token: `csrf-${calls.length}`, headerName: "X-CSRF-TOKEN" })
      : new Response(null, { status: 204 });
  };
  await login({ email: "teacher@example.com", password: "test-only" });
  await me();
  await logout();
  await getMe();
  await updateMe({ email: "updated@example.com", userId: 99, roles: ["Administrator"] });
  await apiClient.delete("/example");
  assert.deepEqual(calls.map(({ url, method }) => [new URL(url).pathname, method]), [
    ["/api/auth/csrf", "GET"], ["/api/auth/login", "POST"], ["/api/auth/me", "GET"],
    ["/api/auth/csrf", "GET"], ["/api/auth/logout", "POST"],
    ["/api/account/me", "GET"], ["/api/auth/csrf", "GET"], ["/api/account/me", "PATCH"], ["/example", "DELETE"],
  ]);
  assert.ok(calls.every((call) => call.credentials === "include"));
  assert.deepEqual(JSON.parse(calls[7].body), { email: "updated@example.com" });
  assert.equal(calls[7].headers["X-CSRF-TOKEN"], "csrf-7");
  assert.equal(calls[1].headers["X-CSRF-TOKEN"], "csrf-1");
  assert.equal(calls[4].headers["X-CSRF-TOKEN"], "csrf-4");
});

test("API handles JSON, empty bodies, malformed responses, and network failures", async () => {
  globalThis.fetch = async () => new Response('{"userId":1}');
  assert.deepEqual(await me(), { userId: 1 });
  globalThis.fetch = async () => new Response(null, { status: 204 });
  assert.equal(await apiClient.post("/example"), null);
  globalThis.fetch = async () => new Response("<html>Not JSON</html>");
  await assert.rejects(me, (error) => error instanceof ApiError && error.code === "INVALID_RESPONSE");
  globalThis.fetch = async () => { throw new TypeError("connection refused"); };
  await assert.rejects(me, (error) => error.code === "NETWORK_ERROR" && /backend/.test(error.message));
  globalThis.fetch = async () => ({ ok: true, text: async () => { throw new TypeError("broken stream"); } });
  await assert.rejects(me, (error) => error.code === "NETWORK_ERROR");
});

test("HTTP failures remain failures and produce readable, non-sensitive errors", async () => {
  for (const status of [401, 403, 404, 429, 500]) {
    globalThis.fetch = async (url) => new URL(url).pathname === "/api/auth/csrf"
      ? Response.json({ token: "test-csrf", headerName: "X-CSRF-TOKEN" })
      : new Response("raw server secrets", { status });
    await assert.rejects(login.bind(null, {}), (error) => {
      assert.equal(error.status, status);
      const message = errorMessage(error, "login");
      assert.ok(message.length > 15);
      assert.ok(!message.includes("raw server secrets"));
      return true;
    });
  }
  assert.match(errorMessage(new ApiError("", { status: 401 }), "login"), /Invalid email or password/);
  assert.match(errorMessage(new ApiError("", { status: 404 }), "login"), /authentication endpoint is unavailable/);
  assert.match(errorMessage(new ApiError("", { status: 429 })), /Too many requests/);
});

test("missing CSRF token prevents sending credentials", async () => {
  const calls = [];
  globalThis.fetch = async (url) => { calls.push(url); return Response.json({}); };
  await assert.rejects(() => login({ email: "teacher@example.com", password: "test-only" }),
    (error) => error.code === "INVALID_RESPONSE");
  assert.deepEqual(calls.map(url => new URL(url).pathname), ["/api/auth/csrf"]);
});

test("account saves stop on missing CSRF and preserve conflict errors", async () => {
  const calls = [];
  globalThis.fetch = async (url) => { calls.push(new URL(url).pathname); return Response.json({}); };
  await assert.rejects(() => updateMe({ email: "updated@example.com" }),
    (error) => error.code === "INVALID_RESPONSE");
  assert.deepEqual(calls, ["/api/auth/csrf"]);
  globalThis.fetch = async (url) => new URL(url).pathname === "/api/auth/csrf"
    ? Response.json({ token: "test-csrf", headerName: "X-CSRF-TOKEN" })
    : new Response(null, { status: 409 });
  await assert.rejects(() => updateMe({ email: "taken@example.com" }), (error) => {
    assert.equal(error.status, 409);
    assert.match(errorMessage(error), /already in use/);
    return true;
  });
});

test("account update supports fullName and password change sends fresh CSRF token", async () => {
  const calls = [];
  globalThis.fetch = async (url, options) => {
    calls.push({ path: new URL(url).pathname, ...options });
    return new URL(url).pathname === "/api/auth/csrf"
      ? Response.json({ token: "csrf-pw", headerName: "X-CSRF-TOKEN" })
      : new Response(null, { status: 204 });
  };
  await updateMe({ email: "teacher@example.com", fullName: "Maria Santos" });
  await changePassword({ currentPassword: "old-password", newPassword: "new-password" });
  assert.deepEqual(JSON.parse(calls[1].body), { email: "teacher@example.com", fullName: "Maria Santos" });
  assert.equal(calls[3].path, "/api/account/me/password");
  assert.equal(calls[3].method, "PATCH");
  assert.equal(calls[3].headers["X-CSRF-TOKEN"], "csrf-pw");
  assert.deepEqual(JSON.parse(calls[3].body), { currentPassword: "old-password", newPassword: "new-password" });
});

test("aborted requests remain distinguishable from connection failures", async () => {
  globalThis.fetch = async () => { throw new DOMException("Aborted", "AbortError"); };
  await assert.rejects(me, (error) => error.name === "AbortError");
});

test("email validation handles required, malformed and trimmed valid input", () => {
  assert.match(emailError("  "), /required/);
  for (const value of ["teacher", "teacher@", "teacher@school", "a b@school.com"]) assert.match(emailError(value), /valid email/);
  assert.equal(emailError(" teacher@example.com "), "");
});

test("login renders labeled fields, masked password, toggle, and Cayl's links", async () => {
  const { MemoryRouter } = await import("react-router");
  const { AuthContext } = await server.ssrLoadModule("/src/features/auth/context/AuthContext.js");
  const { default: LoginPage } = await server.ssrLoadModule("/src/features/auth/pages/LoginPage.jsx");
  const html = renderToStaticMarkup(React.createElement(MemoryRouter, null,
    React.createElement(AuthContext.Provider, { value: { user: null, initialLoading: false, sessionError: "Authentication endpoint unavailable" } },
      React.createElement(LoginPage))));
  for (const expected of ['for="login-email"', 'for="login-password"', 'type="password"', 'aria-label="Show password"', 'href="/register"', 'href="/forgot-password"', 'role="alert"', "Authentication endpoint unavailable"]) {
    assert.ok(html.includes(expected), `Missing ${expected}`);
  }
});

test("registration validates the password, matching confirmation, and email", async () => {
  const { registrationErrors } = await server.ssrLoadModule("/src/features/auth/lib/registrationValidation.js");
  const valid = { email: " teacher@example.com ", password: "abcdefgh", confirmation: "abcdefgh" };
  assert.deepEqual(registrationErrors(valid), {});
  for (const fields of [
    { email: "abc" }, { email: "a".repeat(250) + "@school.edu" }, { password: "short" },
    { password: "        " }, { password: "é".repeat(37) }, { confirmation: "" }, { confirmation: "different" },
  ]) {
    assert.ok(registrationErrors({ ...valid, ...fields })[Object.keys(fields)[0]]);
  }
});

test("register sends only credentials with the session CSRF token and surfaces conflicts", async () => {
  const { register } = await server.ssrLoadModule("/src/features/auth/api/sessionApi.js");
  const paths = [];
  globalThis.fetch = async (url, options) => {
    const path = new URL(url).pathname;
    paths.push(path);
    if (path === "/api/auth/csrf") return Response.json({ token: "fixture", headerName: "X-CSRF-TOKEN" });
    assert.equal(options.method, "POST");
    assert.equal(options.credentials, "include");
    assert.equal(options.headers["X-CSRF-TOKEN"], "fixture");
    assert.deepEqual(JSON.parse(options.body), { email: "teacher@example.com", password: "test-only" });
    return new Response(null, { status: 409 });
  };
  await assert.rejects(() => register({ email: " teacher@example.com ", password: "test-only",
    confirmation: "test-only", roleId: 9 }), error => error.status === 409);
  assert.deepEqual(paths, ["/api/auth/csrf", "/api/auth/register"]);
});

test("the public register route renders the teacher form and login link", async () => {
  const { MemoryRouter } = await import("react-router");
  const { default: App } = await server.ssrLoadModule("/src/app/App.jsx");
  const html = renderToStaticMarkup(React.createElement(MemoryRouter, { initialEntries: ["/register"] },
    React.createElement(App)));
  for (const value of [
    'name="email"', 'name="password"', 'name="confirmation"', 'href="/login"',
    'aria-label="Show password"', 'aria-label="Show confirm password"', "Create account",
  ]) {
    assert.ok(html.includes(value), `Missing ${value}`);
  }
  const forgotHtml = renderToStaticMarkup(React.createElement(MemoryRouter, { initialEntries: ["/forgot-password"] },
    React.createElement(App)));
  assert.match(forgotHtml, /This feature is under development/);
  assert.match(forgotHtml, /href="\/login"[^>]*>Back to sign in/);
});

test("protected routes render no private content while checking or without a session", async () => {
  const { MemoryRouter } = await import("react-router");
  const { AuthContext } = await server.ssrLoadModule("/src/features/auth/context/AuthContext.js");
  const { default: ProtectedRoute } = await server.ssrLoadModule("/src/routes/ProtectedRoute.jsx");
  const render = (value) => renderToStaticMarkup(React.createElement(MemoryRouter, { initialEntries: ["/account"] },
    React.createElement(AuthContext.Provider, { value }, React.createElement(ProtectedRoute))));
  assert.match(render({ user: null, initialLoading: true }), /Checking your session/);
  assert.equal(render({ user: null, initialLoading: false }), "");
});
