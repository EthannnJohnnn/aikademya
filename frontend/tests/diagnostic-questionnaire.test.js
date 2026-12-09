import assert from "node:assert/strict";
import { after, test } from "node:test";
import { createServer } from "vite";
import React from "react";
import { renderToStaticMarkup } from "react-dom/server";

const server = await createServer({ server: { middlewareMode: true }, appType: "custom" });
const originalFetch = globalThis.fetch;
after(async () => { globalThis.fetch = originalFetch; await server.close(); });

const { answeredCount, isComplete, progressPercent, responsePayload } = await server.ssrLoadModule("/src/features/diagnostic/lib/questionnaireState.js");
const { getAssessments, getMyDiagnosticResults, getQuestions, createAttempt, submitResponses, createDiagnosticResult, getDiagnosticResultSummary } = await server.ssrLoadModule("/src/features/diagnostic/api/diagnosticApi.js");

test("questionnaire state tracks completion, progress, and response ordering", () => {
  const questions = [{ questionId: 8 }, { questionId: 3 }];
  const answers = { 8: 22 };
  assert.equal(answeredCount(answers), 1);
  assert.equal(progressPercent(questions, answers), 50);
  assert.equal(isComplete(questions, answers), false);
  assert.deepEqual(responsePayload(questions, { ...answers, 3: 9 }), [
    { questionId: 8, choiceId: 22 }, { questionId: 3, choiceId: 9 },
  ]);
  assert.equal(isComplete(questions, { ...answers, 3: 9 }), true);
  assert.equal(progressPercent([], {}), 0);
});

test("question card renders a labeled question and selectable choices", async () => {
  const { default: QuestionCard } = await server.ssrLoadModule("/src/features/diagnostic/components/QuestionCard.jsx");
  const html = renderToStaticMarkup(React.createElement(QuestionCard, {
    question: { questionId: 12, prompt: "How will you respond?", choices: [
      { choiceId: 31, label: "Offer support" }, { choiceId: 32, label: "Move on" },
    ] },
    selectedChoiceId: 31,
    onChoiceSelect: () => {},
  }));
  for (const expected of ["How will you respond?", "Offer support", "Move on", 'type="radio"', 'checked=""']) {
    assert.ok(html.includes(expected), `Missing ${expected}`);
  }
});

test("scenario question card presents the situation and response choices", async () => {
  const { default: ScenarioQuestionCard } = await server.ssrLoadModule("/src/features/diagnostic/components/ScenarioQuestionCard.jsx");
  const html = renderToStaticMarkup(React.createElement(ScenarioQuestionCard, {
    question: { questionId: 14, prompt: "A student used an AI tool to draft an assignment.", choices: [
      { choiceId: 41, label: "Discuss responsible use and revise together" },
      { choiceId: 42, label: "Accept the draft without review" },
    ] },
    selectedChoiceId: 41,
    onChoiceSelect: () => {},
  }));
  for (const expected of ["Scenario question", "Situation", "A student used an AI tool", "Choose your preferred response", "Discuss responsible use", "Accept the draft", 'checked=""']) {
    assert.ok(html.includes(expected), `Missing ${expected}`);
  }
});

test("assessment question renderer selects the scenario card from the API question type", async () => {
  const { default: AssessmentQuestion } = await server.ssrLoadModule("/src/features/diagnostic/components/AssessmentQuestion.jsx");
  const html = renderToStaticMarkup(React.createElement(AssessmentQuestion, {
    question: { questionId: 15, questionType: "SCENARIO", prompt: "A teacher is reviewing AI-generated work.", choices: [
      { choiceId: 43, label: "Review it with the student" }, { choiceId: 44, label: "Ignore the source" },
    ] },
    selectedChoiceId: 44,
    onChoiceSelect: () => {},
  }));
  assert.ok(html.includes("Scenario question"));
  assert.ok(html.includes("A teacher is reviewing AI-generated work."));
  assert.ok(html.includes("Ignore the source"));
  assert.ok(html.includes('checked=""'));
});

test("diagnostic API calls use the agreed assessment and submission contracts", async () => {
  const calls = [];
  globalThis.fetch = async (url, options) => {
    calls.push({ url: new URL(url).pathname, ...options });
    if (new URL(url).pathname === "/api/auth/csrf") {
      return new Response('{"token":"test-token","headerName":"X-CSRF-TOKEN"}', { status: 200 });
    }
    return new Response('{"ok":true}', { status: 200 });
  };
  await getAssessments();
  await getMyDiagnosticResults();
  await getQuestions(4);
  await createAttempt({ userId: 7, assessmentId: 4 });
  await submitResponses(15, [{ questionId: 12, choiceId: 31 }]);
  await createDiagnosticResult(15);
  await getDiagnosticResultSummary(17);
  assert.deepEqual(calls.map(({ url, method }) => [url, method]), [
    ["/api/assessments", "GET"],
    ["/api/diagnostic-results/mine", "GET"],
    ["/api/assessments/4/questions", "GET"],
    ["/api/assessment-attempts", "POST"],
    ["/api/assessment-attempts/15/responses", "POST"],
    ["/api/auth/csrf", "GET"],
    ["/api/assessment-attempts/15/diagnostic-result", "POST"],
    ["/api/diagnostic-results/17/summary", "GET"],
  ]);
  assert.deepEqual(JSON.parse(calls[3].body), { userId: 7, assessmentId: 4 });
  assert.deepEqual(JSON.parse(calls[4].body), { responses: [{ questionId: 12, choiceId: 31 }] });
  assert.ok(calls.every((call) => call.credentials === "include"));
  assert.equal(calls[6].headers["X-CSRF-TOKEN"], "test-token");
});
