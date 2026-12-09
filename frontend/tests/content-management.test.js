import assert from "node:assert/strict";
import { after, test } from "node:test";
import React from "react";
import { renderToStaticMarkup } from "react-dom/server";
import { createServer } from "vite";

const server = await createServer({ server: { middlewareMode: true, hmr: false }, appType: "custom" });
after(() => server.close());

const validation = await server.ssrLoadModule("/src/features/content-admin/lib/contentValidation.js");
const api = await server.ssrLoadModule("/src/features/content-admin/api/contentAdminApi.js");
const { default: ContentManagementPage } = await server.ssrLoadModule(
  "/src/features/content-admin/pages/ContentManagementPage.jsx",
);
const { default: ModulesLessonsTab } = await server.ssrLoadModule(
  "/src/features/content-admin/components/ModulesLessonsTab.jsx",
);
const { default: ScenariosTab } = await server.ssrLoadModule(
  "/src/features/content-admin/components/ScenariosTab.jsx",
);
const { default: CompetencyMappingsTab } = await server.ssrLoadModule(
  "/src/features/content-admin/components/CompetencyMappingsTab.jsx",
);
const { default: DiagnosticsTab } = await server.ssrLoadModule(
  "/src/features/content-admin/components/DiagnosticsTab.jsx",
);
const { default: ConfirmDeleteDialog } = await server.ssrLoadModule(
  "/src/features/content-admin/components/ConfirmDeleteDialog.jsx",
);

function jsonResponse(body, status = 200) {
  return new Response(body === null ? "" : JSON.stringify(body), {
    status,
    headers: { "Content-Type": "application/json" },
  });
}

test("module and lesson validation enforce required fields, positive orders, and HTTPS-only image URLs", () => {
  const emptyMod = validation.validateModuleForm({ title: "   ", description: "" });
  assert.equal(emptyMod.valid, false);
  assert.match(emptyMod.errors.title, /required/i);

  const goodMod = validation.validateModuleForm({ title: "  Prompt Basics  ", description: "  Intro  " });
  assert.equal(goodMod.valid, true);
  assert.deepEqual(goodMod.payload, { title: "Prompt Basics", description: "Intro" });

  const badLesson = validation.validateLessonForm({
    moduleId: "",
    title: "   ",
    imageUrl: "http://insecure.example.org/img.png",
    lessonOrder: "0",
  });
  assert.equal(badLesson.valid, false);
  assert.ok(badLesson.errors.moduleId);
  assert.ok(badLesson.errors.title);
  assert.match(badLesson.errors.imageUrl, /HTTPS/i);
  assert.ok(badLesson.errors.lessonOrder);

  const credUrlLesson = validation.validateLessonForm({
    moduleId: 5,
    title: "Safe Lesson",
    imageUrl: "https://user:pass@example.org/pic.png",
  });
  assert.equal(credUrlLesson.valid, false);
  assert.match(credUrlLesson.errors.imageUrl, /HTTPS/i);

  const goodLesson = validation.validateLessonForm({
    moduleId: 5,
    title: "  Writing Effective Prompts  ",
    contentText: "  Structured guidance  ",
    imageUrl: "https://cdn.example.org/prompt.png",
    imageAlt: "Prompt diagram",
    lessonOrder: "2",
  });
  assert.equal(goodLesson.valid, true);
  assert.deepEqual(goodLesson.payload, {
    moduleId: 5,
    title: "Writing Effective Prompts",
    contentText: "Structured guidance",
    imageUrl: "https://cdn.example.org/prompt.png",
    imageAlt: "Prompt diagram",
    lessonOrder: 2,
  });

  const uploadedLesson = validation.validateLessonForm({
    moduleId: 5,
    title: "Uploaded Diagram Lesson",
    imageUrl: "/api/images/12",
  });
  assert.equal(uploadedLesson.valid, true);
  assert.equal(uploadedLesson.payload.imageUrl, "/api/images/12");

  assert.equal(validation.validateImageUploadFile({ type: "image/png", size: 1024 }), "");
  assert.match(validation.validateImageUploadFile({ type: "image/svg+xml", size: 100 }), /PNG, JPEG, WebP, and GIF/);
  assert.match(validation.validateImageUploadFile({ type: "image/png", size: 3 * 1024 * 1024 }), /2 MB/);
  assert.deepEqual(validation.moveItemInList(["a", "b", "c"], 1, -1), ["b", "a", "c"]);
  assert.equal(validation.moveItemInList(["a", "b"], 0, -1), null);
});

test("scenario, competency, and mapping validators enforce interactive option and ordering rules", () => {
  const singleOption = validation.validateScenarioForm({
    lessonId: 10,
    situation: "A student submits AI-generated work.",
    options: [{ label: "Only one", feedback: "Feedback", recommended: true, optionOrder: "1" }],
  });
  assert.equal(singleOption.valid, false);
  assert.match(singleOption.errors.options, /at least two/i);

  const noRecommended = validation.validateScenarioForm({
    lessonId: 10,
    situation: "A student submits AI-generated work.",
    options: [
      { label: "Option A", feedback: "Try again.", recommended: false, optionOrder: "1" },
      { label: "Option B", feedback: "Also needs work.", recommended: false, optionOrder: "2" },
    ],
  });
  assert.equal(noRecommended.valid, false);
  assert.match(noRecommended.errors.options, /recommended/i);

  const validScenario = validation.validateScenarioForm({
    lessonId: 10,
    title: "Citation check",
    situation: "AI drafted a worksheet with unverified citations.",
    prompt: "What should you do next?",
    scenarioOrder: "1",
    options: [
      { label: "Verify every citation first", feedback: "Best practice.", recommended: true, optionOrder: "1" },
      { label: "Distribute immediately", feedback: "Risky.", recommended: false, optionOrder: "2" },
    ],
  });
  assert.equal(validScenario.valid, true);
  assert.equal(validScenario.payload.options.length, 2);
  assert.equal(validScenario.payload.options[0].recommended, true);

  const emptyOptionsScenario = validation.validateScenarioForm({
    lessonId: 10,
    situation: "Plain scenario without choices.",
    options: [],
  });
  assert.equal(emptyOptionsScenario.valid, true);
  assert.equal(emptyOptionsScenario.payload.options, null);

  assert.equal(validation.validateCompetencyForm({ name: "   " }).valid, false);
  assert.equal(validation.validateCompetencyForm({ name: "Privacy Awareness" }).valid, true);
  assert.equal(validation.validateAssessmentForm({ title: "   " }).valid, false);
  assert.equal(validation.validateAssessmentForm({ title: "AI Literacy Baseline" }).valid, true);
  assert.equal(
    validation.validateDiagnosticQuestionForm({
      assessmentId: 1,
      competencyId: 2,
      questionType: "STANDARD",
      prompt: "How do you verify AI outputs?",
      choices: [
        { label: "Check sources", rubricPoints: "3" },
        { label: "Skip checking", rubricPoints: "0" },
      ],
    }).valid,
    true,
  );
  assert.equal(
    validation.validateDiagnosticQuestionForm({
      assessmentId: 1,
      competencyId: 2,
      questionType: "STANDARD",
      prompt: "Duplicate choices test",
      choices: [
        { label: "Same", rubricPoints: "1" },
        { label: "same", rubricPoints: "2" },
      ],
    }).valid,
    false,
  );
  assert.equal(validation.validateMappingForm({ competencyId: 1, moduleId: 2, displayOrder: "0" }).valid, false);
  assert.deepEqual(
    validation.validateMappingForm({ competencyId: "1", moduleId: "2", displayOrder: "3" }).payload,
    { competencyId: 1, moduleId: 2, displayOrder: 3 },
  );
});

test("contentAdminApi sends credentialed reads and fresh X-CSRF-TOKEN headers on writes", async () => {
  const originalFetch = globalThis.fetch;
  const calls = [];
  let tokenIndex = 0;

  globalThis.fetch = async (url, init = {}) => {
    calls.push({ url: String(url), method: init.method || "GET", init });
    if (String(url).endsWith("/api/auth/csrf")) {
      tokenIndex += 1;
      return jsonResponse({ token: `csrf-${tokenIndex}`, headerName: "X-CSRF-TOKEN" });
    }
    if (init.method === "DELETE") {
      return new Response(null, { status: 204 });
    }
    if (String(url).includes("/api/admin/content/modules") && (!init.method || init.method === "GET")) {
      return jsonResponse([{ id: 1, title: "Module A", description: "Desc", lessonCount: 2 }]);
    }
    if (String(url).includes("/api/admin/content/competencies/3/modules/1") && init.method === "PUT") {
      return jsonResponse({ id: 1, title: "Module A", description: "Desc", displayOrder: 1 });
    }
    return jsonResponse({ id: 99, title: "Saved" }, init.method === "POST" ? 201 : 200);
  };

  try {
    const modules = await api.listAdminModules();
    assert.equal(modules.length, 1);
    assert.equal(calls[0].init.credentials, "include");
    assert.match(calls[0].url, /\/api\/admin\/content\/modules$/);

    await api.createAdminModule({ title: "New Module", description: "Details" });
    const createCall = calls.find(c => c.method === "POST" && c.url.endsWith("/api/admin/content/modules"));
    assert.ok(createCall);
    assert.equal(createCall.init.credentials, "include");
    assert.equal(createCall.init.headers["X-CSRF-TOKEN"], "csrf-1");
    assert.deepEqual(JSON.parse(createCall.init.body), { title: "New Module", description: "Details" });

    await api.upsertCompetencyModule(3, 1, 1);
    const mapCall = calls.find(c => c.method === "PUT" && c.url.endsWith("/api/admin/content/competencies/3/modules/1"));
    assert.ok(mapCall);
    assert.equal(mapCall.init.headers["X-CSRF-TOKEN"], "csrf-2");
    assert.deepEqual(JSON.parse(mapCall.init.body), { displayOrder: 1 });

    await api.deleteAdminLesson(12);
    const deleteCall = calls.find(c => c.method === "DELETE" && c.url.endsWith("/api/admin/content/lessons/12"));
    assert.ok(deleteCall);
    assert.equal(deleteCall.init.headers["X-CSRF-TOKEN"], "csrf-3");
    assert.equal(deleteCall.init.body, undefined);

    await api.updateAdminCompetency(3, { name: "Updated Competency" });
    const renameCall = calls.find(c => c.method === "PUT" && c.url.endsWith("/api/admin/content/competencies/3"));
    assert.ok(renameCall);
    assert.equal(renameCall.init.headers["X-CSRF-TOKEN"], "csrf-4");

    await api.deleteAdminCompetency(3);
    const delCompCall = calls.find(c => c.method === "DELETE" && c.url.endsWith("/api/admin/content/competencies/3"));
    assert.ok(delCompCall);
    assert.equal(delCompCall.init.headers["X-CSRF-TOKEN"], "csrf-5");
  } finally {
    globalThis.fetch = originalFetch;
  }
});

test("contentAdminError maps authorization, validation, and conflict statuses cleanly", () => {
  assert.match(api.contentAdminError({ status: 401 }), /session has expired/i);
  assert.match(api.contentAdminError({ status: 403 }), /Administrator access is required/i);
  assert.match(api.contentAdminError({ status: 404 }), /could not be found/i);
  assert.match(api.contentAdminError({ status: 409 }, "delete-module"), /Delete its lessons first/i);
  assert.match(api.contentAdminError({ status: 409 }, "delete-lesson"), /interactive scenarios/i);
  assert.match(api.contentAdminError({ status: 409 }, "create-competency"), /already exists/i);
  assert.equal(
    api.contentAdminError({ code: "NETWORK_ERROR", message: "Offline" }),
    "Offline",
  );
});

test("ContentManagementPage, tabs, and native ConfirmDeleteDialog render accessible SSR markup", () => {
  const pageHtml = renderToStaticMarkup(React.createElement(ContentManagementPage));
  assert.match(pageHtml, /Learning content management/);
  assert.match(pageHtml, /role="tablist"/);
  assert.match(pageHtml, /Modules &amp; Lessons/);
  assert.match(pageHtml, /Interactive Scenarios/);
  assert.match(pageHtml, /Competency Mappings/);
  assert.match(pageHtml, /Diagnostics/);
  assert.match(pageHtml, /Loading learning content/);

  const diagnosticsTabHtml = renderToStaticMarkup(React.createElement(DiagnosticsTab, {
    onFeedback: () => {},
  }));
  assert.match(diagnosticsTabHtml, /Diagnostic assessments/);
  assert.match(diagnosticsTabHtml, /Create diagnostic/);

  const modulesTabHtml = renderToStaticMarkup(React.createElement(ModulesLessonsTab, {
    modules: [{ id: 1, title: "Prompt Engineering", description: "Structured prompts", lessonCount: 3 }],
    onModulesChanged: () => {},
    onFeedback: () => {},
  }));
  assert.match(modulesTabHtml, /Prompt Engineering/);
  assert.match(modulesTabHtml, /3 lessons/);
  assert.match(modulesTabHtml, /Search modules/);
  assert.match(modulesTabHtml, /Create learning module/);
  assert.match(modulesTabHtml, /<dialog/);

  const scenariosTabHtml = renderToStaticMarkup(React.createElement(ScenariosTab, {
    modules: [{ id: 1, title: "Prompt Engineering", description: "", lessonCount: 1 }],
    onFeedback: () => {},
  }));
  assert.match(scenariosTabHtml, /Interactive classroom scenarios/);
  assert.match(scenariosTabHtml, /Prompt Engineering/);

  const mappingsTabHtml = renderToStaticMarkup(React.createElement(CompetencyMappingsTab, {
    modules: [{ id: 1, title: "Prompt Engineering", description: "", lessonCount: 1 }],
    onFeedback: () => {},
  }));
  assert.match(mappingsTabHtml, /Diagnostic competencies/);
  assert.match(mappingsTabHtml, /Add competency/);

  const dialogHtml = renderToStaticMarkup(React.createElement(ConfirmDeleteDialog, {
    open: false,
    title: "Delete “Prompt Engineering”?",
    description: "This removes the module.",
    confirmLabel: "Delete module",
    onCancel: () => {},
    onConfirm: () => {},
  }));
  assert.match(dialogHtml, /<dialog[^>]*aria-labelledby=/);
  assert.match(dialogHtml, /Delete “Prompt Engineering”\?/);
  assert.match(dialogHtml, />Cancel</);
  assert.match(dialogHtml, />Delete module</);
  assert.doesNotMatch(dialogHtml, /role="dialog"/);
  assert.doesNotMatch(dialogHtml, /aria-modal=/);
  assert.doesNotMatch(dialogHtml, /<dialog[^>]*\sopen(?=[\s>])/);
});
