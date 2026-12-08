# PROG-01 scenario integration handoff

Outcome: agreed lesson/scenario progress integration implemented locally on
8 December 2026. Review and merge are pending.

- Task: [PROG-01 #33](https://github.com/EthannnJohnnn/aikademya/issues/33).
- ClickUp: https://app.clickup.com/t/1300440000010246/14yqt4488rc
- Branch: `codex/33-scenario-progress-integration`, based on `origin/main` at
  `6d92dcf`, which includes MOD-03 PR #48, lesson integration #46 and certificates #45.
- Owner: Ethan. Suggested peer reviewer: Cayl; no approval or assignment claimed.

## Behavior and scope

Ethan explicitly approved this rule in chat: a module requires all lessons and
an answer to every interactive scenario. Any valid option counts, including a
non-recommended answer. Scenarios without published choices are excluded.
Existing completed modules and issued certificates stay completed.

Lesson marks and scenario answers now use the same transactional aggregation
service and teacher lock. An answer can start progress before lessons are marked;
neither type of activity substitutes for the other. The last required activity
advances the module to COMPLETED, regardless of submission order. Repeated answers
do not create duplicate progress; changing an answer still returns Cayl's feedback.
Identical retries preserve the recorded answer timestamp. Startup reconciliation
includes old scenario-only responses as well as lesson marks.

Both dashboards read the updated status on load/refresh. Certificate eligibility
uses the same saved status. The lesson viewer explains the combined rule while
keeping its lesson-only progress bar accurately labeled. No new endpoints, schema,
dependencies, scoring thresholds, authentication behavior or diagnostic rules.

## Files and shared interfaces

- `LessonProgressService`: aggregate required lessons and interactive scenarios.
- `ScenarioActivityService`: lock teacher first, persist answer and progress together.
- `ScenarioRepository`, `ScenarioResponseRepository`: requirement/answer queries and
  paged existing-response lookup.
- `LessonProgressReconciliation`: include existing scenario responses.
- `LessonProgressIntegrationTest`, `ScenarioActivityIntegrationTest`: integration,
  concurrency, retry, isolation, rollback and certificate checks.
- `LessonViewer.jsx`, `lesson-viewer.test.js`: explain the rule in the existing viewer.
- `ScenarioProgressBrowserApplication`: repeatable test-only, in-memory browser fixture.
- Shared contracts: PROG-01, MOD-02, MOD-03, architecture and frontend README.

## Verification

| Check | Environment | Actual result |
| --- | --- | --- |
| `.\mvnw.cmd "-Dspring.datasource.url=jdbc:h2:mem:scenario-progress-tests" "-Dspring.jpa.hibernate.ddl-auto=create-drop" test` | `backend/`, isolated H2 | **Pass: 73 tests**, zero failures/errors/skips |
| `node --test tests/*.test.js` | `frontend/` | **Pass: 55 tests** |
| `npm run lint` | `frontend/` | **Pass**, existing AccountSettingsPage warning |
| `npm run build` | `frontend/` | **Pass** |
| Real login, scenario submission, logout/relogin and dashboard reads | Spring Boot MockMvc, H2 | **Pass**, including non-recommended answers and another teacher's empty progress |
| Lessons first / scenarios first, two simultaneous final activities, retries and answer changes | Backend integration tests | **Pass**, one aggregate row and stable unchanged progress timestamp |
| Existing responses, unanswered requirements and scenarios without choices | Startup reconciliation tests | **Pass** |
| Injected aggregation failure | Backend integration test | **Pass**, scenario response and aggregate rolled back together |
| Certificate eligibility and existing award PDF after adding a scenario | Same integrated backend suite | **Pass** |
| `git diff --check` and local documentation links | Repository | **Pass** |
| Live browser check | Chrome, loopback frontend 5176/backend 8083, disposable H2; 8–9 December 2026 | **Pass**: lesson-only IN_PROGRESS, scenario answer enables COMPLETED and certificate eligibility, changed answer feedback, reload/new-login persistence and school reporting |

Local ignored logs: `backend/target/scenario-progress-tests.log` and
`backend/target/scenario-progress-frontend.log`. Automated API/session verification
is separate from the Chrome checks recorded below. PostgreSQL/MySQL were not tested.

## Browser evidence and delivery

The assistant performed the browser check at the user's request with real local
session cookies and API calls, using fictional accounts and a disposable module.
No production or persistent local database was used.

- After marking the only lesson complete while leaving its scenario unanswered,
  the teacher dashboard showed the test module IN_PROGRESS (1/2 overall modules,
  50%). Certificates showed the test module NOT ELIGIBLE YET. The school dashboard
  also showed that teacher at 1/2 modules, 50%, In progress.
- Selecting the non-recommended answer and submitting it displayed predefined
  corrective feedback. The dashboard then showed 2/2 modules, 100%, Completed;
  the test module's certificate became READY TO REQUEST.
- Reload restored the lesson and answer. Choosing the recommended answer changed
  feedback while retaining completion. The same-answer submit button was disabled;
  direct identical-request retry behavior is covered by the automated tests.
- After resuming on 9 December, the disposable environment was restarted and the
  lesson/answer flow repeated. Logout and a new teacher login preserved the saved
  answer and 2/2 Completed status. The school dashboard and its Refresh overview
  control showed the teacher at 2/2 modules, 100%, Completed; its completed-teacher
  count was 1. The test administrator was signed out afterward.
- Certificate issuance/PDF generation was covered by backend tests; this browser
  check verified eligibility only. Mobile layout was not separately tested.

Both disposable servers were stopped after verification. To reproduce, run
`./mvnw spring-boot:test-run -Dspring-boot.run.main-class=com.csit321g3.tres.ScenarioProgressBrowserApplication`
from `backend/` and `VITE_API_BASE_URL=http://localhost:8083 npm run dev -- --host 127.0.0.1 --port 5176 --strictPort`
from `frontend/` in Git Bash. Use the fictional accounts defined in the test-only
launcher; do not copy those accounts into a persistent database.

Optional repeat-check steps (already performed by the assistant):

Use a disposable teacher/module that is not already COMPLETED, with at least one
authored lesson and interactive scenario. Historical completions deliberately
stay complete and therefore cannot demonstrate the new completion gate.

1. Mark all its lessons complete, leaving a scenario unanswered. Refresh the
   teacher dashboard: IN_PROGRESS; a new certificate should not yet be eligible.
2. Submit any valid response to every scenario, including a non-recommended option.
   Refresh: module COMPLETED, school dashboard updated, certificate eligible.
3. Try another answer. Progress totals stay the same; feedback changes for the
   new answer. Reload/relogin preserves progress.

No scenario integration development remains under the approved rule. Cayl should
review the shared MOD-03 connection. After publishing, move ClickUp to For Review;
after approval/merge and checking the merged application, mark PROG-01 Done and
close #33. Do not close Cayl's separate MOD-03 task on his behalf.

Existing content-authoring and explicit module CRUD policies remain unchanged.
Content edits alone do not immediately recalculate incomplete progress; the next
activity or startup reconciliation does. Reverting this code restores lesson-only
aggregation and retains all saved records; issued certificates are not revoked.

## Git and PR handoff

No commit, push, PR, external comment or issue update was made. The old lesson
branch and its published commits were preserved. This is a new follow-up branch.

After reviewing the diff and verification evidence, run in Git Bash:

```bash
git branch --show-current
git diff
git add backend/src/main/java/com/csit321g3/tres/config/LessonProgressReconciliation.java backend/src/main/java/com/csit321g3/tres/repository/ScenarioRepository.java backend/src/main/java/com/csit321g3/tres/repository/ScenarioResponseRepository.java
git add backend/src/main/java/com/csit321g3/tres/service/LessonProgressService.java backend/src/main/java/com/csit321g3/tres/service/ScenarioActivityService.java
git add backend/src/test/java/com/csit321g3/tres/LessonProgressIntegrationTest.java backend/src/test/java/com/csit321g3/tres/ScenarioActivityIntegrationTest.java
git add backend/src/test/java/com/csit321g3/tres/ScenarioProgressBrowserApplication.java
git add frontend/src/features/modules/components/LessonViewer.jsx frontend/tests/lesson-viewer.test.js frontend/README.md
git add docs/architecture.md docs/mod-02-contract.md docs/mod-03-contract.md docs/prog-01-contract.md docs/prog-01-scenario-integration-review.md docs/prog-01-integration-review.md
git diff --cached --check
git diff --cached --stat
git commit -m "feat(progress): integrate scenario answers with module completion"
git push -u origin codex/33-scenario-progress-integration
```

PR title: `feat(progress): integrate scenario answers with module completion`

PR description:

```markdown
## Purpose and result

Connect MOD-03 scenario answers to PROG-01 module progress. Modules require all
lessons and an answer to every interactive scenario; any valid answer counts.
Scenarios without choices are excluded. Existing completion and certificates
are preserved. The lesson viewer explains the rule.

## Traceability

- GitHub issue: Closes #33
- ClickUp: https://app.clickup.com/t/1300440000010246/14yqt4488rc
- Owner: Ethan John Montejo
- Peer reviewer: Cayl or Christian, pending review

## Scope

- Included: atomic scenario/progress writes, shared activity locking, retry
  handling, reconciliation of existing answers, explanatory UI copy, tests/docs.
- Deferred within the approved PROG-01 scope: None.
- Diagnostic scoring, recommendation rules and content-authoring policies unchanged.

## Verification

- Backend: 73 tests passed on isolated H2, including sessions, concurrent lesson
  and scenario writes, rollback, dashboards, eligibility and existing certificates.
- Frontend: 55 tests passed; lint/build passed. Existing account lint warning remains.
- Live Chrome browser: passed using disposable H2 data. Verified lesson-only
  In progress, completion after a non-recommended scenario answer, certificate
  eligibility, changed-answer feedback, reload/new-login persistence and school
  dashboard totals. Certificate PDF tests were automated; mobile was not checked.
- Evidence: docs/prog-01-scenario-integration-review.md.

## Integration and handoff

- Status: integrated with merged MOD-03, PROG-01 and PROG-02 code.
- No new API payloads, schema or dependencies. Review shared ScenarioActivityService,
  LessonProgressService and reconciliation changes with Cayl.
- Rollback: revert integration code while retaining saved activity/progress records.

## Review checklist

- [ ] Agreed PROG-01 criteria and completion rules verified.
- [ ] Automated evidence and manual browser result reviewed.
- [ ] Shared contracts updated and understood.
- [ ] No unrelated changes, secrets or personal test data.
- [ ] Author inspected AI-assisted changes and verified claims.
```
