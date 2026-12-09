# PROG-01 teacher progress contract

Task: [issue #33](https://github.com/EthannnJohnnn/aikademya/issues/33).
Owner: Ethan; peer reviewer: Cayl or Christian, pending human assignment.
ClickUp: https://app.clickup.com/t/1300440000010246/14yqt4488rc

On 7 December 2026 Ethan approved finishing the dashboard using ADMIN-01's
recorded module statuses and recording automatic lesson/activity completion as
a follow-up. On 8 December he approved lesson integration, then confirmed that
all interactive scenarios also require any valid submitted answer. The combined
implementation below completes the agreed development scope; review, merge and
verification of the merged application are still required before closing #33.

## Read contract

`GET /api/module-progress/mine` returns the signed-in teacher's tracked modules.
It accepts no query parameters or user selector and returns `Cache-Control: no-store`.
The current user and exact Teacher role are checked against the database each
time. An Administrator role alone is insufficient. Both-role users still see
only their own progress, independent of their school assignment.

```json
{
  "modules": [
    {"moduleId": 12, "title": "Example module", "status": "COMPLETED", "updatedAt": null}
  ]
}
```

Module IDs are Java Long values; timestamps are nullable ISO instants. Titles
come from the existing learning module. No user identities or nested entities
are returned. The response contains no modules tracked only by other teachers.

| Status | Meaning |
| --- | --- |
| 200 | Own tracked modules, possibly an empty array |
| 400 | Query parameters supplied, including userId |
| 401 | Missing session or deleted current user |
| 403 | Current Teacher role missing |

Credentialed CORS uses the existing `/api/module-progress/**` configuration and
configured frontend origins. This GET makes no mutations and needs no CSRF token.

## Calculations and persistence

Reuse the [ADMIN-01 model and mutation contract](admin-01-contract.md).
No new columns, migrations or dependencies are introduced.

- One displayed row per linked module, sorted by title then module ID.
- Null legacy status means NOT_STARTED. Duplicate links use the highest status:
  COMPLETED, then IN_PROGRESS, then NOT_STARTED, and the latest known timestamp.
- Total is distinct tracked modules, not the entire catalog or lessons.
- Percentage is rounded completed / total * 100; empty is 0%.
- IN_PROGRESS is not assigned an invented partial percentage.
- Existing own-record PUT updates persist module status. Repeating the same PUT
  preserves status and timestamp; duplicate links never inflate the displayed total.
- The dashboard is read-only. Refresh/relogin retrieves persisted data. Module
  links open `/modules/{moduleId}`, an existing detail page, not an invented lesson.

Existing POST can still create duplicate module links; display deduplication is
not an activity-level idempotency mechanism. Do not treat a repeated module PUT
test as proof of lesson/activity completion integration.

## Approved lesson and scenario integration

Reuse MOD-02's session- and CSRF-protected
`PUT /api/modules/{moduleId}/lessons/{lessonId}/completion` (204, no response body).
Scenario submission reuses MOD-03's
`PUT /api/modules/{moduleId}/lessons/{lessonId}/scenarios/{scenarioId}/response`
with `{ "optionId": 101 }` and its existing 200 feedback response.
No new client payload, endpoint or schema is required. The backend resolves the
teacher from the session and validates the lesson's module and current Teacher role.

- All current lessons in a module are required. Text or an image counts as content;
  a title-only lesson cannot receive its first completion mark (409).
- Opening or reading a lesson writes nothing. The first saved completion creates
  a missing module-progress record. With lessons remaining it becomes IN_PROGRESS;
  all lessons completed with content AND all interactive scenarios answered makes
  it COMPLETED. Modules with no interactive scenarios still complete from lessons
  alone. An empty module never auto-completes.
- A scenario is interactive when it has published options in `scenario_options`.
  Scenarios without options are excluded. Any selected option belonging to the
  scenario counts, including a non-recommended answer; feedback teaches rather
  than imposing a pass score. This does not affect diagnostic assessment scoring.
- A first scenario answer also creates missing module progress as IN_PROGRESS
  while lessons/scenarios remain. It does not mark the parent lesson complete.
- Persist each lesson mark or scenario response and aggregate status in one transaction. Lock the teacher
  before the lesson/scenario so simultaneous activities cannot create
  duplicate progress rows or miss the final transition. Retries return 204 without
  duplicate marks; an unchanged aggregate preserves its timestamp. Repeating the
  same scenario option preserves its response timestamp too; choosing a different
  option updates the existing response and feedback without counting it twice.
- Preserve existing COMPLETED statuses, including manual and historical records.
  Adding, editing, moving or removing content does not revoke recorded completion.
  This is self-reported learning completion, not an assessment of mastery.
- Keep historical duplicate progress IDs. Read the highest recorded status and,
  when advancing, update the lowest-ID row. Existing dashboard deduplication remains
  unchanged. This does not make the separate legacy POST deduplicate its writes.
- On application startup, reconcile existing lesson marks and scenario responses
  in batches of 100 teacher/module pairs from each source. Each pair uses its own transaction and the same teacher
  lock. Repeated startup runs preserve unchanged statuses and timestamps.
- Dashboards show the saved status on their next load/refresh. Content-authoring
  changes alone do not recalculate incomplete progress immediately; the next
  completion request or startup reconciliation does. No live-update channel is added.

The existing explicit module-progress CRUD contract remains unchanged. Its manual
updates/deletes remain possible; automatic reconciliation only advances statuses
and does not invent missing individual lesson marks from a manual COMPLETED row.
No certificate issuance rules are changed: the certificate feature consumes the
same recorded COMPLETED status and retains its existing issued snapshots.

## Review and handoff

The agreed scenario completion rule is implemented; there is no remaining scenario
aggregation dependency in this scope. Ask Cayl to review the shared MOD-03 connection.
Christian's diagnostic scoring and PATH-01 recommendations remain separate.
Content-authoring changes retain their existing behavior: replacing scenario
options deletes prior responses, but does not revoke a recorded COMPLETED module
or an issued certificate. Incomplete modules need answers to the replacement options.

See [scenario integration evidence](prog-01-scenario-integration-review.md) and
the [earlier lesson-only handoff](prog-01-integration-review.md).

The scenario follow-up extends LessonProgressService, ScenarioActivityService,
ScenarioRepository, ScenarioResponseRepository and startup reconciliation. The
lesson viewer explains the combined completion rule. Existing endpoints, app
routes, security policy and registration/recovery are preserved.
