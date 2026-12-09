# PROG-01 lesson integration handoff

Historical lesson-only handoff. The later approved scenario integration is
documented in [the current handoff](prog-01-scenario-integration-review.md);
its completion rule supersedes the deferred-scenario notes below.

Outcome: approved lesson integration implemented locally on 8 December 2026.
Task: [PROG-01 #33](https://github.com/EthannnJohnnn/aikademya/issues/33).
Branch: `codex/33-lesson-progress-integration`, based on `origin/main` at `391cdcd`.
Owner: Ethan. Peer reviewer: pending assignment; Cayl is the proposed reviewer
for the shared lesson connection. No human approval is claimed.

## Behavior and scope

Completing a lesson now saves its mark and advances ADMIN-01's persisted module
status atomically. All current lessons are required. A missing progress row is
created on first completion; remaining lessons mean IN_PROGRESS; all complete
means COMPLETED. Empty or title-only content cannot generate completion. Repeated
and concurrent marks are idempotent, and existing completed achievements remain
completed after content changes. Existing lesson marks are reconciled at startup.

Teacher and school dashboards use their existing read contracts, updating on
load/refresh. There are no frontend component, route, authentication, dependency,
schema or certificate-rule changes. See the [contract](prog-01-contract.md).
Scenario aggregation remains deferred by agreement. Existing explicit module
CRUD still permits manual changes and duplicate links; its behavior is preserved.

## Files and shared interfaces

- `backend/src/main/java/com/csit321g3/tres/service/LessonProgressService.java`:
  monotonic aggregation, teacher lock and transactional reconciliation.
- `backend/src/main/java/com/csit321g3/tres/config/LessonProgressReconciliation.java`:
  paged startup reconciliation of saved lesson marks.
- Shared backend files: `LessonViewerService`, `UserRepository`,
  `ModuleProgressRepository`, `LessonCompletionRepository`.
- Tests: new `LessonProgressIntegrationTest`, updated `LessonViewerIntegrationTest`.
- Shared documentation: architecture, MOD-02 and PROG-01 contracts, frontend README.

The existing completion PUT remains 204 with no payload. Teacher identity comes
from the session, not a caller-supplied user ID. Existing authorization, validation,
CSRF and CORS checks are retained.

## Verification

| Command / scenario | Environment | Actual result |
| --- | --- | --- |
| `.\mvnw.cmd "-Dspring.datasource.url=jdbc:h2:mem:lesson-progress-tests" "-Dspring.jpa.hibernate.ddl-auto=create-drop" test` | `backend/`, isolated H2 | **Pass: 47 tests**, no failures/errors/skips |
| `node --test tests/*.test.js` | `frontend/` | **Pass: 43 tests**; existing Vite HMR port-conflict messages did not fail tests |
| `npm run lint` | `frontend/` | **Pass**, exit 0; existing AccountSettingsPage set-state-in-effect warning |
| `npm run build` | `frontend/` | **Pass**, production bundle built |
| Real session login, lesson writes, teacher/school reads, logout/relogin | Spring MockMvc with isolated H2 | **Pass**; persisted status and ownership verified, not a live browser check |
| Simultaneous different-lesson marks, repeated marks, old marks with missing/duplicate progress, empty/unauthored content, completed-status retention, injected aggregation failure | New backend integration tests | **Pass**; one new progress row, stable timestamps, transaction rollback verified |
| Combined PROG-02 compatibility suite | Isolated source snapshot described below | **Pass: 56 tests**, including lesson completion to certificate eligibility, issuance and PDF retrieval after content changes |
| Browser interaction / deployed database upgrade | Not run this turn | UI unchanged; automated checks use H2, not PostgreSQL/MySQL or the user's persistent database |
| `git diff --check` and local documentation links | Repository | **Pass** |

Backend test output is in ignored `backend/target/lesson-progress-full.log` and
Surefire reports. Initial failure-injection test setup hit Spring's MANDATORY
transaction proxy; it was corrected to stub the underlying spy. The final run
above passed. Maven required access to its local dependency cache outside the sandbox.

### Certificate compatibility check

The certificate branch was preserved at `1de2a4d`; it is not included in this
branch. An ignored snapshot at `backend/target/prog01-certificate-check/backend`
contains that branch's backend plus this integration's backend changes, retaining
both UserRepository lock methods. A snapshot-only test also completes two lessons,
checks certificate eligibility, issues an award, adds content and retrieves the
same award and PDF. It ran with:

```powershell
.\mvnw.cmd "-Dspring.datasource.url=jdbc:h2:mem:certificate-progress-combined" "-Dspring.jpa.hibernate.ddl-auto=create-drop" test
```

Output: `verification.log` in that snapshot. This is compatibility evidence, not
a Git merge or browser test. Keep both lock methods if the future certificate
merge conflicts in UserRepository. Both lock the same user row. Preserve both
features' documentation when resolving overlapping documentation edits.

## Integration and next owner

1. Ethan reviews the diff and performs a quick browser check: complete the first
   and last lessons of a two-lesson fixture, revisit the teacher dashboard, then
   refresh the administrator dashboard. Expect IN_PROGRESS then COMPLETED.
2. Publish this focused follow-up as a separate PR targeting main and request
   Cayl's review. The certificate branch/PR remains separate.
3. Keep **Refs #33**. Update ClickUp to **For Review** when the PR is ready; link
   this evidence. After review, integration and testing, close only the agreed
   completed scope. Keep scenario integration open or explicitly move it into a
   separately agreed follow-up with Cayl; no new issue ID or reassignment is invented.
4. For MOD-03, agree on what counts as a completed scenario before implementation.
   Christian's diagnostic scoring and recommendation work is unaffected.

Rollback: reverting the code stops automatic aggregation but retains saved lesson
marks and module statuses. It does not reverse legitimate completion records.

## Suggested Git text and commands

Commit and PR title:
`feat(progress): integrate lesson completion with module progress`

Git actions performed: fetched origin, created the local follow-up branch and
edited files. **No commit, push, PR, issue update or teammate message was made.**

Run from the repository root in Git Bash after inspecting the diff:

```bash
git status --short
git diff
git add backend/src/main/java/com/csit321g3/tres/config/LessonProgressReconciliation.java backend/src/main/java/com/csit321g3/tres/service/LessonProgressService.java backend/src/main/java/com/csit321g3/tres/service/LessonViewerService.java
git add backend/src/main/java/com/csit321g3/tres/repository/LessonCompletionRepository.java backend/src/main/java/com/csit321g3/tres/repository/ModuleProgressRepository.java backend/src/main/java/com/csit321g3/tres/repository/UserRepository.java
git add backend/src/test/java/com/csit321g3/tres/LessonProgressIntegrationTest.java backend/src/test/java/com/csit321g3/tres/LessonViewerIntegrationTest.java
git add docs/prog-01-contract.md docs/mod-02-contract.md docs/architecture.md docs/prog-01-integration-review.md frontend/README.md
git diff --cached --check
git diff --cached --stat
git commit -m "feat(progress): integrate lesson completion with module progress"
git push -u origin codex/33-lesson-progress-integration
```

### PR description

```markdown
## Purpose and result

Lesson completion now advances persisted module progress, so teacher and school
dashboards reflect learning activity on refresh. Existing lesson marks are
reconciled at startup and recorded completed achievements are preserved.

## Traceability

- GitHub issue: Refs #33
- ClickUp task: https://app.clickup.com/t/1300440000010246/14yqt4488rc
- Owner: Ethan John Montejo
- Peer reviewer: Cayl or Christian, pending assignment

## Scope

- Included: atomic lesson/module updates, concurrent/repeated request handling,
  startup reconciliation, regression tests and agreed contracts.
- Deferred: scenario completion pending an agreed MOD-03 rule.

## Verification

- Backend: 47 tests passed on isolated H2.
- Frontend: 43 tests passed; lint and build passed. Existing account lint warning
  and Vite HMR test port messages remain.
- Isolated combination with certificate branch 1de2a4d: 56 tests passed, including
  lesson-to-certificate eligibility and preserved issued awards.
- Browser check: not run in this implementation turn. Record the human result.
- Details: docs/prog-01-integration-review.md.

## Integration and handoff

- Status: lesson-to-progress integration implemented; scenario follow-up remains.
- Contract: existing completion PUT and dashboard payloads unchanged; all current
  lessons required, empty modules cannot auto-complete, completion is self-reported.
- Shared files: LessonViewerService, UserRepository, progress/completion
  repositories and contracts. Retain both user lock methods when combining with
  the certificate branch.
- Rollback: revert code while retaining recorded lesson marks and module statuses.

## Review checklist

- [ ] Scope matches the agreed lesson criteria and identifies scenario follow-up.
- [ ] Reviewer checked verification evidence and browser result.
- [ ] Shared contracts and certificate integration are understood.
- [ ] Diff contains no unrelated changes, secrets or real personal test data.
- [ ] Author inspected the AI-assisted changes and verified the claims.
```
