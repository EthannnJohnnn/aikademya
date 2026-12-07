# PROG-02 first checkpoint

Historical checkpoint. The later [approved module certificate contract](prog-02-contract.md)
supersedes the pending decisions and UI-only limitations below.

Task: [Certificate Page, issue #34](https://github.com/EthannnJohnnn/aikademya/issues/34).
ClickUp: https://app.clickup.com/t/1300440000010246/14yqt4488r7
Owner: Ethan. Reviewer: Cayl or Christian, pending.
Branch: `feature/34-certificate-page`; starting commit: `b24992e`.

## Scope of this checkpoint

The user requested a partial implementation and local commit on 7 December 2026.
This checkpoint adds the `/certificates` page, Teacher navigation, existing
session/role guards and permitted login return, a clear unavailable state,
disabled PDF download and links back to learning. Both-role users may access it;
Administrator-only users may not. No client-side progress implies eligibility.

This is a UI foundation, not a claim that half the acceptance criteria are met.
It deliberately does not display an issued certificate, claim the user is
ineligible, call the legacy API, generate a PDF, or simulate authentication.
It leaves the existing teacher dashboard intact for the separate PROG-01 PR.

## Findings and agreed scope

Issue #34 includes server eligibility, issuance/retrieval, certificate display,
PDF download, duplicate prevention, owner-only access and request states.
Public verification, email delivery, digital signatures and administrator
certificate editing are excluded.

The current Certificate entity has Integer certificateId, a User association,
and unique verificationCode. It has no award/module/program identity, recipient
snapshot, training title or issuance date. User has email but no recipient name.
Existing CRUD accepts caller-supplied userId/verificationCode and returns entities;
it has no owner/eligibility enforcement. It must not be used as the teacher
certificate API. Frontend route guards do not secure those legacy HTTP endpoints.
The backend is unchanged by this UI checkpoint; that existing access gap remains.

ADMIN-01 progress is explicitly self-reported module status, not certificate
eligibility. Distinct completed / tracked module count cannot establish program
completion: untracked required modules would be absent from its denominator.
PROG-01 (#33 / PR #42) is not included in this checkout's starting commit;
its lesson/activity completion integration also remains pending.

## Decisions required before the next implementation

| Decision | Current agreement / next action |
| --- | --- |
| Award unit | Undecided: individual module or defined program. Ethan/team must choose. |
| Eligibility | No approved completion/assessment rule, required activity set or threshold. Agree with Cayl's learning integration; do not derive from 100% tracked progress alone. |
| Recipient | Required by issue, but source/name capture and immutable display text need agreement; do not substitute an email as an approved recipient name. |
| Training title | Required by issue; source and snapshot/version policy depend on award unit. |
| Issuance | Agree when issuance happens, award identity, repeat-request behavior and treatment of existing legacy rows. |
| Dates/identifier | Issue requires issuance date and identifier; decide server-generated timestamp/identifier contract and whether existing verificationCode is suitable. |
| API/security | Agree current-user eligibility/read/issue/download endpoints and DTOs; enforce identity on the server, secure legacy routes, and avoid granting arbitrary issuance. No proposed endpoint is implemented here. |
| PDF | Agree server generation approach and needed dependency, then ensure persisted fields match UI/PDF. Browser print is not implemented as a substitute. |

Ethan owns PROG-02. Coordinate completion facts with Cayl (MOD-02/MOD-03) and
assessment facts with Christian only if the agreed eligibility rules use them.
No teammate was contacted or reassigned by this work.

## Remaining delivery

1. Agree the decisions above and record the contract.
2. Implement server eligibility and owner-only access, safe schema additions,
   repeat-safe issuance and retrieval; verify existing-data upgrades.
3. Connect the page to real loading/error/missing/ineligible/issued states and
   remaining requirements, then add matching PDF download.
4. Test cross-user access, repeats, data persistence, long recipient names and
   PDF readability; complete peer review before closing #34.

Use `Refs #34` for partial work; leave GitHub/ClickUp open. No migration, API,
dependency or backend configuration changed in this checkpoint.

## Files and shared boundaries

- `frontend/src/features/certificates/pages/`: page and scoped responsive styles.
- Shared `App.jsx` and `roleAccess.js`: guarded route and navigation only.
- `frontend/tests/certificate-page.test.js`: truthful availability, role access,
  disabled download and login-return behavior; existing role tests updated.
- Architecture and frontend README: identify this as UI-only pending integration.

## Verification

| Check | Environment | Actual result |
| --- | --- | --- |
| `node --test --test-concurrency=1 tests/certificate-page.test.js tests/role-navigation.test.js tests/account-features.test.js` | frontend | Pass: 19 tests. The earlier parallel run passed assertions but emitted Vite cache/port warnings; sequential rerun passed without those errors. |
| `npm run lint` | frontend | Pass; pre-existing AccountSettingsPage set-state-in-effect warning remains. |
| `npm run build` | frontend | Pass; production bundle built. |
| Direct certificate URL, login return, disabled PDF action, dashboard/module links, logout | Chrome, disposable H2/session fixture on 8081 and frontend on 5174 | Pass with a real test teacher session; no production mock session or local database used. |
| Desktop and narrow responsive layout | Chrome | Pass, visually inspected. Requested 390 x 844 override reported 434 CSS px, document width 417; no horizontal overflow. Viewport reset. |
| `git diff --check` and staged diff inspection | repository | Pass. Only this checkpoint's files included. |
| Backend eligibility/issuance, owner-only certificate access and PDF download/matching | Not implemented | Not run; remain next-stage work. |

Browser servers used the existing SchoolDashboardBrowserApplication test fixture.
It never seeds the normal file-backed H2 database. The certificate page itself
does not request certificate data. These checks verify UI navigation, not award
eligibility or legacy certificate API security.

## Git handoff

Local commit title: `feat(certificate): add protected certificate page foundation`
PR reference when ready: `Refs #34`. No push, PR, merge or external task update
is authorized or performed by this checkpoint.

## Follow-up: legacy certificate access restriction

On 7 December 2026 the user authorized continuing with local commits.
Before adding an issuance policy, `/api/certificates` and its child routes are
now denied through Spring Security. The old unscoped CRUD accepted arbitrary
owner IDs and verification codes; it cannot safely be the issuance entry point.
This intentionally removes HTTP access for all roles, including Administrator,
until an owner-scoped award flow is implemented. No records are deleted or
changed. The controllers/services remain available internally but are not a
supported browser/API certificate workflow.

Verification: `.\mvnw.cmd "-Dtest=CertificateLegacyAccessTest" test` in backend
passed (1 test, isolated H2). Anonymous reads return 401; authenticated Teacher
and Administrator reads/writes return 403, including mutations with valid CSRF.
No eligibility rules, certificate issuance or PDF functionality are claimed by
this security fix. The award-unit/recipient decisions above are still pending.
