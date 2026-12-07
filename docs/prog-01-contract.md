# PROG-01 teacher progress contract

Task: [issue #33](https://github.com/EthannnJohnnn/aikademya/issues/33).
Owner: Ethan; peer reviewer: Cayl or Christian, pending human assignment.
ClickUp: https://app.clickup.com/t/1300440000010246/14yqt4488rc

On 7 December 2026 Ethan approved finishing the dashboard using ADMIN-01's
recorded module statuses and recording automatic lesson/activity completion as
a follow-up. This is a partial delivery of issue #33: use `Refs #33`, not `Closes`.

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

## Learning integration follow-up

Cayl's MOD-02 (#27) and MOD-03 (#28) need an agreed event contract with Ethan:
activity identifiers, completion rules, repeated-event handling and mapping
activities to module completion. Those producers are absent from this checkout.
No activity schema or scoring rule is invented here. The dashboard will display
recorded module changes on its next load/refresh once a producer uses the agreed
contract. Automatic lesson/scenario updates and repeated activity-completion
requests remain unverified and keep issue #33 open.

Shared files: teacher DashboardPage entry, frontend README, architecture and the
test-only school browser launcher's permitted loopback origins. Existing app
routes, security policy, registration/recovery and module/lesson UI are preserved.
