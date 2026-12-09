# AIKademya architecture

This describes the repository, updated for ADMIN-02 learning content management on 2026-12-08, and the boundaries contributors
should preserve. Update it in the same PR when a structural or API decision changes.
Development workflow belongs in [CONTRIBUTING.md](../CONTRIBUTING.md); feature ownership
belongs in [team-roles.md](team-roles.md) and the assigned issue.

## System and current status

AIKademya is one repository with two separately run applications: a React single-page
frontend and a Spring Boot REST backend. The backend persists relational data through
Spring Data JPA. Core learning and assessment behavior is intended to be rule-based;
no generative-AI service is required by the current architecture.

| Area | Present in the repository | Pending or limited |
| --- | --- | --- |
| Frontend | React, Vite, JavaScript/JSX, React Router, shared layouts, login/account UI, teacher dashboard and session API client | Account editing is limited to email |
| Backend | Java 21 target, Spring Boot, Spring MVC, Jakarta Validation, Spring Data JPA, Spring Security; session authentication, own-account email updates and CRUD layers | Authorization for other legacy CRUD remains separate work |
| Persistence | XAMPP MariaDB through the `xampp` profile; H2 for isolated tests and legacy local setup | Local schema uses `ddl-auto=update`; versioned production migrations remain pending. See [XAMPP setup](xampp-setup.md). |
| User administration | User, role, user-role, school and division CRUD | CRUD existence does not establish login or authorization |
| Learning and assessment | Learning content, assessments, attempts, responses, diagnostic results, competencies, pathways, progress and certificate CRUD | CRUD alone does not demonstrate an integrated learning workflow, scoring rules or certificate issuance process |
| Testing | Backend Spring Boot tests; frontend API/rendering checks and lint/build scripts | Rendering checks do not replace browser, accessibility or real session-integration testing |

Exact dependency versions are maintained in [backend/pom.xml](../backend/pom.xml),
[frontend/package.json](../frontend/package.json) and its lockfile. Do not upgrade
dependencies as an incidental part of a feature.

## Repository structure

```text
aikademya/
├── backend/
│   ├── src/main/java/com/csit321g3/tres/
│   │   ├── AikademyaApplication.java
│   │   ├── controller/       # HTTP endpoints and request validation
│   │   ├── dto/              # Request/response contracts
│   │   ├── service/          # Use cases and business rules
│   │   ├── repository/       # Spring Data persistence interfaces
│   │   └── entity/           # JPA tables and relationships
│   ├── src/main/resources/   # Application configuration
│   ├── src/test/java/        # Backend automated tests
│   ├── pom.xml
│   └── mvnw / mvnw.cmd
├── frontend/
│   ├── public/
│   ├── src/
│   │   ├── app/              # Route composition and providers
│   │   ├── features/         # auth/, account/, and future domain features
│   │   │   └── <feature>/    # api/, pages/, context/, hooks/ as needed
│   │   ├── components/ui/    # Reusable presentation components
│   │   ├── layouts/          # Public/authenticated page shells
│   │   ├── routes/           # Route guards
│   │   ├── lib/              # Shared API client and small utilities
│   │   ├── styles/
│   │   └── main.jsx          # One React root and BrowserRouter
│   ├── tests/
│   ├── .env.example
│   ├── package.json
│   ├── package-lock.json
│   └── vite.config.js
├── docs/                     # Architecture, ownership and delivery records
├── tests/                    # Project-level test plan
├── .github/                  # Issue and PR templates
├── AGENTS.md                 # Shared guidance for AI assistants
├── README.md
└── CONTRIBUTING.md
```

Keep generated `node_modules/`, `dist/`, `backend/target/`, local database files and
real environment secrets out of version control. Empty directories may be absent
from a fresh checkout because Git tracks files.

## Frontend responsibilities

The normal flow is page or hook → feature API module → shared API client → REST API.

- `app/App.jsx` composes routes; `AppProviders.jsx` registers shared providers. Keep
  the existing `BrowserRouter` in `main.jsx` as the single application router.
- Feature pages own interaction and presentation. Feature API modules own endpoint
  paths and payloads; `lib/apiClient.js` owns fetch, credentials and error parsing.
- `AuthProvider` owns session state. Components use `useAuth`; do not create independent
  auth contexts or interpret a browser flag as proof of authentication.
- Shared UI belongs in `components/ui/`; domain-specific behavior stays in its feature.
  Reuse existing layouts and styles instead of adding a second design system.
- Use PascalCase component filenames, `useX` hook names and camelCase JavaScript
  module names. Add only the feature subfolders that have a purpose.

Public routes currently include `/login`, `/register`, `/forgot-password` and
`/reset-password`. Registration creates a teacher account; recovery routes remain placeholders. `/account` is
protected in the frontend for `Teacher` or `Administrator`. `/dashboard` and
`/diagnostic`, `/modules`, and `/modules/:moduleId` require `Teacher`; `/admin/dashboard` requires `Administrator` and
shows persisted ADMIN-01 school reporting through `/api/school-dashboard`, while `/admin/content` requires `Administrator` and
manages learning modules, lessons, interactive scenarios, and competency-module pathway mappings through `/api/admin/content/**`.
The server derives the school from the current administrator assignment. A
development-only `school-demo` mode remains separate from live reporting. See
[ADMIN-01 UI handoff](admin-01-review.md). Both-role users can access both areas and default
to the administrator destination. Missing or unsupported roles receive access
denied with logout available. Exact role names and permitted return URLs are
centralized in `features/auth/lib/roleAccess.js`; `RoleRoute` is nested beneath
the existing session guard. Backend permission enforcement remains separate.
See [frontend/README.md](../frontend/README.md) for setup, routing and session contracts.

PROG-02 provides Teacher-only `/certificates` with server eligibility, immutable
per-module awards and PDF downloads through `/api/my-certificates`. Eligibility
uses the teacher's persisted `COMPLETED` module status, explicitly self-reported
rather than independently assessed proficiency. Owner and current database role
checks apply to every API call; CSRF protects issuance. Recipient name, module
title, UTC issuance timestamp and UUID are frozen on first issue. Legacy
`/api/certificates/**` remains denied and old rows do not count as module awards.
See [the approved PROG-02 contract](prog-02-contract.md).

The teacher `/dashboard` reads `GET /api/module-progress/mine`, scoped to the
current database user with a Teacher role (including users with both roles).
It displays distinct tracked module statuses and rounded completed/total progress,
with links to existing module details. It reuses ADMIN-01 persistence without a
schema change. Lesson completion now advances that status atomically; startup
reconciliation includes existing lesson marks and scenario answers. All lessons
and answers to all interactive scenarios are required; see the [PROG-01 contract](prog-01-contract.md).

## Backend responsibilities

The normal dependency direction is controller → service → repository → database.
DTOs define HTTP data; JPA entities define persistence. Controllers should not reach
directly into repositories or contain database/business-rule logic.

- Controllers bind and validate inputs, delegate use cases and select HTTP responses.
- Services validate related records, apply business rules and handle deletion guards.
  Related repositories or existing services may be used without dependency cycles.
- Repositories express persistence operations and derived queries; query names must
  match actual entity properties.
- Entities describe schema mappings. New relationship fields require coordinated DTO,
  repository, service, test and database-impact review.
- Prefer explicit request/response DTOs for new APIs. Existing controllers differ:
  some return entities, and LearningModule currently accepts an entity request.
  Do not silently rewrite response shapes as part of unrelated work.

Java classes use PascalCase; methods and DTO/JSON properties use camelCase. Follow
existing explicit table/column mappings, generally snake_case. Preserve established
endpoint paths and ID field names unless a contract change is agreed and documented.

### Local H2 Console

The AIKademya backend provides a browser-based H2 Console for inspecting the persistent development database. The console is enabled only when the Spring Boot `dev` profile is active.

**Start the backend (Git Bash):**

```bash
cd backend
./mvnw "-Dspring-boot.run.profiles=dev" spring-boot:run
```

**Console URL:** `http://localhost:8080/h2-console`

**Connection settings:**

| Setting | Value |
|---|---|
| Driver Class | `org.h2.Driver` |
| JDBC URL | `jdbc:h2:file:./data/aikademya` |
| Username | `sa` |
| Password | Empty (local development only) |

The H2 database path is relative to the working directory. Start Maven from `backend/` to access the expected database.

**Security notes:**
- The H2 Console is disabled by default.
- The `dev` profile binds the server to `127.0.0.1`.
- Remote H2 Console connections are disabled.
- Never expose the development console publicly.
- Do not commit local H2 database files.
- Use an isolated in-memory H2 database for automated tests.

**Example inspection query:**

```sql
SELECT TABLE_NAME
FROM INFORMATION_SCHEMA.TABLES
WHERE TABLE_SCHEMA = 'PUBLIC'
ORDER BY TABLE_NAME;
```

This lists the available database tables without modifying their contents.

## IDs and relationship conventions

| Entity group | Current Java ID type |
| --- | --- |
| LearningModule, Lesson, Scenario | `Long` |
| Other current repositories, including User, Competency and CompetencyScore | `Integer` |

Referenced IDs must use the referenced entity's type. For example, ModuleProgress
has an `Integer progressId` and refers to a `Long moduleId`. Do not standardize ID
types by changing one layer alone; a migration needs an explicit task and contract review.

Current integration details:

- `Question.competencyId` is still a scalar `Integer`, not a JPA relationship.
  Its repository uses `existsByCompetencyId`. Converting it requires coordinated changes.
- CompetencyScore links DiagnosticResult and Competency. It has `scoreId`, `resultId`
  and `competencyId`, with no numeric score value.
- ModuleProgress links a user and learning module with nullable persisted status
  and updatedAt fields. Null legacy status means NOT_STARTED; completion is never
  inferred from the link alone. See [ADMIN-01 contract](admin-01-contract.md).
- UserRole prevents duplicate user/role pairs. Competency deletion guards referenced
  scores/questions; diagnostic-result deletion guards pathways and competency scores.
  Verify the specific service rather than assuming every resource has deletion protection.

## HTTP contracts and security boundary

Existing CRUD endpoints use `/api/...`, generally GET for reads, POST for creation,
PUT for updates and DELETE for deletion. Expected status patterns are 200 reads/updates,
201 creation, 204 deletion, 400 invalid requests, 404 missing records and 409 known
relationship conflicts. Verify each endpoint's actual implementation and tests; a
uniform error-body schema has not yet been established.

AUTH-01 implements the session endpoints below; account self-service uses the same session:

| Method | Endpoint | Purpose |
| --- | --- | --- |
| GET | `/api/auth/csrf` | Obtain a session-bound CSRF token before registration, login or logout |
| POST | `/api/auth/register` | Create a teacher account with a BCrypt hash and server-assigned role |
| POST | `/api/auth/login` | Verify credentials and establish a server session |
| GET | `/api/auth/me` | Read the authenticated user |
| POST | `/api/auth/logout` | Invalidate the session |
| GET | `/api/account/me` | Read the current user's identity and assignments |
| PATCH | `/api/account/me` | Update only the current user's email; CSRF required |

Requests use `credentials: "include"`; passwords and auth tokens are not stored in
localStorage. Spring Security handles session persistence, CSRF and explicit credentialed
CORS for `/api/auth/**`. Login checks BCrypt hashes, rotates the session ID and CSRF
token, and returns 204. `/me` returns identity/roles from the database; logout invalidates
the session. Session cookies are HttpOnly and SameSite=Lax; deployment must use HTTPS
and Secure cookies. Unrelated legacy CRUD authorization is not covered by this slice.
Frontend guards only control navigation; clients must never assign their own roles.
Account endpoints check the current database Teacher/Administrator role and use
the session user ID, never a caller-supplied target. PATCH validates and normalizes
email using the existing unique-email column; no schema change is required.
Both Spring Security and MVC allow credentialed account GET/PATCH from configured
origins. See [account settings contract and verification](account-settings-fix.md).
ADMIN-01 also protects `/api/school-dashboard/**` and `/api/module-progress/**`.
ADMIN-02 protects `/api/admin/content/**` for `Administrator` users (session + CSRF + DB role check)
and exposes `GET /api/competencies/{competencyId}/modules` for `Teacher` or `Administrator` users
to support PATH-01 recommended modules. See [ADMIN-02 contract](admin-02-contract.md).
The unscoped user/user-role/role/school CRUD HTTP routes are blocked so callers
cannot rewrite school/role authorization facts. Other legacy CRUD access remains
separate work. The reporting/progress policies and compatibility details are in
[ADMIN-01 contract](admin-01-contract.md).

`users.password_hash` is nullable for compatibility with existing rows and excluded from
JSON. User CRUD request/response contracts are unchanged. Existing users without hashes
cannot log in. Registration and user CRUD check existing emails including legacy rows.
New and updated rows carry a trimmed, lowercase `users.normalized_email` with the
unique constraint `uk_users_normalized_email` to arbitrate concurrent writes.
The column is nullable so existing duplicate rows can be retained and investigated.
When applying this schema outside local Hibernate update, add the nullable column
and unique constraint before enabling registration. Login continues to reject
ambiguous identities. Startup reuses or creates the Teacher role. Registration
writes the user and role link atomically. The browser test launcher under `src/test` uses an
isolated in-memory database and is not part of the production artifact.

Before changing a shared API, record method/path, request and response examples,
ID types/nullability, validation, status codes, authorization, migration impact and
affected consumers in the issue/PR. Link dependent frontend/backend tasks and identify
the integration reviewer. A proposed endpoint is not complete merely because a client
calls it or a mock returns a successful response.

Use the [API contract template](templates/api-contract.md) for this agreement.

## Module catalog and pathway navigation

The dashboard links to the protected React route `/modules`. PATH-01 and PATH-02
can link directly to `/modules/{id}` using the learning module ID, a Java
`Long`. A pathway-module association ID or a progress record ID identifies a
different record. The detail page fetches its own data on direct navigation.

The catalog reads `GET /api/modules` (an array, empty when no modules exist)
and `GET /api/modules/{id}` (one module, or 404). Both support credentialed
browser reads from the configured frontend origins. The existing CRUD access
policy still applies. A module has JSON fields `id`, `title`, and `description`.
The nullable `modules.description` column holds up to 4000 characters. Existing
rows and title-only creates can have no description. A PUT omitting the
description or sending null preserves its current value; an empty string
clears the displayed description. For databases managed outside Hibernate
schema update, add the nullable column before deploying this version.

The module detail page also reads ordered lessons from
`GET /api/modules/{moduleId}/lessons`. This teacher-scoped response includes
the current user's saved lesson marks. A session- and CSRF-protected PUT to
`/api/modules/{moduleId}/lessons/{lessonId}/completion` persists one mark per
teacher and lesson and advances persisted module progress in the same transaction.
All current lessons are required; empty modules cannot auto-complete. Existing
COMPLETED records are preserved, and teacher-row locking serializes concurrent marks.
Each active lesson also reads its ordered interactive classroom scenarios from
`GET /api/modules/{moduleId}/lessons/{lessonId}/scenarios` and submits/retries
choices with immediate predefined feedback through
`PUT /api/modules/{moduleId}/lessons/{lessonId}/scenarios/{scenarioId}/response`;
the saved answer advances module progress in the same transaction. Any valid
answer counts; scenarios without options are excluded. Existing completed records
remain completed. Both activity writers acquire the same teacher lock first.
See the [MOD-02 contract](mod-02-contract.md) and [MOD-03 contract](mod-03-contract.md)
for schema compatibility, image/ordering and option/feedback fields, approved lesson
and scenario integration, and proposed pathway mapping.

## Local execution and verification

Frontend commands run inside `frontend/`:

```bash
npm ci
npm run dev
npm run lint
npm run build
node --test tests/account-features.test.js
```

Copy `frontend/.env.example` to a local `.env` when needed. `VITE_API_BASE_URL`
defaults to `http://localhost:8080`; all `VITE_` values are browser-visible.

Backend commands run inside `backend/`. PowerShell examples:

```powershell
.\mvnw.cmd spring-boot:run
.\mvnw.cmd "-Dspring.datasource.url=jdbc:h2:mem:aikademya-tests" "-Dspring.jpa.hibernate.ddl-auto=create-drop" test
```

In Git Bash, use `./mvnw` with the same arguments. The in-memory test override matters:
the default application configuration is file-backed H2, and the context-load test
otherwise inherits it. Development `ddl-auto=update` is not a production migration strategy.

Run the checks relevant to the change and record actual outcomes, including checks
not run. Compilation, server-rendered output, browser behavior and integrated API
behavior are separate evidence. Never report a blocked browser or missing backend
integration as verified. Documentation-only changes need link/content checks rather
than an application build unless an executable example or application behavior changes.
