# AUTH-03 implementation and handoff

- Issue: [#31](https://github.com/EthannnJohnnn/aikademya/issues/31)
- ClickUp: [AUTH-03](https://app.clickup.com/t/1300440000010246/14yqt4488r2)
- Owner: Ethan John Montejo. Peer reviewer: Cayl or Christian, pending selection.
- Branch: `feature/31-role-based-navigation`, fast-forwarded to main `884f1cc` (registration PR #30 and module catalog PR #36 included).
- Verification date: 2026-11-30. Changes are uncommitted.

## Behavior and scope

The owner confirmed the role/route mapping during implementation:

| Session roles | Navigation and permitted pages | Default destination |
| --- | --- | --- |
| `Teacher` | Teacher Dashboard, Diagnostic, Learning Modules, Account Settings | `/dashboard` |
| `Administrator` | School Dashboard, Account Settings | `/admin/dashboard` |
| Both | Both dashboards, Diagnostic, Learning Modules, Account Settings | `/admin/dashboard` |
| Missing or unsupported | Access-denied guidance and logout | `/access-denied` |

Role names are exact strings from the verified server session. The administrator
dashboard is explicitly a placeholder, not completed ADMIN-01 functionality.
Login restores a requested URL only when its path is implemented and permitted
for that user; otherwise it uses the role default. Direct cross-role URLs show
access denied. The existing session guard handles unauthenticated redirects and
loading before role checks run. No fake sessions, browser role selectors, or new
production endpoints were added.

## Files and shared changes

- `frontend/src/features/auth/lib/roleAccess.js`: shared route/role policy and safe login destinations.
- `frontend/src/routes/RoleRoute.jsx`: role checks beneath the existing session guard.
- `frontend/src/features/auth/pages/AccessDeniedPage.jsx`: denial guidance with a permitted return link.
- `frontend/src/features/auth/pages/LoginPage.jsx`: select destination using the verified login result.
- `frontend/src/app/App.jsx`: nest role-protected routes and add the administrator placeholder.
- `frontend/src/layouts/DashboardLayout.jsx`: role-aware links and brand destination; retain logout behavior.
- `frontend/tests/role-navigation.test.js`: role matrix, denied routes, safe return paths, loading and placeholder checks.
- `backend/src/test/java/com/csit321g3/tres/AuthBrowserApplication.java`: disposable role fixtures for real-session checks; production backend behavior unchanged.
- `frontend/README.md`, `docs/architecture.md`: mapping and integration boundaries.

Shared route/login conflicts were resolved against merged registration and module catalog code.
Registration is implemented; recovery remains placeholders. Teachers (including users
with both roles) can access `/modules` and `/modules/:moduleId`, and return to a numeric
module ID after login, preserving query strings and fragments. Administrator-only
accounts cannot access these teacher routes. The browser fixture reuses the Teacher
role initialized by registration instead of creating a duplicate. Christian's diagnostic
implementation and unrelated account work were preserved.

## Verification after integrating main

| Check | Environment | Result / evidence |
| --- | --- | --- |
| `npm run lint` | `frontend/` | Pass, no errors; existing AccountSettingsPage set-state-in-effect warning |
| `npm run build` | `frontend/` | Pass |
| `node --test tests/account-features.test.js tests/diagnostic-questionnaire.test.js tests/module-catalog.test.js tests/role-navigation.test.js` | `frontend/` | Pass, 21/21; non-fatal test HMR port warnings |
| `.\mvnw.cmd "-Dspring.datasource.url=jdbc:h2:mem:auth03-integrated" "-Dspring.jpa.hibernate.ddl-auto=create-drop" "-Dspring.jpa.show-sql=false" test` | `backend/`, isolated H2 | Pass, 20/20; includes registration and auth tests. PR #36 supplies the fix to the session-ID test fixture; the earlier failure is resolved. |
| `git diff --check`; `git ls-files -u` | Repository root | Pass: no whitespace errors or unresolved conflicts |
| Register new teacher, sign in, browse catalog | Chrome with real backend and disposable H2 | Pass: registration success, teacher dashboard/navigation, catalog empty state |
| Requested module URL through login and refresh | Same | Pass: `/modules/7?source=pathway#details` retained; correct missing-module message for empty fixture database |
| Teacher opens administrator URL | Same | Pass: access denied |
| Administrator login from requested module URL | Same | Pass: administrator destination chosen; module link absent; direct module URL denied |
| Logout | Same | Pass: returned to login |

Prior AUTH-03 browser verification also covered both-role and no-role accounts,
administrator refresh, and recovery placeholders. Those cases remain covered by the
passing automated route matrix. Populated catalog cards/details are covered by the
module/API tests, not by this empty-database browser walkthrough. Screenshot capture
previously timed out; visual desktop/mobile screenshot approval remains unavailable.
Diagnostic data submission and account API integration are outside this task.

Browser checks used real registration/login/session APIs; no mock authentication.
Persistent local database contents were not used. Verification servers were stopped.

## Integration and next owner

- Frontend navigation is implemented. Guards do not authorize backend APIs.
- Ethan: use `/admin/dashboard` for ADMIN-01, replacing its placeholder in that task.
- Cayl: preserve role guards when adding future module/content navigation.
- Registration and module catalog integration checks are complete locally.
- Peer review and merge remain pending; do not mark the issue/ClickUp Done yet.

## Suggested Git text

Commit and PR title: `feat(auth): add role-based navigation and route guards`

PR summary: Teachers and administrators now receive navigation and login destinations
based on their verified session roles. Direct cross-role routes show access denied;
the school dashboard remains a placeholder for ADMIN-01. Include the verification
results above and link `Closes #31` once the author accepts the completed scope and evidence.

The feature branch was fast-forwarded to existing main commit `884f1cc`; no new
branch commit, push, PR, or external status update was created. All AUTH-03 changes
remain unstaged/uncommitted. A pre-integration backup is retained under
`backend/target/auth03-integration-backup/` (ignored by Git), plus the stash named
`AUTH-03 local changes before main integration`. Do not reapply that stash: its
changes are already integrated into the working tree.
