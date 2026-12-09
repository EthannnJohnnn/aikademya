# MOD-02 lesson viewer

Teachers open a module through the existing `/modules/:moduleId` route. Its detail page reads the module and then loads its lessons. The catalog and PATH-01 clients still use `{id, title, description}`. Each lesson can contain plain text, one illustration, or both. [MOD-02 #27](https://github.com/EthannnJohnnn/aikademya/issues/27)

## Content and schema

Existing `/api/lessons` CRUD keeps its request fields `moduleId` (positive Long) and `title` (nonblank, at most 255 characters), entity responses including the nested module, and its existing access policy. POST and PUT also accept these optional fields.

| JSON | Nullable column in `lessons` | Meaning |
| --- | --- | --- |
| `contentText` | `content_text VARCHAR(16000)` | Plain text with line breaks |
| `imageUrl` | `image_url VARCHAR(2048)` | Absolute HTTPS image URL with a host and no embedded credentials |
| `imageAlt` | `image_alt VARCHAR(255)` | Author-supplied alternative text for the illustration |
| `lessonOrder` | `lesson_order INTEGER` | Positive display position within the module |

A title-only create remains valid. On PUT, omitted or null optional fields preserve their values. An empty string clears a text or image field. Set a positive position to reorder a lesson. Invalid values return 400 and an unknown parent returns 404. The existing scenario relationship still guards lesson deletion with 409.

Example create request to `POST /api/lessons` (201 on success):

```json
{"moduleId":12,"title":"Verify a claim","contentText":"Compare the claim with its original source.","imageUrl":"https://example.org/claim.png","imageAlt":"A claim beside its cited source","lessonOrder":1}
```

The new `lesson_completions` table has a generated BIGINT primary key `id`, an INTEGER `user_id` FK to the teacher, and a BIGINT `lesson_id` FK to the lesson. Both FKs are required and cascade on parent deletion. The unique constraint `uk_lesson_completion_teacher_lesson` covers the pair. The lesson's FK supplies its current module. Moving a lesson retains its individual completion. Recreating a deleted lesson gives it a new identity.

Hibernate update adds the nullable columns and empty table on local H2. For externally managed databases, provision those columns, table, FKs and unique constraint before deploying. Existing lessons require no backfill. Existing module statuses provide no evidence of completion for a particular lesson. For an application rollback, retain the additive schema and its records.

## Implemented teacher API

Both paths require an authenticated session and a current database Teacher role, including a teacher who also holds another role. The server takes identity from the session. Access is independent of school assignment. Browser requests use credentials and the configured frontend origins.

| Method and path | Result |
| --- | --- |
| `GET /api/modules/{moduleId}/lessons` | 200 with a JSON array and `Cache-Control: no-store`. Empty module returns `[]`. Sort by position ascending, then lesson ID, with unpositioned lessons last in ID order. |
| `PUT /api/modules/{moduleId}/lessons/{lessonId}/completion` | No body. A session-bound `X-CSRF-TOKEN` from `GET /api/auth/csrf` is required. First and repeated marks return 204. Reloading the viewer reads the saved mark. |

Example list response for the requesting teacher:

```json
[{"id":31,"title":"Verify a claim","contentText":"Compare the claim with its original source.","imageUrl":null,"imageAlt":null,"lessonOrder":1,"completed":true}]
```

A malformed or nonpositive ID returns 400. A missing session on GET returns 401. Missing Teacher permission or a missing/invalid CSRF token on PUT returns 403. An unknown module or a lesson outside the specified module returns 404. A first mark on a lesson with neither text nor image returns 409. Reading or navigating never writes a completion. A write locks the teacher before the lesson and checks the unique teacher/lesson pair before inserting, so overlapping retries produce one record and module aggregation is serialized. The viewer displays Completed after server confirmation and allows retry after a failed save.

## Approved module progress integration

On 8 December 2026 Ethan approved using all current lessons as the required set.
The completion PUT now saves the lesson mark and advances module progress in one
transaction. It creates a missing progress row, sets IN_PROGRESS while lessons
remain, and sets COMPLETED when every lesson has content and a saved completion.
Empty modules cannot auto-complete. Reading alone does not write progress.

Existing COMPLETED statuses are preserved after content changes. Repeated marks
do not inflate counts or refresh unchanged timestamps. Startup reconciliation
processes pre-existing lesson marks, preserving historical progress IDs and using
the highest recorded duplicate status. This remains self-reported completion.

The existing viewer API and payloads are unchanged. The teacher and school
dashboards read the updated status on load/refresh. Ethan subsequently approved
requiring an answer to every interactive scenario as well as all lessons. Any
valid answer counts; scenarios without options are excluded. The lesson viewer
explains this rule, and both activity types update progress atomically. See the
[PROG-01 contract](prog-01-contract.md) for exact rules, legacy CRUD compatibility,
content-edit behavior and [integration evidence](prog-01-integration-review.md).
The shared lesson connection is ready for peer review; issue closure remains a
human check against the full agreed criteria.

## Proposed competency mapping for Christian

PATH-01 requires diagnostic results to lead teachers to relevant modules with titles, descriptions, and direct navigation. The project names five AI literacy domains, but this checkout contains no approved content-to-competency crosswalk. [PATH-01 #41](https://github.com/EthannnJohnnn/aikademya/issues/41) · [Project requirements](../README.md)

Propose a reviewed many-to-many list of `(competencyId: Integer, moduleId: Long)` pairs. For each pair, record the approved competency outcome, a specific learning objective, and evidence from the authored lesson or scenario that teaches it. For example, a source-verification exercise would be a candidate only if a reviewer confirms that its content meets the corresponding approved outcome. Use stable IDs across title edits. PATH-01 can resolve the selected module's existing fields and link to `/modules/{moduleId}`.

Christian should confirm the official competency definitions and IDs, the allowed mappings for the actual published content, who approves revisions, and the behavior for multiple matches, retired modules, or a competency with no reviewed match. Confirm with DIAG-03 how its results identify a competency before selecting any storage or recommendation interface. No mapping rows, scoring thresholds or recommendation algorithm ship with MOD-02.
