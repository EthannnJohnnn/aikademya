# MOD-03 interactive scenarios

Teachers practice realistic classroom AI decisions directly inside the lesson viewer at `/modules/:moduleId`. Each lesson loads its ordered scenarios, lets the teacher choose a response option, persists the response for that teacher, and immediately returns predefined rule-based feedback without requiring generative AI. [MOD-03 #28](https://github.com/EthannnJohnnn/aikademya/issues/28)

## Content and schema

Existing `/api/scenarios` CRUD keeps its required request fields `lessonId` (positive `Long`) and `situation` (nonblank, at most 2000 characters), entity responses including the nested lesson, and its existing access policy. `POST` and `PUT` also accept these optional fields:

| JSON | Nullable column in `scenarios` | Meaning |
| --- | --- | --- |
| `title` | `title VARCHAR(255)` | Concise scenario heading |
| `prompt` | `prompt VARCHAR(1000)` | Question asking how the teacher would respond |
| `scenarioOrder` | `scenario_order INTEGER` | Positive display position within the lesson |
| `options` | `scenario_options` child table | Optional list of interactive choices (`>= 2`, at least one `recommended: true`) |

Each item in `options` accepts:

- `label` (`VARCHAR(500)`, nonblank)
- `feedback` (`VARCHAR(2000)`, nonblank predefined explanation)
- `recommended` (`is_recommended BOOLEAN`, not null)
- `optionOrder` (`option_order INTEGER`, optional positive integer; defaults to 1-based list order)

A legacy situation-only `POST` remains valid. On `PUT`, omitted or `null` optional fields (including `options`) preserve their current values. Empty strings clear `title` or `prompt`. Replacing `options` removes prior responses tied to old options. Deleting a scenario removes its options and responses cleanly (`204`).

The `scenario_responses` table stores one latest response per teacher and scenario: generated `BIGINT` `id`, `INTEGER` `user_id` FK to `users`, `BIGINT` `scenario_id` FK to `scenarios`, `BIGINT` `option_id` FK to `scenario_options`, and `responded_at` (`TIMESTAMP WITH TIME ZONE`). All FKs cascade on parent deletion, and `uk_scenario_response_teacher_scenario` enforces uniqueness on `(user_id, scenario_id)`.

Hibernate `ddl-auto=update` adds the three nullable `scenarios` columns and two new tables on local H2. Externally managed databases should provision those columns, tables, FKs, and unique constraint before deploying. Rolling back the application can retain the additive schema and saved responses.

## Implemented teacher API

Both endpoints live under `/api/modules/*/lessons/**`, inheriting `AuthSecurityConfig`'s session authentication, database `Teacher` role enforcement, credentialed CORS, and CSRF protection on `PUT`.

| Method and path | Result |
| --- | --- |
| `GET /api/modules/{moduleId}/lessons/{lessonId}/scenarios` | `200` with ordered `ViewerScenario[]` and `Cache-Control: no-store`. Empty lesson returns `[]`. Options omit `recommended` and `feedback` prior to submission; `attempt` is populated only for scenarios the signed-in teacher has already submitted. |
| `PUT /api/modules/{moduleId}/lessons/{lessonId}/scenarios/{scenarioId}/response` | Accepts `{"optionId": 101}` with a session-bound `X-CSRF-TOKEN` from `GET /api/auth/csrf`. Returns `200` (`Cache-Control: no-store`) with `ViewerScenarioAttempt` (`selectedOptionId`, `recommended`, `feedback`, `respondedAt`). Teachers may select another option to compare predefined feedback; the latest response is persisted under a per-scenario lock. |

Error codes:
- `400` malformed or nonpositive IDs / invalid JSON payload
- `401` missing authenticated session
- `403` missing current database `Teacher` role or missing/invalid CSRF token on `PUT`
- `404` unknown module, lesson outside module, scenario outside lesson, or option outside scenario
- `409` scenario has no published response options yet

## Integration boundaries

- **PROG-01 (`#33`):** Ethan approved any valid answer as completion on 8 December 2026. A response now advances persisted module progress in the same transaction. All lessons plus answers to every scenario with published options are required. Non-recommended answers count; scenarios without options are excluded. A scenario answer alone starts IN_PROGRESS without marking its lesson complete. Teacher-row locking before scenario-row locking serializes lesson and scenario writes together. Repeating the same option preserves its response timestamp; a changed option updates the existing response and feedback without double-counting progress. Existing COMPLETED records and issued certificates are preserved. Startup reconciliation includes responses saved before integration. See the [PROG-01 contract](prog-01-contract.md) and [verification handoff](prog-01-scenario-integration-review.md).
- **ADMIN-02:** Content management can reuse the extended `/api/scenarios` schema once administrator authorization is added to learning content writes.
