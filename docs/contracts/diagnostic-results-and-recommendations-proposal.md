# DIAG-03 and PATH-01 results/recommendation contract proposal

- Status: **DIAG-03 and ADMIN-02 APIs are on main after PRs #43 and #49; PATH-01 consumes both contracts; mapping data and approved rubric values still need population/verification**
- DIAG-03 issue: https://github.com/EthannnJohnnn/aikademya/issues/23
- PATH-01 issue: https://github.com/EthannnJohnnn/aikademya/issues/41
- Owner: Christian Jake Alalim
- Scope: Record the confirmed scoring and recommendation rules, payload examples, and integration status. This supplements the canonical DIAG-03 contract and does not replace the approved questionnaire rubric; examples are illustrative.

## Current implementation status

DIAG-03 evaluation and the authenticated summary endpoint are merged to `main` in PR #43. The canonical API, scoring, authorization, and migration details are recorded in [`diagnostic-results.md`](./diagnostic-results.md). ADMIN-02 and the authenticated competency-module mapping endpoint are merged to `main` in PR #49; the contract is documented in [`admin-02-contract.md`](../admin-02-contract.md). The PATH-01 frontend consumes both endpoints. No default five-pair mapping data is seeded in the repository, so populate the mappings through `/admin/content` in a development database before live verification. Approved rubric points also still need to be populated in questionnaire content.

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

## DIAG-03 response

Authenticated endpoint: `GET /api/diagnostic-results/{resultId}/summary`.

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

For each competency at `IMPROVEMENT` or `DEVELOPING` with a non-null score, PATH-01 calls the ADMIN-02 mapping endpoint:

`GET /api/competencies/{competencyId}/modules`

The endpoint returns module records with `id`, `title`, `description`, and `displayOrder`. PATH-01 sorts eligible competencies by ascending score, sorts modules within a competency by `displayOrder`, then deduplicates using the actual module ID while preserving the lowest-score match. It excludes strengths and unevaluated competencies. Existing `/modules/{id}` navigation opens a selected module.

An API failure must render an error state, not the empty state. Results with no evaluated competencies should explain that recommendations are unavailable because no scoreable result exists. If evaluated improvement/developing areas have no mapped modules, show a distinct no-recommendations message.

### Confirmed competency-to-module mapping

These names are confirmed; storage must use persistent competency/module associations with actual database IDs, not hardcoded IDs. PR #49 provides the admin UI and persistent associations; populate the five pairs in the development database before testing recommendation results.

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
- Populate and verify the five actual competency-to-module associations using `/admin/content` in a development database; coordinate with Cayl if the records or admin access are unavailable.
- Populate actual approved rubric point values in standard-question content; the repository currently has none.
- The DIAG-03 result endpoint checks ownership; PATH-01 receives an explicit `resultId` and does not select a guessed "latest" attempt.

## Implementation boundary

The PATH-01 frontend route and client-side recommendation flow consume the DIAG-03 summary and ADMIN-02 mapping APIs now on `main`; the DIAG-03 results page links to `/recommended-modules/{resultId}`. ADMIN-02 mappings can be created through `/admin/content`; no default mapping data is seeded in the repository. The mapping endpoint is covered by H2 integration tests and PATH-01 client behavior by mocked frontend tests. The authenticated browser flow with actual mapping records and rubric-scored results remains unverified. Keep PATH-01 open until its agreed acceptance criteria are verified.
