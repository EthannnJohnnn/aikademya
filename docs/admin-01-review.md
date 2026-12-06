# ADMIN-01 implementation and verification

Outcome: integrated school dashboard implemented locally, ready for peer review.
Task: [#32](https://github.com/EthannnJohnnn/aikademya/issues/32).
ClickUp: [ADMIN-01](https://app.clickup.com/t/1300440000010246/14yqt4488r5).
Owner: Ethan John Montejo. Reviewer: Cayl or Christian, pending assignment.
Branch: `feature/32-school-dashboard`. Verified on 5 December 2026.

## Behavior and scope

Normal development and production now fetch persisted school data using real
session authentication. The server derives school access from current assignments.
The dashboard shows teacher counts, learning started, average module completion,
completed teachers, searchable/filterable rows and progress details. It supports
refresh, loading, empty and readable error states. A zero-completion teacher with
an IN_PROGRESS module is correctly shown as In progress.

Teachers are identified by email because the User entity has no name field.
Existing progress rows have no inferred completion: null status means Not started.
Ethan approved the persisted NOT_STARTED / IN_PROGRESS / COMPLETED status model.
No frontend mock is used by the normal app. The separate, labeled school-demo
mode is retained for development only.

Read the [API, metrics, authorization and schema contract](admin-01-contract.md).
The reporting endpoint and its underlying module-progress CRUD are scoped. Legacy
user/role/school management HTTP endpoints are blocked to prevent changing the
assignments that authorize reporting. This compatibility change is deliberate;
registration and login remain available through their dedicated endpoints.
No teacher-account editing or content management UI was added.

## Verification

| Command or scenario | Environment | Actual result |
| --- | --- | --- |
| `npm run lint` | frontend | Pass; existing AccountSettingsPage set-state-in-effect warning remains. |
| `npm run build` | frontend | Pass. |
| `node --test --test-concurrency=1 tests/account-features.test.js tests/diagnostic-questionnaire.test.js tests/module-catalog.test.js tests/role-navigation.test.js tests/school-dashboard.test.js` | frontend | Pass: 29 tests, zero failures. |
| `./mvnw "-Dspring.datasource.url=jdbc:h2:mem:admin01-final" "-Dspring.jpa.hibernate.ddl-auto=create-drop" test` | backend, isolated H2 | Pass: 28 tests, zero failures/errors/skips; 8 school reporting/access tests. PowerShell used mvnw.cmd. |
| School isolation, changed school, revoked role, deleted identity | MockMvc + actual JPA persistence and real session login | Pass. Cross-school query selectors rejected; foreign progress reads denied. |
| Legacy links, duplicate links, zero-link teachers | Isolated H2 | Pass. No assumed completion; distinct module counts and status aggregation verified. |
| Progress create/update/delete and dashboard reread | Isolated H2 | Pass. Changes persist and affect reports; own-teacher and CSRF checks enforced. |
| Identity-management bypass | MockMvc with Spring Security filters | Pass. User/role/school CRUD cannot grant access or rewrite school scope. |
| Administrator login, refresh/reload, search and expanded details | Chrome + normal Vite app + isolated live backend | Pass. 3 teachers, 2 started, 33% average, 1 completed, 67% participation matched fixture records. |
| Empty school and missing-school administrator | Chrome + live backend | Pass. Empty view and real 403 explanation observed. |
| Teacher direct URL / anonymous direct URL | Chrome + live backend | Pass. Access denied / redirected to login. |
| Desktop and mobile layout | Chrome | Pass. Screens visually inspected. Requested 390 x 844 override reported 434 CSS px; document width 417, contained table scroll width 375. Override reset. |

No file-backed development database or real personal records were used for checks.
Browser records were fictional data persisted in an isolated H2 database and read
through the real API, not frontend fixtures. Automated checks cover failure handling;
manual error verification used a genuine denied school assignment.

## Run the integrated test environment

Use two Git Bash terminals from the repository root:

```bash
# Terminal 1
cd backend
./mvnw spring-boot:test-run "-Dspring-boot.run.main-class=com.csit321g3.tres.SchoolDashboardBrowserApplication"

# Terminal 2
cd frontend
VITE_API_BASE_URL=http://localhost:8081 npm run dev -- --host localhost --port 5174 --strictPort
```

Open `http://localhost:5174/admin/dashboard`. Test-only accounts and credentials
are defined in [SchoolDashboardBrowserApplication.java](../backend/src/test/java/com/csit321g3/tres/SchoolDashboardBrowserApplication.java).
This fixture binds to loopback, uses an in-memory database and never enters the
production artifact. Stop each terminal with Ctrl+C when finished.

For normal local data, run the standard backend on 8080 and frontend on 5173.
The signed-in account needs the Administrator role and a school assignment in the
database. Do not expect a new teacher registration to have administrator access.

## Files and handoff

- Backend: dashboard controller/DTO/service, current-assignment access service,
  school-filtered repositories, persisted progress fields, progress CRUD access rules,
  security configuration, integration tests and disposable browser launcher.
- Frontend: school API client/validation, live loading/error/refresh behavior,
  persisted progress calculations, identity/timestamp display, tests and scoped CSS.
- Shared interfaces changed: AuthSecurityConfig, UserRepository, ModuleProgress
  entity/request/response/repository/service/controller, frontend README and architecture.
- Registration, recovery placeholders, account and learning feature UI are preserved.
- No dependency upgrades, production seeds or database resets.

The code is ready for review, not yet merged. Keep ClickUp in For Review after a
PR is opened; close the task after review and merge. PROG-01 can consume the stored
progress contract; automatic lesson-to-progress updates remain with learning tasks.
Other legacy CRUD access policies are not claimed as secured by this feature.

The earlier three UI commits remain intact. Integration changes are uncommitted;
no additional commit, push, PR, issue update or ClickUp update was performed.

Suggested commit/PR title: `feat(progress): integrate school dashboard and scoped reporting`
Use the repository PR template, link this verification record, identify the
management-API compatibility change, and use `Closes #32` when submitting the
complete reviewed scope. Do not check author-review boxes until the diff has
been inspected by the human author.
