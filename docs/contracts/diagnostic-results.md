# DIAG-03 diagnostic results contract

- Status: **Scoring rules confirmed; rubric point assignments and competency-module associations are dependencies**
- GitHub issue: https://github.com/EthannnJohnnn/aikademya/issues/23
- Related PATH-01 issue: https://github.com/EthannnJohnnn/aikademya/issues/41
- Owner: Christian Jake Alalim

## Scoring rules

- Only standard questions with rubric points assigned to every answer choice are evaluated. Point values must come from the approved questionnaire rubric; choice order and wording are not scoring rules.
- For each competency, calculate `100 × earned points / maximum possible points`, rounded to one decimal place. For each evaluated question, maximum points are the highest rubric point value among its choices.
- Competency levels: `IMPROVEMENT` below 60; `DEVELOPING` from 60 to below 80; `STRENGTH` at 80 and above.
- Overall score is the equal-weight average of evaluated competency percentages unless the approved rubric specifies otherwise.
- Scenario responses are retained and counted as unevaluated. They contribute neither earned nor maximum points and are never treated as zero.
- Evaluation status is `COMPLETE` when every question is evaluated, `PARTIAL` when some questions are unevaluated, and `NOT_EVALUATED` when there are no scored standard questions. Scores and levels are null when they cannot be evaluated.

## Rubric-point input

The existing `POST /api/questions` and `PUT /api/questions/{id}` contracts accept the optional `choicePoints` array aligned by position with `choices`:

```json
{
  "assessmentId": 3,
  "competencyId": 5,
  "questionType": "STANDARD",
  "prompt": "Which action best supports the learner?",
  "choices": ["Offer a guided example", "Move to a new topic"],
  "choicePoints": [5, 0]
}
```

When present, `choicePoints` must contain one non-negative value for every choice. The values are not included in teacher-facing question responses. Omitted or incomplete rubric values leave a standard question unevaluated. Scenario question responses remain unevaluated regardless of any points present.

The repository contains no point assignments from the approved rubric yet. Therefore existing questions without `choicePoints` return `NOT_EVALUATED` rather than an invented score.

Schema additions are nullable for existing questionnaire/result data. Startup migration preserves legacy totals while allowing new `NOT_EVALUATED` results to store a null total. H2 upgrade behavior is covered by an isolated test; the MySQL DDL branch still requires verification against the deployment database before production rollout.

## Generate and read results

### Generate from a completed attempt

- Method and path: `POST /api/assessment-attempts/{attemptId}/diagnostic-result`
- Authentication: requires the teacher's session. The service verifies the attempt belongs to the signed-in teacher; the client does not supply a user ID.
- Authorization: a current database-assigned `Teacher` role is required in addition to ownership.
- CSRF: required; obtain the session token from `GET /api/auth/csrf` and send it in `X-CSRF-TOKEN`.
- Behavior: requires a complete persisted response set. Saves the overall result and per-competency values transactionally. Evaluation locks the attempt while checking/creating its result so simultaneous retries return the same persisted result.
- Responses: `200` with the summary; `401` unauthenticated; `404` missing or not-owned attempt; `409` incomplete or inconsistent submission, or a legacy result with no rubric evaluation.

### Read an owned result

- Method and path: `GET /api/diagnostic-results/{resultId}/summary`
- Authentication/authorization: requires a session and verifies that the result's attempt belongs to the signed-in teacher. Missing and not-owned results both return `404`.
- A current database-assigned `Teacher` role is required.
- Response: `200` with the result summary; `401` unauthenticated; `409` for a legacy manually created result that has not been evaluated by the approved rubric.

## Legacy result CRUD routes

The old unscoped result list/read/create/update/delete routes are disabled with `410 Gone`. Teachers must use the authenticated summary endpoint for their own result. Result creation is performed only by the attempt evaluation endpoint, not by client-supplied totals.

Example summary (illustrative values):

```json
{
  "resultId": 17,
  "assessmentId": 3,
  "assessmentTitle": "AI Literacy",
  "evaluationStatus": "PARTIAL",
  "overallScore": 62.5,
  "competencies": [
    {
      "competencyId": 5,
      "name": "Prompt Construction",
      "score": 55.0,
      "level": "IMPROVEMENT",
      "evaluatedStandardQuestionCount": 2,
      "unevaluatedScenarioResponseCount": 1,
      "unevaluatedStandardQuestionCount": 0
    }
  ]
}
```

If no standard questions have rubric points, `evaluationStatus` is `NOT_EVALUATED` and `overallScore`, competency `score`, and competency `level` are null.

## PATH-01 handoff

Recommend modules for the signed-in teacher's own completed result only. Recommend mappings for `IMPROVEMENT` and `DEVELOPING` competencies, ordered by lowest score; deduplicate modules and exclude strengths and unevaluated competencies.

The confirmed competency/module name mapping is:

| Competency | Module |
| --- | --- |
| Prompt Construction | Effective Prompt Engineering for Teachers |
| AI Output Verification | Evaluating and Verifying AI-Generated Content |
| Ethical Use and Academic Integrity | Responsible and Ethical Use of AI |
| Privacy Awareness | Data Privacy and Security in AI |
| Curriculum Alignment | Integrating AI with Curriculum and Learning Objectives |

Use persistent associations keyed by actual competency and module IDs, not hardcoded IDs. Cayl plans to provide those associations in ADMIN-02. Until they are available, the PATH-01 recommendation API and live mapping-based results remain blocked. Module cards reuse existing `id`, `title`, and `description` data and `/modules/{id}` navigation.
