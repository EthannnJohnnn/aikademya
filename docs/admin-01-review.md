# ADMIN-01 school dashboard: UI phase

Outcome: partially implemented. The school dashboard UI is ready for review and
screenshots. The integrated reporting feature is not complete.

- Issue: [#32](https://github.com/EthannnJohnnn/aikademya/issues/32)
- ClickUp: [ADMIN-01](https://app.clickup.com/t/1300440000010246/14yqt4488r5)
- Owner: Ethan John Montejo; reviewer: Cayl or Christian, pending assignment.
- Branch: `feature/32-school-dashboard`.
- Scope: UI first for the screenshot submission; no reporting backend or migration.

## Behavior and scope

The administrator route now has a school heading, four summary cards, teacher
progress table, name/email search, status filter, progress/name sorting, expandable
teacher snapshots, progress distribution and a shortcut to teachers not started.
Loading, empty, error/retry and no-search-results states are available for review.
The table scrolls horizontally on small screens inside its own region.

The populated view uses eight fictional teachers and a fictional school. A visible
sample-data notice remains on every preview state. Authentication uses the real
session backend and the existing Administrator route guard. Normal development
and production display an honest reporting-unavailable state, including when a
`preview` query parameter is supplied. The fixture is dynamically imported only
when both Vite development mode and the `school-demo` mode are enabled.

Registration, recovery placeholders, account, module and diagnostic behavior are
preserved. No endpoint, payload, database schema or authentication contract changed.

## Run and capture the preview

Use two Git Bash terminals. Use the existing disposable authentication fixture
instead of real teacher records. It uses an in-memory database.

```bash
# Terminal 1, from repository root
cd backend
./mvnw spring-boot:test-run "-Dspring-boot.test-run.main-class=com.csit321g3.tres.AuthBrowserApplication"

# Terminal 2, from repository root
cd frontend
npm run dev:school-demo -- --host localhost --port 5173 --strictPort
```

Open `http://localhost:5173/admin/dashboard` and sign in with the disposable
administrator fixture. Its test-only credentials are defined in
[AuthBrowserApplication.java](../backend/src/test/java/com/csit321g3/tres/AuthBrowserApplication.java).
Use the same hostname for frontend and backend so session cookies work.

Capture the populated dashboard, an expanded teacher snapshot and relevant empty
or error states. Expand **Preview states** to select a display state; keep the
sample-data notice visible in submitted screenshots. These are implemented UI
screens with fictional records, not evidence of completed live reporting.

Stop each terminal with Ctrl+C when finished. Use `npm run dev` for normal mode.

## Verification on 5 December 2026

| Command or scenario | Environment | Actual result / limitation |
| --- | --- | --- |
| `npm run lint` | `frontend` | Pass; one existing `react(set-state-in-effect)` warning in AccountSettingsPage.jsx. |
| `npm run build` | `frontend` | Pass; 127 modules transformed. |
| `node --test --test-concurrency=1 tests/account-features.test.js tests/diagnostic-questionnaire.test.js tests/module-catalog.test.js tests/role-navigation.test.js tests/school-dashboard.test.js` | `frontend` | Pass; 26 tests, zero failures. Includes role guards, API clients, dashboard calculations, search/filter rules, rendering and normal-mode preview isolation. |
| `rg -l 'Mapag-asa Demo School\|andrea@example.com\|Gabriel Torres' dist` | `frontend`, after production build | No matches; fictional school records absent from production output. |
| Administrator sign-in and logout | Chrome, disposable backend + school-demo | Pass; real session opens school dashboard; logout returns to login. |
| Search, no matches, clear filters, status shortcut, sort and teacher details | Chrome, school-demo | Pass; matching rows, counts and expanded snapshots observed. |
| Empty, loading, error and retry | Chrome, school-demo | Pass; explicit states observed and retry returns to populated preview. These are simulated UI states, not reporting API failures. |
| Desktop visual inspection | Chrome, default viewport | Pass; dashboard screenshot inspected. |
| Narrow-screen layout | Chrome viewport override requested at 390 x 844; actual width reported 434 CSS px | DOM dimensions pass after overflow fix: document width 417, viewport 434. Mobile screenshot capture timed out; visual mobile verification remains incomplete. Override reset. |
| Persisted school reporting and cross-school API denial | No reporting endpoint/contract yet | Blocked; not implemented or claimed verified. |
| Backend regression suite | Backend source unchanged | Not run for this UI change; disposable backend compiled and started for browser sign-in. |

Automated rendering checks do not replace browser testing. Existing role tests
verify teacher denial and unauthenticated protection; those scenarios were not
repeated manually in this UI phase.

## Files and integration handoff

- `frontend/src/features/school/`: page, scoped styles, overview, fixture and UI calculations.
- `frontend/tests/school-dashboard.test.js`: calculations, filters, markup, preview isolation and states.
- Shared files: `frontend/src/app/App.jsx`, `frontend/package.json`,
  `frontend/tests/role-navigation.test.js`, `frontend/README.md`, `docs/architecture.md`.
- No new dependencies. No backend or shared authentication changes.

Ethan's follow-up under #32 is to agree on school-scoped API responses and progress
semantics with PROG-01, then connect persisted teacher data and verify server-side
administrator access and cross-school denial. Current preview rules are provisional:
completion is rounded completed/assigned modules; average completion is the rounded
mean of teacher percentages; zero assigned modules display as not started. The
current ModuleProgress entity does not yet provide those completion fields.

Keep issue #32 and the full ClickUp task open. Record the UI phase as ready for
review/screenshots; use `Refs #32`, not `Closes #32`.

## Suggested PR text

Title: `feat(ui): add school dashboard preview and teacher progress views`

Purpose: Replace the administrator dashboard placeholder with a responsive school
overview and development-only fictional data preview for the UI submission.

Traceability: Refs #32; owner Ethan; reviewer Cayl or Christian pending assignment;
use the ClickUp link above.

Included: summary cards, teacher search/filter/sort, details, alternate states and
checks listed above. Deferred: persisted reporting, agreed progress rules and
school-scoped backend authorization. Status: frontend UI only, backend pending.

Attach actual screenshots and the verification results above. Review the diff
before checking the PR template's author-review boxes. Local commits are created
for this task; no push or PR publication is part of this work.
