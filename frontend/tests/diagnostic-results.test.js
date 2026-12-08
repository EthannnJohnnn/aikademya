import assert from "node:assert/strict";
import { after, test } from "node:test";
import React from "react";
import { renderToStaticMarkup } from "react-dom/server";
import { MemoryRouter } from "react-router";
import { createServer } from "vite";

const server = await createServer({ server: { middlewareMode: true, hmr: false }, appType: "custom" });
after(() => server.close());

const { default: DiagnosticResultContent } = await server.ssrLoadModule(
  "/src/features/diagnostic/components/DiagnosticResultContent.jsx",
);

test("results show score levels and scenario responses as unevaluated", () => {
  const html = renderToStaticMarkup(React.createElement(MemoryRouter, null,
    React.createElement(DiagnosticResultContent, { result: {
      resultId: 19,
      assessmentTitle: "AI Literacy",
      evaluationStatus: "PARTIAL",
      overallScore: 62.5,
      competencies: [{
        competencyId: 4,
        name: "Prompt Construction",
        score: 55,
        level: "IMPROVEMENT",
        evaluatedStandardQuestionCount: 2,
        unevaluatedScenarioResponseCount: 1,
        unevaluatedStandardQuestionCount: 0,
      }],
    } })));

  for (const expected of ["AI Literacy", "62.5%", "Prompt Construction", "55.0%", "IMPROVEMENT",
    "scenario response(s) recorded, not scored", 'href="/recommended-modules/19"', "View recommended modules", 'href="/modules"']) {
    assert.ok(html.includes(expected), `Missing ${expected}`);
  }
  assert.ok(html.includes("not counted as zero"));
});

test("unevaluated results show no score instead of a zero score", () => {
  const html = renderToStaticMarkup(React.createElement(MemoryRouter, null,
    React.createElement(DiagnosticResultContent, { result: {
      resultId: 20,
      assessmentTitle: "AI Literacy",
      evaluationStatus: "NOT_EVALUATED",
      overallScore: null,
      competencies: [{
        competencyId: 8,
        name: "Privacy Awareness",
        score: null,
        level: null,
        evaluatedStandardQuestionCount: 0,
        unevaluatedScenarioResponseCount: 1,
        unevaluatedStandardQuestionCount: 2,
      }],
    } })));

  assert.ok(html.includes("Overall score"));
  assert.ok(html.includes("Not evaluated"));
  assert.ok(html.includes("standard question(s) missing rubric points"));
  assert.ok(!html.includes("0.0%"));
});
