# DIAG-03 and PATH-01 results/recommendation contract proposal

- Status: **DIAG-03 result summary is implemented on its feature branch; PATH-01 frontend consumes the confirmed result and mapping contracts; rubric points and ADMIN-02 associations remain dependencies**
- DIAG-03 issue: https://github.com/EthannnJohnnn/aikademya/issues/23
- PATH-01 issue: https://github.com/EthannnJohnnn/aikademya/issues/41
- Owner: Christian Jake Alalim
- Scope: Record the confirmed score handling and recommendation rules, plus proposed response payloads. This document does not replace the approved questionnaire rubric and does not claim the APIs are implemented.

## Current repository constraints

- `QuestionChoice` stores a label and position, but no rubric points.
- `CompetencyScore` links a result and competency, but stores no numeric score or level.
- `DiagnosticResult` stores a `totalScore`, but the current CRUD request accepts it from the client and does not calculate competency results.
- Scenario responses are persisted with a selected choice, but there is no agreed scenario scoring rubric.
- `LearningPathway` links a user and diagnostic result; `PathwayModule` links a pathway and a module. Existing CRUD reads are not a safe current-teacher recommendation API and do not define the competency-to-module mapping.
- Existing teacher identity is available through the session/auth layer, but result and pathway ownership checks must be added to any new user-facing endpoints.

## Confirmed scoring behavior

1. Score only standard questions that have explicit point values from the approved questionnaire rubric. Never infer a score from choice order or choice label.
2. For each evaluated competency, calculate:

   `competencyScore = 100 × earned rubric points / maximum rubric points`

   Round to one decimal place. Use only standard questions assigned to that competency and having complete rubric data.
3. Confirmed competency levels:
   - `IMPROVEMENT`: below 60
   - `DEVELOPING`: 60 to below 80
   - `STRENGTH`: 80 and above
4. The overall score is the equal-weight average of evaluated competency percentages unless the approved rubric specifies otherwise.
5. Scenario responses remain recorded but are excluded from earned and maximum points until their scoring rubric is agreed. They are **not zero**.
6. Evaluation status: `COMPLETE` if every assessment question is evaluated; `PARTIAL` if some standard questions are scored while scenarios remain unevaluated; `NOT_EVALUATED` if no standard question can be scored. `overallScore` is `null` for `NOT_EVALUATED`; per-competency score and level are also null when that competency has no evaluated standard questions.

The approved requirements/questionnaire rubric supplies per-answer earned and maximum points. That rubric content and how its point assignments are represented in question data still need to be identified before implementation.

## Proposed DIAG-03 response

Candidate authenticated endpoint: `GET /api/diagnostic-results/{resultId}/summary`.

- The backend verifies the result belongs to the signed-in teacher through its assessment attempt.
- Do not accept a client-supplied teacher/user ID.
- Return `404` for a missing result or a result not visible to the current teacher, unless the auth owner specifies a different established policy.
- Preserve existing CRUD contracts; this is a proposed summary DTO rather than a change to the current `DiagnosticResult` entity response.

Example (all names and numeric values are illustrative):

```json
{
  "resultId": 17,
  "assessmentId": 3,
  "evaluationStatus": "PARTIAL",
  "overallScore": 72.5,
  "competencies": [
    {
      "competencyId": 5,
      "name": "Responsible AI use",
      "score": 55.0,
      "level": "IMPROVEMENT",
      "evaluatedStandardQuestionCount": 2,
      "unevaluatedScenarioResponseCount": 1
    },
    {
      "competencyId": 6,
      "name": "AI foundations",
      "score": 90.0,
      "level": "STRENGTH",
      "evaluatedStandardQuestionCount": 2,
      "unevaluatedScenarioResponseCount": 0
    }
  ]
}
```

## PATH-01 recommendation integration

The signed-in teacher opens `/recommended-modules/{resultId}` from their DIAG-03 results. PATH-01 first fetches `GET /api/diagnostic-results/{resultId}/summary`; DIAG-03 verifies that the result belongs to the signed-in teacher. The client does not send a user ID.

For each competency at `IMPROVEMENT` or `DEVELOPING` with a non-null score, PATH-01 calls Cayl's proposed ADMIN-02 mapping endpoint:

`GET /api/competencies/{competencyId}/modules`

The endpoint returns module records with `id`, `title`, `description`, and `displayOrder`. PATH-01 sorts eligible competencies by ascending score, sorts modules within a competency by `displayOrder`, then deduplicates using the actual module ID while preserving the lowest-score match. It excludes strengths and unevaluated competencies. Existing `/modules/{id}` navigation opens a selected module.

An API failure must render an error state, not the empty state. Results with no evaluated competencies should explain that recommendations are unavailable because no scoreable result exists. If evaluated improvement/developing areas have no mapped modules, show a distinct no-recommendations message.

### Confirmed competency-to-module mapping

These names are confirmed; storage must use persistent competency/module associations with actual database IDs, not hardcoded IDs. Cayl plans to provide the association through ADMIN-02.

| Competency | Recommended module |
| --- | --- |
| Prompt Construction | Effective Prompt Engineering for Teachers |
| AI Output Verification | Evaluating and Verifying AI-Generated Content |
| Ethical Use and Academic Integrity | Responsible and Ethical Use of AI |
| Privacy Awareness | Data Privacy and Security in AI |
| Curriculum Alignment | Integrating AI with Curriculum and Learning Objectives |

Example:

```json
{
  "sourceResultId": 17,
  "status": "AVAILABLE",
  "recommendations": [
    {
      "moduleId": 12,
      "title": "Responsible AI in Teaching",
      "description": "Review classroom practices for transparent and responsible AI use.",
      "competencyId": 5,
      "competencyName": "Responsible AI use",
      "competencyLevel": "IMPROVEMENT",
      "reason": "Supports an identified improvement area"
    }
  ]
}
```

## Remaining decisions and dependencies

- Provide the per-answer point assignments from the approved requirements/questionnaire rubric and agree how they are stored for standard questions.
- Cayl: implement and verify the persistent competency-to-module associations and `GET /api/competencies/{competencyId}/modules` in ADMIN-02.
- Populate actual approved rubric point values in standard-question content; the repository currently has none.
- The DIAG-03 result endpoint checks ownership; PATH-01 receives an explicit `resultId` and does not select a guessed "latest" attempt.

## Implementation boundary

The PATH-01 frontend route and client-side recommendation flow are implemented against the agreed DIAG-03 summary and ADMIN-02 mapping contracts. They are not yet verified against merged/live backend implementations: PATH-01's mapping integration remains dependent on ADMIN-02 delivering persistent associations and the endpoint, and result calculation needs approved rubric point values populated in question data. The DIAG-03 results page must link to `/recommended-modules/{resultId}` when the route is integrated. Until those dependencies land, do not claim the full feature is end-to-end integrated or mark the linked issues Done.
