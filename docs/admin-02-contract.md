# ADMIN-02 Learning Content Management & Competency-Module Mapping Contract

Status: Implemented for ADMIN-02 (`#29`) and PATH-01 integration (`#41`).

## Overview

ADMIN-02 adds an Administrator-only content management workspace (`/admin/content`) and
corresponding backend API under `/api/admin/content/**`, plus a persistent
`competency_modules` mapping table and Teacher/Administrator read endpoint
(`GET /api/competencies/{competencyId}/modules`) required by PATH-01 recommended modules.

## Schema Change (Additive)

New table: `competency_modules` (`CompetencyModule` entity):

| Column | SQL / Java Type | Constraints |
| --- | --- | --- |
| `id` | `BIGINT` / `Long` | Primary key, auto-increment |
| `competency_id` | `INT` / `Integer` | NOT NULL, FK -> `competencies(competency_id)` `ON DELETE CASCADE` |
| `module_id` | `BIGINT` / `Long` | NOT NULL, FK -> `modules(module_id)` `ON DELETE CASCADE` |
| `display_order` | `INT` / `Integer` | NOT NULL |

Unique constraint: `uk_competency_module (competency_id, module_id)`.

Rollout compatibility:
- Additive table only; existing `modules`, `lessons`, `scenarios`, `competencies`,
  `module_progress`, `pathway_modules`, and `certificates` tables are unchanged.
- Verified against an existing legacy schema fixture (`admin02-legacy.sql`) with
  `CompetencyModuleSchemaUpgradeTest`.
- For non-Hibernate production databases, apply the `competency_modules` DDL before
  enabling ADMIN-02/PATH-01 traffic.

## PATH-01 Integration Endpoint (Teacher or Administrator)

### `GET /api/competencies/{competencyId}/modules`

- **Authorization:** Authenticated database user holding `Teacher` or `Administrator` role.
  - `401 Unauthorized` when unauthenticated.
  - `403 Forbidden` when authenticated without `Teacher` or `Administrator`.
  - `404 Not Found` when `competencyId` does not exist.
- **CORS & Caching:** Credentialed browser reads allowed from configured
  `aikademya.auth.allowed-origins`; `Cache-Control: no-store`.
- **Ordering:** Sorted by `displayOrder ASC, id ASC`.
- **Response (`200 OK`):** JSON array (empty `[]` when no modules are mapped yet):

```json
[
  {
    "id": 1,
    "title": "Effective Prompt Engineering for Teachers",
    "description": "Structured prompting workflows for lesson design.",
    "displayOrder": 1
  }
]
```

ID types: `id` is Java `Long` (`LearningModule.id`), matching `/modules/{id}` links.
`competencyId` path parameter is Java `Integer` (`Competency.competencyId`, `@Positive`).

## Administrator Content Management API (`/api/admin/content/**`)

- **Authorization:** Every endpoint verifies the active server session and checks that the
  current database user holds the exact `"Administrator"` role. Unlike `ADMIN-01`
  school reporting, learning content is platform-wide and does **not** require a `school`
  assignment on the administrator user.
  - `401 Unauthorized` when unauthenticated.
  - `403 Forbidden` when authenticated without `Administrator` (for example, `Teacher`-only
    or no-role users), or when a write request lacks a valid `X-CSRF-TOKEN`.
- **CSRF Protection:** All `POST`, `PUT`, and `DELETE` requests require a fresh session-bound
  `X-CSRF-TOKEN` header obtained from `GET /api/auth/csrf`.
- **Caching & CORS:** Credentialed CORS via `aikademya.auth.allowed-origins`; `Cache-Control: no-store`.

### Modules

| Method | Path | Request Body | Success Status & Response |
| --- | --- | --- | --- |
| `GET` | `/api/admin/content/modules` | — | `200` `AdminModuleResponse[]` (`id`, `title`, `description`, `lessonCount`) |
| `POST` | `/api/admin/content/modules` | `{ title, description }` | `201` `AdminModuleResponse` |
| `PUT` | `/api/admin/content/modules/{moduleId}` | `{ title, description }` | `200` `AdminModuleResponse` |
| `DELETE` | `/api/admin/content/modules/{moduleId}` | — | `204 No Content` |

- Validation: `title` `@NotBlank @Size(max = 255)`, `description` `@Size(max = 4000)`.
- Deletion guard: returns `409 Conflict` when the module still has lessons, `ModuleProgress`
  rows, or `PathwayModule` rows. Competency mappings for an otherwise unreferenced module
  are cleaned up before deleting the module. Issued `Certificate` snapshots have no FK to
  `modules` and remain immutable.

### Lessons

| Method | Path | Request Body | Success Status & Response |
| --- | --- | --- | --- |
| `GET` | `/api/admin/content/modules/{moduleId}/lessons` | — | `200` `AdminLessonResponse[]` (`id`, `moduleId`, `title`, `contentText`, `imageUrl`, `imageAlt`, `lessonOrder`, `scenarioCount`) |
| `POST` | `/api/admin/content/lessons` | `LessonRequest` | `201` `AdminLessonResponse` |
| `PUT` | `/api/admin/content/lessons/{lessonId}` | `LessonRequest` | `200` `AdminLessonResponse` |
| `DELETE` | `/api/admin/content/lessons/{lessonId}` | — | `204 No Content` |
| `PUT` | `/api/admin/content/modules/{moduleId}/lessons/reorder` | `{ ids: [Long...] }` | `200` `AdminLessonResponse[]` (atomic sequential renumbering `1..N`) |

### Lesson Image Uploads

- Additive table `uploaded_images` (`id`, `filename`, `content_type`, `size_bytes`, `data` BLOB, `created_at`).
- `POST /api/admin/content/images` (`Administrator` + CSRF, `multipart/form-data` `file` field): validates real image magic bytes (`PNG`, `JPEG`, `WebP`, `GIF`) up to `2 MB` and returns `201` `{ id, url: "/api/images/{id}", filename, contentType, sizeBytes }`.
- `GET /api/images/{imageId}` (`Teacher` or `Administrator`): serves the validated image bytes with `X-Content-Type-Options: nosniff` and `Cache-Control: private, max-age=3600`.
- `LessonRequest.imageUrl` accepts either an absolute `https://` URL without credentials or an uploaded `/api/images/{id}` path.

- Validation (`LessonRequest`): `moduleId` `@NotNull @Positive`, `title` `@NotBlank @Size(max = 255)`,
  `contentText` `@Size(max = 16000)`, `imageUrl` optional absolute HTTPS URL without
  credentials (`@Size(max = 2048)`), `imageAlt` `@Size(max = 255)`, `lessonOrder` `@Positive`.
- Deletion guard: returns `409 Conflict` if the lesson still has interactive scenarios.

### Interactive Scenarios

| Method | Path | Request Body | Success Status & Response |
| --- | --- | --- | --- |
| `GET` | `/api/admin/content/lessons/{lessonId}/scenarios` | — | `200` `AdminScenarioResponse[]` (`id`, `lessonId`, `title`, `situation`, `prompt`, `scenarioOrder`, `options[]`) |
| `POST` | `/api/admin/content/scenarios` | `ScenarioRequest` | `201` `AdminScenarioResponse` |
| `PUT` | `/api/admin/content/scenarios/{scenarioId}` | `ScenarioRequest` | `200` `AdminScenarioResponse` |
| `DELETE` | `/api/admin/content/scenarios/{scenarioId}` | — | `204 No Content` |

- Validation (`ScenarioRequest`): `lessonId` `@NotNull @Positive`, `situation` `@NotBlank @Size(max = 2000)`,
  `title` `@Size(max = 255)`, `prompt` `@Size(max = 1000)`, `scenarioOrder` `@Positive`,
  and optional `options[]` (when provided: `>= 2` options, each with nonblank `label` and
  `feedback`, and at least one `recommended: true`).
- Deleting a scenario removes its saved teacher responses and options transactionally.

### Competencies & Competency-Module Mappings

| Method | Path | Request Body | Success Status & Response |
| --- | --- | --- | --- |
| `GET` | `/api/admin/content/competencies` | — | `200` `Competency[]` (`competencyId`, `name`) |
| `POST` | `/api/admin/content/competencies` | `{ name }` | `201` `Competency` (`409` on duplicate name) |
| `PUT` | `/api/admin/content/competencies/{competencyId}` | `{ name }` | `200` `Competency` (`409` on duplicate name) |
| `DELETE` | `/api/admin/content/competencies/{competencyId}` | — | `204 No Content` (`409` if referenced by diagnostic questions/scores) |
| `GET` | `/api/admin/content/competencies/{competencyId}/modules` | — | `200` `CompetencyModuleResponse[]` |
| `PUT` | `/api/admin/content/competencies/{competencyId}/modules/{moduleId}` | `{ displayOrder }` | `200` `CompetencyModuleResponse` (upserts mapping) |
| `PUT` | `/api/admin/content/competencies/{competencyId}/modules/reorder` | `{ ids: [Long...] }` | `200` `CompetencyModuleResponse[]` (atomic sequential renumbering `1..N`) |
| `DELETE` | `/api/admin/content/competencies/{competencyId}/modules/{moduleId}` | — | `204 No Content` (`404` if not mapped) |

## Frontend Route & Navigation

- Route: `/admin/content` inside `<RoleRoute roles={[ADMINISTRATOR]} />`.
- Navigation entry: `Content Management` (`roles: [ADMINISTRATOR]`) in `roleAccess.js`.
- Delete confirmation uses a native `<dialog>` opened via `.showModal()` with `Cancel`
  focused by default (`ConfirmDeleteDialog.jsx`).

## Known Follow-up (Legacy CRUD Write Lockdown)

Legacy generic CRUD routes (`/api/modules`, `/api/lessons`, `/api/scenarios`,
`/api/competencies`) remain unchanged in this slice to preserve backwards compatibility
with existing controller integration tests and teacher catalog reads. Locking down legacy
write methods (`POST`/`PUT`/`DELETE`) on those generic controllers is tracked as a
separate coordinated security follow-up once all consumers migrate to `/api/admin/content/**`.
