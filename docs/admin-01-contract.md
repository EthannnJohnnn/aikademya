# ADMIN-01 reporting contract

Implemented for [issue #32](https://github.com/EthannnJohnnn/aikademya/issues/32).
Owner: Ethan. Consumers: school dashboard now, PROG-01 later. Persisted progress
status was explicitly approved by Ethan on 5 December 2026.

## School dashboard

`GET /api/school-dashboard`, session cookie required. No request body, query
parameters or school selector. Responses use `Cache-Control: no-store`.

The server reads the current user, exact `Administrator` role and non-null school
assignment from the database on every request. It queries only teachers with an
exact `Teacher` role in that school. Both-role users are included once. A school
assignment alone is insufficient; school administrators without Teacher are not
counted as teachers. Roles and school changes take effect on the next request.

Example response with fictional values:

```json
{
  "schoolId": 1,
  "schoolName": "Example School",
  "generatedAt": "2026-12-05T00:00:00Z",
  "teachers": [{
    "id": 8,
    "email": "teacher@example.com",
    "total": 3,
    "started": 2,
    "completed": 1,
    "lastUpdated": "2026-12-05T00:00:00Z"
  }]
}
```

`schoolId` and teacher `id` are Java Integer values. Module IDs remain Long.
`lastUpdated` is nullable; it reports the latest stored progress update, not a
login or inferred learning activity. Users have no name field, so live rows use
email. No password hashes or nested user entities are returned.

| Response | Meaning |
| --- | --- |
| 200 | School overview, including an empty `teachers` array |
| 400 | Unsupported query parameters, including `schoolId` or `userId` |
| 401 | No authenticated session or user no longer exists |
| 403 | Current Administrator role or school assignment missing |
| 404 | Unsupported child path; no cross-school route exists |

## Progress and summary definitions

- `total`: distinct learning modules linked to a teacher through ModuleProgress.
  This is not the entire catalog and does not imply an assignment-management flow.
- `started`: linked modules in IN_PROGRESS or COMPLETED.
- `completed`: linked modules in COMPLETED.
- Existing null status means NOT_STARTED. Unknown timestamps stay null.
- Historical duplicate user/module links count once, with the highest recorded
  state (COMPLETED, then IN_PROGRESS, then NOT_STARTED). No records are deleted.
- Teacher percentage: rounded completed / total x 100; zero links means zero.
- Teacher status: Completed only with at least one link and all links completed;
  otherwise In progress if started > 0; otherwise Not started.
- School cards: teacher count, count with any started link, rounded mean of
  teacher percentages (including zero-link teachers), count of completed teachers.
- Filters change visible rows, not the school-wide summary. Refresh reads the API
  again. This is a snapshot, not a live subscription.

## Module progress compatibility and authorization

`/api/module-progress` and `/{id}` now require sessions. Teachers can read their
own records and POST/PUT/DELETE only their own progress. Administrators can read
their school's teacher progress, but cannot edit other teachers' progress. Users
with both roles can update their own progress as teachers. Cross-owner reads return
404; unauthorized mutations return 403 (or 404 for a foreign record on update).
POST/PUT/DELETE require a session-bound CSRF token from `/api/auth/csrf`.

Existing request fields remain `userId` and `moduleId`. Optional `status` accepts
only `NOT_STARTED`, `IN_PROGRESS`, `COMPLETED`. Missing/null status defaults to
NOT_STARTED on create and preserves the current status on update to the same
module. Changing the module resets status unless supplied explicitly. Responses
retain progressId/userId/moduleId and add status/updatedAt. A status or module
change records a server-generated timestamp. A no-op update preserves it.

Status is persisted, self-reported progress; this task does not implement automatic
lesson completion, assessment-based completion rules or certificate eligibility.
PROG-01 and learning features should reuse this contract rather than infer completion
from the existence of a link. The school dashboard is read-only.

The legacy `/api/users`, `/api/user-roles`, `/api/roles`, `/api/schools` CRUD routes
(including child paths) are now blocked through HTTP. Otherwise callers could
rewrite the authorization facts or read unscoped identities. This is an intentional
compatibility change: use trusted database administration for provisioning until
an authorized management flow is implemented. Registration still uses its separate
server-controlled endpoint and assigns Teacher only. The current frontend has no
callers of these legacy routes. Other CRUD authorization remains outside this task.

## Schema and rollout

ModuleProgress adds nullable `status` (string enum, up to 20 characters) and
`updated_at` (Instant/timestamp with time zone on H2). Local Hibernate `ddl-auto=update`
adds these fields without resetting existing rows. The null fallback avoids claiming
legacy links were completed. No production database or local file-backed data was
modified while implementing/testing this feature.

For a schema-managed deployment, add these two nullable columns before deploying
the code, using the database's enum/string and timezone timestamp equivalents.
The local H2 equivalent is:

```sql
ALTER TABLE module_progress ADD COLUMN IF NOT EXISTS status VARCHAR(20);
ALTER TABLE module_progress ADD COLUMN IF NOT EXISTS updated_at TIMESTAMP WITH TIME ZONE;
```

Do not run this as a database reset. PostgreSQL/MySQL migration is a separate task.
Rollback keeps the added columns/data; do not roll back the security restrictions
without an equivalent access policy. Coordinate the progress contract with PROG-01
and the future user/role management policy before restoring those management APIs.
