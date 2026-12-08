# PROG-02 implementation and verification

Issue: [#34](https://github.com/EthannnJohnnn/aikademya/issues/34).
ClickUp: https://app.clickup.com/t/1300440000010246/14yqt4488r7
Owner: Ethan. Peer review: Cayl or Christian, pending.
Branch: `feature/34-certificate-page`. Verified 7 December 2026.

## Outcome and scope

Implemented the [approved module-award policy](prog-02-contract.md): a Teacher
can request one certificate for each module recorded as Completed. The server
checks current identity/roles and persisted progress. First issuance freezes the
entered name, module title, server UTC date/time and UUID. Subsequent requests,
reloads and downloads retain those fields. The UI and PDF disclose that this is
self-reported progress, not independently verified proficiency.

The Teacher page handles loading, empty, ineligible, eligible, issued and error
states. It validates the recipient name, warns that it is permanent, disables
pending actions, refreshes status and downloads the authenticated PDF response.
Administrator-only, missing-role, anonymous and foreign-account access is denied.
Legacy certificate records remain intact and are not presented as new awards.

## Files and shared boundaries

- `backend/.../TeacherCertificateController.java`, DTOs and services: own-user
  eligibility, repeat-safe issuance, retrieval and PDF generation.
- Certificate entity/repository and UserRepository: nullable award snapshots,
  unique teacher/module award constraint and transactional issuance lock.
- Shared AuthSecurityConfig: protected API and credentialed CORS for the new
  routes; previous legacy CRUD restriction remains in place.
- Backend POM and resources/fonts: PDFBox plus licensed Noto Sans font.
- `frontend/src/features/certificates/`: real API and page integration.
- Shared `frontend/src/lib/apiClient.js`: optional PDF response handling;
  existing JSON behavior retained and account tests passed.
- Architecture, frontend README, contract and this review: current behavior,
  schema impact, integration limits and evidence. Registration/recovery,
  diagnostic, school dashboard and the separate PROG-01 feature are preserved.

## Verification

| Command / scenario | Environment | Result / evidence |
| --- | --- | --- |
| `.\mvnw.cmd "-Dspring.datasource.url=jdbc:h2:mem:aikademya-tests" "-Dspring.jpa.hibernate.ddl-auto=create-drop" test` | backend, disposable H2 | Pass: 38 tests, zero failures/errors/skips. Includes certificate legacy-access, API/PDF and old-schema upgrade tests. |
| `node --test --test-concurrency=1 tests/certificate-page.test.js tests/role-navigation.test.js tests/account-features.test.js` | frontend | Pass: 22 tests. |
| `npm run lint` | frontend | Pass; existing AccountSettingsPage set-state-in-effect warning remains. |
| `npm run build` | frontend | Pass. |
| Blank/long/unsupported recipient input, missing/not-completed module, duplicate progress | MockMvc/H2 | Pass: invalid awards rejected, Completed precedence consistent with ADMIN-01. |
| Concurrent first issuance and repeat after name/title/progress change | Backend integration | Pass: one saved award; exact snapshot retained. Initial test caught timestamp precision drift; issuance now uses database-compatible microsecond precision. |
| Foreign, legacy, anonymous, revoked-role and Administrator-only reads; CSRF; CORS | Backend integration | Pass: correct 401/403/404, POST requires CSRF, only configured origins allowed. |
| Upgrade schema with two old certificates for the same user | H2 Hibernate update test | Pass: legacy rows retained with nullable award fields; unique constraint rejects duplicate new teacher/module awards. |
| Accented names, long names and long titles; extracted fields/date/UUID | PDFBox integration tests + rendered PNGs | Pass: one readable page; inspected normal and long examples. |
| Direct `/certificates` to login and return; required name; issue and reload; ineligible teacher, empty account, admin denial, logout | Chrome; real disposable backend on 8081, frontend on 5174 | Pass. No production mock session or local persistent database used. |
| Authenticated PDF HTTP request and attachment headers | Running disposable backend, Python cookie-session request | Pass: application/pdf, attachment, no-store, PDF bytes. Poppler-rendered live response visually matched the browser's saved name/title/date/UUID. |
| Browser Download PDF control | Chrome | Clicked without displayed error. Download-event wait timed out; browser file-save completion was not independently confirmed. Browser downloads page was unavailable to automation. API/PDF verification above is separate evidence. |
| Desktop layout | Chrome | Pass, visually inspected. |
| Narrow viewport | Chrome | Blocked: requested 390 x 844 override did not apply (reported width 1646). Override reset. Human mobile check remains. |
| `git diff --check` | repository | Pass. |

Test-only PDFs and logs are under ignored `backend/target/`, not committed.
The backend browser fixture is SchoolDashboardBrowserApplication; it seeds only
disposable H2 and is unchanged by this feature. Temporary servers are stopped
after checks.

## Integration and next steps

Implementation is ready for peer review under the approved policy. Ethan should
check one browser PDF save and a narrow/mobile layout, then request Cayl or
Christian's review before merging and closing the task. No external issue or
ClickUp status has been changed by this work.

Automatic lesson/activity completion remains separate PROG-01/MOD integration.
This approval does not claim that work is complete. Future stronger eligibility
rules need a new agreement. The Noto Sans font supports common Latin names and
accents but not every writing system; unsupported text is rejected before an
award is stored. PostgreSQL/MySQL migration is not included.

## Suggested Git / PR text

Title: `feat(certificate): issue module certificates and download saved awards`

Use `Refs #34` while review and the two manual checks above remain pending;
change to `Closes #34` when the agreed criteria and verification are accepted.
Explain the approved self-reported completion basis in the PR. No email,
signature, public verification, assessment scoring or administrator issuance is
included. Local commits are authorized; pushing and opening a PR are not.
