# AUTH-01 implementation and verification

Updated 2026-11-28. Outcome: implementation and local acceptance verification
complete; human review and merge remain pending.

- Issue: [GitHub #1](https://github.com/EthannnJohnnn/aikademya/issues/1)
- Task: [AUTH-01](https://app.clickup.com/t/1300440000010246/14yqt4488qv)
- Actual branch: `feature/1-login-page`
- Owner: Ethan John Montejo; peer reviewer pending assignment.
- User authorized backend authentication after the initial frontend review and
  explicitly selected a minimal teacher dashboard at `/dashboard`.

## Acceptance criteria

| Criterion | Result | Evidence |
| --- | --- | --- |
| Email and password fields displayed | Pass | Labeled fields checked in browser and rendering tests. |
| Required fields validated | Pass | Empty/malformed inputs rejected; corrections clear field errors. |
| Password visibility toggled | Pass | Show/Hide changes input type and pressed state. |
| Invalid credentials display an error | Pass | Real backend rejected a wrong password; browser stayed on `/login` and displayed the invalid-email-or-password message. |
| Successful login redirects to appropriate dashboard | Pass | Correct credentials verified against a BCrypt hash in isolated H2; server session established and `/me` verified; browser rendered Teacher Dashboard at `/dashboard`. |

No successful authentication was simulated. The browser used the actual frontend,
Spring Security filter chain, backend controller/service, BCrypt and database.
Account seeding is confined to the test-classpath-only launcher and an in-memory
database. Persistent local database users/passwords were not changed.

## Behavior and files

- Added backend `AuthSecurityConfig`, `AuthController`, `AuthService`, `LoginRequest`,
  `SessionResponse`, and Spring Security dependencies.
- Added private nullable `User.passwordHash`, excluded from JSON. User CRUD DTOs
  are unchanged. Repository queries support email lookup and session roles;
  duplicate case-insensitive emails fail authentication.
- Session API: `/api/auth/csrf`, `/login`, `/me`, `/logout`. Login returns 204 or 401,
  rotates session ID and CSRF state; logout invalidates the session. Auth requests
  use session-bound CSRF tokens and explicitly allowed credentialed CORS origins.
- Frontend obtains CSRF tokens, verifies `/me`, defaults to `/dashboard`, and uses
  the protected `DashboardPage`. Safe return navigation to `/account` remains.
- Existing uncommitted LoginPage validation handlers were preserved. They predate
  this implementation and were not authored during this task.
- Registration/recovery placeholders and unrelated account implementation preserved.
- Shared files touched: backend POM, User entity/repositories, application properties;
  frontend routes, dashboard layout, API client; architecture and frontend README.
- Added AuthIntegrationTest and AuthBrowserApplication; updated frontend API tests.

## Verification

| Command/scenario | Environment | Result |
| --- | --- | --- |
| `npm run lint` | `frontend/` | Pass |
| `npm run build` | `frontend/` | Pass; 108 modules transformed |
| `node --test tests/account-features.test.js` | `frontend/` | Pass; 8 tests, 0 failures |
| `.\mvnw.cmd "-Dspring.datasource.url=jdbc:h2:mem:aikademya-tests" "-Dspring.jpa.hibernate.ddl-auto=create-drop" "-Dspring.jpa.show-sql=false" test` | `backend/`, disposable H2 | Pass; 14 tests, 0 failures, including 5 auth integration tests with security filters enabled |
| Wrong password -> visible error | Browser, real localhost backend and isolated H2 | Pass on 2026-11-28 |
| Correct password -> `/dashboard` | Same browser/backend | Pass on 2026-11-28 |
| Reload authenticated dashboard | Same browser/backend | Pass; session survives reload |
| Logout -> login; direct dashboard access afterward | Same browser/backend | Pass; dashboard redirects to login after logout |
| Recovery/header and registration navigation | Fresh Chrome and in-app browser in prior frontend verification | Pass; earlier inconsistent result did not reproduce |
| Keyboard/history, post-error navigation and mobile layout | Prior frontend browser verification | Pass; no navigation patch was needed |

The first auth test run exposed an incomplete MockMvc session-cookie fixture.
The fixture was corrected to represent a valid existing session ID; the complete
suite then passed, including rotation, logout, CSRF, unknown/wrong credentials,
missing hashes, duplicate emails, validation and CORS.

The first browser attempt on 2026-11-27 was not executed because automatic approval
review hit the usage limit. Access was available on 2026-11-28; servers were restarted
and the real login/logout browser checks completed. No approval mechanism was bypassed.

## Integration and next owner

See [frontend setup and contract](../frontend/README.md#authentication-contract)
and [architecture](architecture.md). The test launcher uses disposable H2 and is
not included in the production artifact. It does not bypass authentication.

- Registration/provisioning must save a BCrypt hash and enforce unique normalized
  emails. Existing users without hashes cannot sign in; no default passwords were assigned.
- The dashboard is a teacher welcome page; learning modules/progress are separate tasks.
- Account-self-service endpoints remain unimplemented. Legacy CRUD authorization
  is unchanged: the security chain covers `/api/auth/**` only. The entire application
  is not claimed to be production-ready.
- Deployment requires HTTPS/Secure cookies, deployment-specific CORS origins and
  broader authorization. Use matching frontend/API hostnames locally for SameSite cookies.
- Ethan's next action: inspect the diff and arrange peer review. Human approval,
  publication, merge and task-status updates have not been performed.

## Suggested Git text

Commit and PR title: `feat(auth): implement session login and teacher dashboard`

Suggested PR description:

```markdown
## Purpose and result
Complete AUTH-01 credential verification and the agreed dashboard destination.
Wrong credentials return 401 and display an error; verified login creates a server
session and opens the minimal teacher dashboard. Preserve the existing validation
changes, registration/recovery placeholders and unrelated account behavior.

## Traceability
- GitHub issue: Refs #1
- ClickUp: https://app.clickup.com/t/1300440000010246/14yqt4488qv
- Owner: Ethan John Montejo
- Peer reviewer: pending assignment

## Scope
- BCrypt verification, session/CSRF lifecycle, auth CORS and frontend integration.
- Private nullable password-hash storage, protected dashboard and regression tests.
- Deferred: registration/provisioning UI, account APIs, learning features and
  authorization for legacy CRUD endpoints.

## Verification
- Pass: lint, production build, 8 frontend tests, 14 backend tests on disposable H2.
- Pass: real browser wrong-password feedback, successful dashboard redirect,
  reload persistence, logout and logged-out dashboard redirect.
- Full evidence: docs/auth-01-review.md. Test launcher instructions: frontend/README.md.

## Integration and handoff
- Status: AUTH-01 locally integrated and verified; human review/merge pending.
- Existing user rows remain unchanged; password_hash is nullable and must be securely
  provisioned before those accounts can log in. No production account is seeded.
- Shared routes/layout, API client, entity/repositories, dependencies and configuration
  changes need review. Registration/recovery/account work remains preserved.
```

No commit, push, PR creation, ClickUp/issue update or teammate message was performed.
