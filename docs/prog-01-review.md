# PROG-01 dashboard handoff

Outcome: implemented approved dashboard scope; issue #33 remains partially delivered.
Branch: `feature/33-teacher-progress-dashboard`, based on `0360015` (merged ADMIN-01).
Verified on 7 December 2026. Owner: Ethan. Reviewer: Cayl or Christian, pending.

## Behavior and scope

Resumed the existing uncommitted work after Ethan confirmed it was the interrupted
prior implementation. The teacher dashboard now reads real persisted own-module
progress with NOT_STARTED / IN_PROGRESS / COMPLETED states, rounded completion,
module links, refresh, loading, empty and safe retry/error handling. Roles and
identity are checked server-side; both-role users see only their own records.
Historical duplicate module links are displayed and counted once.

The [contract](prog-01-contract.md) records the explicitly approved partial scope.
No lesson/scenario UI, activity event protocol, certificate generation, production
seed data or schema changes were added. Registration, recovery and account work
are preserved. Existing progress mutation APIs are reused unchanged.

## Files

- Backend TeacherProgressController/Response/Service: own-module read endpoint.
- TeacherProgressIntegrationTest: actual sessions, reads, repeated persisted
  module updates, current-role enforcement, foreign-owner rejection and CORS.
- Frontend `features/progress/`: API validation, scoped page/styles, summary and
  recorded module cards; `tests/teacher-progress.test.js` covers its contract/UI.
- Shared files: DashboardPage delegates to the progress page; test-only
  SchoolDashboardBrowserApplication permits the additional 127.0.0.1 frontend
  origin; architecture and frontend README describe the updated dashboard.

## Verification

| Check | Environment | Result / evidence |
| --- | --- | --- |
| `node --test tests/teacher-progress.test.js tests/role-navigation.test.js tests/account-features.test.js` | frontend | Pass: 22 tests. Vite emitted HMR port-in-use warnings; assertions and exit status passed. |
| `npm run lint` | frontend | Pass, exit 0. Existing AccountSettingsPage set-state-in-effect warning remains. |
| `npm run build` | frontend | Pass, production bundle built. |
| `.\mvnw.cmd "-Dspring.datasource.url=jdbc:h2:mem:prog01-check" "-Dspring.jpa.hibernate.ddl-auto=create-drop" "-Dtest=TeacherProgressIntegrationTest,SchoolDashboardIntegrationTest" test` | backend, disposable H2 | Pass: 12 tests, no failures/errors/skips. Initial sandbox Maven-cache failure resolved by permitted rerun. |
| Login, complete/in-progress/empty dashboards, refresh, reload, module link, logout/account switch | Chrome, real API on 8081, test Vite on 5174, disposable school browser fixture | Pass. Completed teacher showed 100% (1/1), second teacher In progress with 0% (0/1), empty teacher 0/0. Module link opened real detail. No mock sessions used. |
| Desktop and 390 x 844 layout | Chrome | Pass, visually inspected summary/cards/links. Narrow viewport 390 CSS px, document scroll width 375; no horizontal overflow. Temporary viewport reset. |
| Error/retry rendering and API failures | Frontend automated tests | Pass. Live browser server-failure/retry scenario not run. |
| Refresh/new-login persistence and repeated same-module completion PUT | Backend integration tests | Pass; persisted completion remains and no-op update preserves timestamp. This is not an activity-event integration test. |
| Lesson/scenario completion producer and repeated activity events | MOD-02 / MOD-03 dependency | Not run: producer and activity contract are absent. Follow-up with Cayl remains. |

Initial sandbox frontend was unreachable from Chrome. Verification succeeded with
the loopback-only server outside the sandbox at `http://127.0.0.1:5174` and
`VITE_API_BASE_URL=http://127.0.0.1:8081`. Test fixtures are defined in
SchoolDashboardBrowserApplication; they use an isolated in-memory database,
never the file-backed development database. No real user data was used.

## Integration and next owner

- Ethan: inspect the diff, publish when ready and request peer review.
- Cayl and Ethan: agree completion-event identity, rules and repeat handling,
  connect MOD-02/MOD-03, then verify live updates to the dashboard.
- Keep issue #33 and its ClickUp task open for the remaining integration criteria.
  Use `Refs #33` for this dashboard delivery.
- No commit, push, PR creation, merge or external task update was performed.

## Suggested Git text

Commit / PR title: `feat(progress): add teacher progress dashboard`

Suggested PR body:

```markdown
## Purpose and result

Teachers can view their persisted module progress, completion summary and module
links on /dashboard. The backend scopes retrieval to the authenticated teacher.

## Traceability

- GitHub issue: Refs #33
- ClickUp: https://app.clickup.com/t/1300440000010246/14yqt4488rc
- Owner: Ethan John Montejo
- Peer reviewer: Cayl or Christian (pending)

## Scope

- Included: own-module endpoint, recorded status/percentage display, module
  navigation, refresh/loading/empty/error handling and tests/docs.
- Deferred: automatic lesson/scenario completion and activity-event idempotency,
  pending the agreed MOD-02/MOD-03 contract and producers.

## Verification

- 22 frontend tests and 12 backend integration tests passed.
- Lint passed with an existing account-page warning; build passed.
- Real-session desktop/mobile browser checks passed for recorded progress,
  refresh/reload, module navigation, logout and empty state.
- Details and limitations: docs/prog-01-review.md.

## Integration and handoff

- Dashboard and own-module reads integrated with ADMIN-01 persisted statuses.
- New read contract: GET /api/module-progress/mine; docs/prog-01-contract.md.
- Issue #33 remains open for automatic learning-activity integration with Cayl.

## Review checklist

- [ ] Scope and remaining issue criteria reviewed.
- [ ] Verification evidence and limitations reviewed.
- [ ] Shared interfaces/docs checked.
- [ ] Diff inspected for unrelated changes, secrets and personal data.
- [ ] Human author verified AI-assisted work.
```
