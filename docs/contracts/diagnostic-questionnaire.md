# DIAG-01 diagnostic questionnaire contract

- Status: **Implemented locally; authentication and questionnaire-content dependencies remain**
- GitHub issue: https://github.com/EthannnJohnnn/aikademya/issues/2
- ClickUp task: https://app.clickup.com/t/1300440000010246/14yqt4488rr (the issue currently links a different URL ending in `rq`; verify/update traceability in ClickUp)
- Provider and consumer owner: Christian Jake Alalim (full-stack feature owner)
- Reviewer / agreement date: Pending
- Implementation PR: None

This contract supports the DIAG-01 acceptance criteria: display diagnostic
questions and choices, select answers, navigate questions, show completion
progress, submit responses, and show confirmation. It does not define diagnostic
scoring or results-page behavior; those belong to later diagnostic work.

## Purpose and current behavior

The backend has CRUD APIs at `/api/assessments`, `/api/questions`,
`/api/assessment-attempts`, and `/api/responses`. Current `Question` records
contain an assessment ID and competency ID but no prompt or choices. Current
`Response` records link an attempt and question but do not record a selected
answer. `AssessmentAttemptRequest` accepts a client-supplied user ID. The
repository does not currently implement authenticated sessions, so it cannot
derive a verified teacher identity.

The frontend now has a protected `/diagnostic` route and a diagnostic API
module. The route depends on the existing session context; the backend session
endpoints are not implemented, so the browser cannot currently establish that
session or reach the protected route.

## Agreed request and data contract

These are the agreed DIAG-01 paths and fields. Before this change, they did not
support questionnaire prompts, choices, or selected answers. All IDs are JSON
integers mapped to the existing `Integer` keys for assessments, questions,
attempts, and responses.

### Load assessment questions

- Method and path: `GET /api/assessments/{assessmentId}/questions`
- Authentication/authorization: requires an authenticated teacher session;
  authorization policy and roles must be agreed with the auth owner.
- Path parameter: `assessmentId`, required integer referring to
  `Assessment.assessmentId`.
- Response: `200` with an ordered array of question objects:

```json
[
  {
    "questionId": 12,
    "assessmentId": 3,
    "competencyId": 5,
    "prompt": "Which action best supports the learner?",
    "choices": [
      { "choiceId": 31, "label": "Offer a guided example" },
      { "choiceId": 32, "label": "Move to a new topic" }
    ]
  }
]
```

- Schema impact: add optional question prompt text (to retain legacy CRUD
  compatibility) and ordered question-choice records with stable integer IDs,
  labels, and positions. Questionnaire-ready questions require a non-empty
  prompt and 2–6 distinct, non-empty choices of up to 300 characters.
- Empty assessment: `200` with an empty array, unless product requirements
  choose a different behavior.
- Missing assessment: `404`.

### Start an attempt

- Method and path: existing `POST /api/assessment-attempts`.
- Current request: `{ "userId": 7, "assessmentId": 3 }`.
- Required final behavior: derive identity from a verified server session and
  do not accept a client-selected `userId`. The current backend has no session
  implementation and still trusts this request field. DIAG-01 passes the user
  ID from the existing frontend auth context, but the backend cannot verify it.
  This is a known security/integration gap, not a production-ready identity
  check; completing it depends on the authentication owner.
- Response: `201` with the created attempt, including its `attemptId` and
  `assessmentId`.
- Missing assessment or user: `404`.

### Submit completed responses

- Method and path: `POST /api/assessment-attempts/{attemptId}/responses`
- Authentication/authorization: attempt must belong to the authenticated
  teacher; server must verify ownership.
- Path parameter: `attemptId`, required integer referring to
  `AssessmentAttempt.attemptId`.
- Request:

```json
{
  "responses": [
    { "questionId": 12, "choiceId": 31 },
    { "questionId": 13, "choiceId": 34 }
  ]
}
```

- Behavior: validate that every question belongs to the attempt's
  assessment, each choice belongs to its question, and all required assessment
  questions have exactly one selected choice. Save the full submission in one
  transaction. An exact retry returns the persisted submission; a different
  second submission returns `409`.
- Schema impact: persist the selected choice on each response, using a
  relationship to the agreed choice record rather than accepting free-form
  client answer text.
- Response: `201` with the persisted response IDs and selected choice IDs.
- Invalid/incomplete selection: `400`; missing attempt/question/choice: `404`;
  attempt ownership failure: `403`; different repeat submission: `409`.

## Compatibility, security, and rollout

- Existing consumers affected: `/api/assessments`, `/api/questions`,
  `/api/assessment-attempts`, and `/api/responses` consumers, if any.
- Schema: adding prompts, choices, and selected answers changes the database
  schema. Prompts and choices remain absent from legacy records until content is
  entered; those records are not questionnaire-ready.
- Authentication is a blocking dependency. Passing `userId` from the browser
  does not establish teacher identity, and frontend route guards do not protect
  these APIs.
- CORS, session-cookie, and CSRF requirements must match the eventual backend
  authentication contract.
- Do not report the questionnaire submission as integrated until persisted
  responses can be verified against the backend and an authenticated owner.

## Dependencies and follow-ups

1. Complete backend session authentication and enforce attempt ownership on
   question loading, attempt creation, and response submission.
2. Populate the assessment with prompt and choice content; DIAG-01 does not
   invent questionnaire content or add a content-management interface.
3. Confirm the ClickUp link in the issue matches Christian's task (the issue
   URL and supplied ClickUp URL currently differ by their final character).
4. Assign a peer reviewer; either teammate may review per the team guide.

## DIAG-02 scenario-question extension

DIAG-02 extends the existing assessment-question contract instead of reusing the
lesson `Scenario` record, which is attached to a lesson and is not part of an
assessment. A scenario question uses its `prompt` as the situation text and its
existing ordered `choices` as the available responses. `questionType` identifies
the presentation style; older clients may omit it and the backend treats an
omitted value as `STANDARD`.

Example scenario question returned by
`GET /api/assessments/{assessmentId}/questions`:

```json
{
  "questionId": 14,
  "assessmentId": 3,
  "competencyId": 5,
  "questionType": "SCENARIO",
  "prompt": "A student used an AI tool to draft an assignment. What should you do?",
  "choices": [
    { "choiceId": 41, "label": "Discuss responsible use and revise together", "position": 0 },
    { "choiceId": 42, "label": "Accept the draft without review", "position": 1 }
  ]
}
```

`POST /api/questions` and `PUT /api/questions/{id}` accept the optional
`questionType` field with values `STANDARD` or `SCENARIO`. The response
submission format remains `{ "questionId": 14, "choiceId": 41 }`; the backend
persists that selected choice against its scenario question and competency.
Those question requests may also include `choicePoints`, an optional array aligned
by position with `choices`. When present, it must provide a non-negative rubric
point value for every choice. Values come from the approved questionnaire rubric;
they are not sent back in the teacher-facing question payload. A question without
complete point values remains recorded but is not scoreable. Scenario questions
remain unevaluated even if point values are present until a scenario rubric is
approved.
The nullable `questions.question_type` string column allows Hibernate to add it
to an existing database without failing on legacy rows. On startup, the backend
backfills null values to `STANDARD`; entity reads also treat a legacy null as
`STANDARD` during that transition. The repository uses Hibernate schema update
locally and does not provide production migrations.

**Evaluation limitation:** stored scenario answers retain their question,
competency, and selected choice, so a later evaluator can inspect them. The
repository has no scenario scoring rubric or per-choice score, and
`DiagnosticResult` / `CompetencyScore` do not calculate or store those values.
DIAG-02 must not report competency scoring as implemented until the assessment
evaluation rules and owner are agreed. This remains a dependency for the
acceptance criterion about evaluating scenario results after submission.

## Verification plan

| Case | Provider evidence | Consumer evidence | Status |
| --- | --- | --- | --- |
| Load assessment questions and choices | `DiagnosticBackendCrudTest` verifies ordered question/choice response | Question card and state tests pass; browser route requires auth | Backend/component tests pass; normal browser route redirected to login because the session endpoint is unavailable |
| Save complete responses | `DiagnosticBackendCrudTest` verifies selected choices persisted in H2 | Mocked browser flow and API contract test pass; live submit requires auth and populated assessment | Backend integration tests pass; real HTTP/browser integration not verified |
| Reject incomplete or mismatched responses | Backend tests reject incomplete and cross-question selections | Submit stays disabled until all answers are selected | Backend test passes; interactive browser check used fixture APIs |
| Progress and answer state | N/A | State and question-card tests cover progress and selected answer rendering | Automated tests and fixture-backed browser interaction pass |
