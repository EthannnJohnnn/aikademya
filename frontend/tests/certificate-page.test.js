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
const { CertificateResults } = await server.ssrLoadModule("/src/features/certificates/pages/CertificatePage.jsx");
const { issueCertificate, getCertificatePdf, certificateError } = await server.ssrLoadModule("/src/features/certificates/api/certificateApi.js");
const originalFetch = globalThis.fetch;
after(() => { globalThis.fetch = originalFetch; });
const teacher = { userId: 1, email: "teacher@example.com", roles: ["Teacher"] };
function render(user, initialLoading = false) {
  return renderToStaticMarkup(React.createElement(MemoryRouter, { initialEntries: ["/certificates"] },
    React.createElement(AuthContext.Provider, { value: { user, initialLoading } }, React.createElement(App))));
}

test("certificate page waits for server eligibility and discloses self-reported completion", () => {
  const html = render(teacher);
  assert.match(html, /Checking your certificates and recorded progress/);
  assert.match(html, /self-reported progress/);
  assert.doesNotMatch(html, /Download PDF|Issue certificate|ISSUED CERTIFICATE/);
  assert.match(html, /href="\/dashboard"[^>]*>Back to teacher dashboard/);
  assert.match(html, /href="\/modules"[^>]*>Browse learning modules/);
});

test("certificate route waits for authentication and denies non-teacher roles", () => {
  assert.equal(render(null), "");
  assert.match(render(null, true), /Checking your session/);
  for (const roles of [["Administrator"], [], ["Unsupported"]]) {
    const html = render({ ...teacher, roles });
    assert.match(html, /Access denied/);
    assert.doesNotMatch(html, /Checking your certificates and recorded progress|href="\/certificates"/);
  }
  assert.match(render({ ...teacher, roles: ["Teacher", "Administrator"] }), /Checking your certificates and recorded progress/);
});

function results(state) {
  return renderToStaticMarkup(React.createElement(MemoryRouter, null,
    React.createElement(CertificateResults, { state, retry: () => {} })));
}
test("empty, failure, eligible, ineligible and issued views keep truthful actions", () => {
  assert.match(results({ items: [] }), /No tracked modules yet/);
  assert.match(results({ error: "Connection unavailable" }), /Connection unavailable.*Try again/);
  const pending = results({ items: [{ moduleId: 1, moduleTitle: "Module", eligible: false, reason: "Complete the AI Literacy Diagnostic and finish 1 remaining lesson to unlock this certificate." }] });
  assert.match(pending, /Complete the AI Literacy Diagnostic/);
  assert.match(pending, /href="\/modules\/1"[^>]*>Continue module/);
  assert.match(pending, /href="\/diagnostic"[^>]*>Take diagnostic/);
  assert.doesNotMatch(pending, /Issue certificate|Download PDF/);
  const eligible = results({ items: [{ moduleId: 1, moduleTitle: "Module", eligible: true, reason: "Completed" }] });
  assert.match(eligible, /required="" maxLength="120"/); assert.match(eligible, /saved permanently/);
  const awarded = results({ items: [{ moduleId: 1, certificate: {
    certificateId: 7, recipientName: "María Peña", trainingTitle: "Saved module title", issuedAt: "2026-12-07T23:59:59Z", verificationCode: "saved-code",
  } }] });
  for (const text of ["María Peña", "Saved module title", "2026-12-07", "saved-code", "Download PDF"]) assert.ok(awarded.includes(text));
  assert.doesNotMatch(awarded, /Issue certificate|Full recipient name/);
});

test("issuance sends only the name using a fresh CSRF header and session cookie", async () => {
  const calls = [];
  globalThis.fetch = async (url, options) => {
    calls.push({ url, ...options });
    return new URL(url).pathname === "/api/auth/csrf"
      ? Response.json({ token: "test-token", headerName: "X-CSRF-TOKEN" })
      : Response.json({ certificateId: 7 });
  };
  assert.deepEqual(await issueCertificate(3, "Sample Teacher"), { certificateId: 7 });
  assert.equal(calls[1].url.endsWith("/api/my-certificates/modules/3"), true);
  assert.equal(calls[1].headers["X-CSRF-TOKEN"], "test-token");
  assert.equal(calls[1].credentials, "include");
  assert.deepEqual(JSON.parse(calls[1].body), { recipientName: "Sample Teacher" });
  globalThis.fetch = async () => Response.json({ token: "wrong", headerName: "Other" });
  await assert.rejects(() => issueCertificate(3, "Sample"), error => error.code === "INVALID_RESPONSE");
});

test("PDF download accepts authenticated PDFs but rejects errors and non-PDF responses", async () => {
  globalThis.fetch = async (url, options) => {
    assert.ok(url.endsWith("/api/my-certificates/7/pdf"));
    assert.equal(options.credentials, "include"); assert.equal(options.headers.Accept, "application/pdf");
    return new Response("%PDF-test", { headers: { "Content-Type": "application/pdf" } });
  };
  assert.equal(await (await getCertificatePdf(7)).text(), "%PDF-test");
  globalThis.fetch = async () => new Response("<html>login</html>", { headers: { "Content-Type": "text/html" } });
  await assert.rejects(() => getCertificatePdf(7), error => error.code === "INVALID_RESPONSE");
  for (const status of [401, 403, 404, 409, 500]) {
    globalThis.fetch = async () => new Response("private server details", { status });
    await assert.rejects(() => getCertificatePdf(7), error => {
      assert.equal(error.status, status); assert.ok(!certificateError(error).includes("private server details")); return true;
    });
  }
});

test("certificate navigation and login return stay limited to teachers", () => {
  assert.ok(navigationFor(teacher).some(item => item.path === "/certificates"));
  assert.equal(loginDestination(teacher, { pathname: "/certificates" }), "/certificates");
  assert.equal(loginDestination({ ...teacher, roles: ["Administrator"] }, { pathname: "/certificates" }), "/admin/dashboard");
});
