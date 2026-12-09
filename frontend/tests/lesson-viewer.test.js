import assert from "node:assert/strict";
import { after, test } from "node:test";
import React from "react";
import { renderToStaticMarkup } from "react-dom/server";
import { createServer } from "vite";

const server = await createServer({ server: { middlewareMode: true, hmr: false }, appType: "custom" });
after(() => server.close());
const { default: LessonViewer, LessonReader } = await server.ssrLoadModule("/src/features/modules/components/LessonViewer.jsx");
const { initialLessonIndex } = await server.ssrLoadModule("/src/features/modules/lib/lessonViewer.js");
const { getLessons, completeLesson, lessonError } = await server.ssrLoadModule("/src/features/modules/api/lessonApi.js");
const lessons = [
  { id: 7, title: "Check sources", contentText: "Read <example>.", imageUrl: "https://example.test/figure.png",
    imageAlt: "Two sources", completed: false },
  { id: 9, title: "Reflect", contentText: "Compare sources.", completed: true },
];
const render = props => renderToStaticMarkup(React.createElement(LessonReader, { lessons, index: 0, ...props }));

test("reader renders authored text safely, an accessible image and boundary controls", () => {
  const first = render({});
  assert.match(first, /Check sources/);
  assert.match(first, /Read &lt;example&gt;\./);
  assert.match(first, /<img[^>]+alt="Two sources"/);
  assert.match(first, /Lesson 1 of 2/);
  assert.match(first, /<button[^>]*disabled[^>]*>Previous lesson/);
  assert.doesNotMatch(first, /<button[^>]*disabled[^>]*>Next lesson/);
  const last = render({ index: 1 });
  assert.match(last, /<button[^>]*disabled[^>]*>Next lesson/);
  assert.match(last, /<button[^>]*disabled[^>]*>Completed/);
  assert.match(render({ saveError: "Try again." }), /role="alert">Try again\./);
});

test("reader shows lesson outline, completion progress, status pills and all-complete banner", () => {
  const first = render({});
  assert.match(first, /aria-label="Lesson outline"/);
  assert.match(first, /aria-current="step"[^>]*>.*Check sources/);
  assert.match(first, /1 of 2 completed \(50%\)/);
  assert.match(first, /<progress[^>]+value="1"[^>]+max="2"/);
  assert.match(first, /1 min read/);
  assert.doesNotMatch(first, /All lessons in this module are marked complete/);

  const allDone = render({ lessons: lessons.map(item => ({ ...item, completed: true })), index: 1 });
  assert.match(allDone, /2 of 2 completed \(100%\)/);
  assert.match(allDone, /All lessons in this module are marked complete\./);
  assert.match(allDone, /href="\/certificates"[^>]*>View certificates/);
  assert.match(allDone, /href="\/dashboard"[^>]*>Teacher dashboard/);
  assert.match(allDone, /href="\/modules"[^>]*>Browse more modules/);
  assert.match(allDone, /pass each interactive scenario with the recommended choice/);
  assert.match(allDone, /Saved to your lesson progress\./);
  assert.doesNotMatch(allDone, /Resume:/);
});

test("reader formats markdown-lite headings, lists and inline styles safely and supports uploaded images", () => {
  const formatted = render({
    lessons: [{
      id: 42,
      title: "Structured Lesson",
      contentText: "# Key Principle\nUse **clear prompts** with *context* and `examples`.\n- Verify <sources>\n- Protect privacy",
      imageUrl: "/api/images/15",
      imageAlt: "Uploaded diagram",
      completed: false,
    }],
    index: 0,
    scenarioSummary: { total: 1, attempted: 0, recommended: 0 },
  });
  assert.match(formatted, /<h4[^>]*>Key Principle<\/h4>/);
  assert.match(formatted, /<strong>clear prompts<\/strong>/);
  assert.match(formatted, /<em>context<\/em>/);
  assert.match(formatted, /<code[^>]*>examples<\/code>/);
  assert.match(formatted, /<li>Verify &lt;sources&gt;<\/li>/);
  assert.match(formatted, /<img[^>]+src="http:\/\/localhost:8080\/api\/images\/15"/);
  assert.match(formatted, /Complete the practice scenario above with the recommended choice/);
  assert.match(formatted, /disabled=""[^>]*>Mark as Complete/);

  const wrongChoice = render({
    lessons: [{ id: 42, title: "Structured Lesson", contentText: "Read.", completed: false }],
    index: 0,
    scenarioSummary: { total: 1, attempted: 1, recommended: 0 },
  });
  assert.match(wrongChoice, /Select the recommended practice choice above to unlock completion/);
  assert.match(wrongChoice, /disabled=""[^>]*>Mark as Complete/);

  const passedChoice = render({
    lessons: [{ id: 42, title: "Structured Lesson", contentText: "Read.", completed: false }],
    index: 0,
    scenarioSummary: { total: 1, attempted: 1, recommended: 1 },
  });
  assert.doesNotMatch(passedChoice, /disabled=""[^>]*>Mark as Complete/);
});

test("reader defaults to first incomplete lesson, shows resume shortcut and adjacent lesson titles", () => {
  const ordered = [
    { id: 10, title: "Intro", contentText: "Start here.", completed: true },
    { id: 11, title: "Practice", contentText: "Try an example.", completed: false },
    { id: 12, title: "Wrap up", contentText: "Summary.", completed: false },
  ];
  assert.equal(initialLessonIndex(ordered, null), 1);
  assert.equal(initialLessonIndex(ordered, 10), 0);
  assert.equal(initialLessonIndex(ordered, 999), 1);
  assert.equal(initialLessonIndex(ordered.map(item => ({ ...item, completed: true })), null), 0);

  const onIntro = render({ lessons: ordered, index: 0 });
  assert.match(onIntro, /Resume: Practice/);
  assert.match(onIntro, /Next lesson<span class="sr-only">: <\/span><span class="lesson-nav-title">Practice<\/span>/);

  const onPractice = render({ lessons: ordered, index: 1 });
  assert.doesNotMatch(onPractice, /Resume:/);
  assert.match(onPractice, /Previous lesson<span class="sr-only">: <\/span><span class="lesson-nav-title">Intro<\/span>/);
  assert.match(onPractice, /Next lesson<span class="sr-only">: <\/span><span class="lesson-nav-title">Wrap up<\/span>/);
});

test("loading, empty, malformed and legacy title-only lessons have distinct states", () => {
  assert.match(renderToStaticMarkup(React.createElement(LessonViewer, { moduleId: 2 })), /Loading lessons/);
  assert.match(render({ lessons: [] }), /No lessons are available/);
  assert.match(render({ lessons: [null, lessons[1]] }), /This lesson is unavailable/);
  const legacy = render({ lessons: [{ id: 1, title: "Draft", imageUrl: "http://example.test", completed: false }] });
  assert.match(legacy, /Learning content is unavailable/);
  assert.match(legacy, /disabled=""[^>]*>Mark as Complete/);
  assert.doesNotMatch(legacy, /<img/);
});

test("module reads and completion use session credentials and a fresh CSRF header", async t => {
  const calls = [];
  t.mock.method(globalThis, "fetch", async (url, options) => {
    calls.push([new URL(url).pathname, options]);
    if (options.method === "PUT") return new Response(null, { status: 204 });
    if (url.endsWith("/csrf")) return Response.json({ headerName: "X-CSRF-TOKEN", token: "fixture" });
    return Response.json(lessons);
  });
  assert.deepEqual(await getLessons(5), lessons);
  await completeLesson(5, 7);
  assert.deepEqual(calls.map(([path]) => path), ["/api/modules/5/lessons", "/api/auth/csrf",
    "/api/modules/5/lessons/7/completion"]);
  assert.ok(calls.every(([, options]) => options.credentials === "include"));
  assert.equal(calls[2][1].headers["X-CSRF-TOKEN"], "fixture");
  assert.equal(calls[2][1].body, undefined);
});

test("malformed reads and failed writes remain errors", async t => {
  const fetch = t.mock.method(globalThis, "fetch", async () => Response.json({}));
  await assert.rejects(getLessons(5), { code: "INVALID_RESPONSE" });
  await assert.rejects(completeLesson(5, 7), { code: "INVALID_RESPONSE" });
  assert.equal(fetch.mock.callCount(), 2);
  fetch.mock.mockImplementation(async url => url.endsWith("/csrf")
    ? Response.json({ headerName: "X-CSRF-TOKEN", token: "fixture" })
    : new Response(null, { status: 403 }));
  await assert.rejects(completeLesson(5, 7), { status: 403 });
  assert.match(lessonError({ status: 401 }), /session has expired/);
  assert.match(lessonError({ status: 404 }), /no longer available/);
  assert.match(lessonError({ status: 500 }, true), /save completion/);
});
