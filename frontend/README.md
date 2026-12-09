# AIKademya frontend

From the repository root:

```bash
cd frontend
npm ci
cp .env.example .env
npm run dev
```

Open the local URL printed by Vite. `npm run build` creates `dist/`;
`npm run preview` serves that build. `npm run lint` checks source files.
Run `node --test tests/account-features.test.js` for API contracts, error handling,
email validation, and server-rendered login/protected-route checks.
Deployments must serve `index.html` for client routes such as `/account`.

## Environment

`VITE_API_BASE_URL` defaults to `http://localhost:8080`. Set it in `.env`
to the Spring Boot origin (without `/api`). `VITE_APP_NAME` is reserved for
future branding configuration; current branding is AIKademya.
Vite environment values are public; never put secrets in them.

## Routes and ownership

Ethan owns `/login`, logout, session state, route protection, and `/account`.
AUTH-03 uses exact role names from the verified `GET /api/auth/me` response:

| Route | Permitted roles | Status |
| --- | --- | --- |
| `/dashboard` | `Teacher` | Persisted own-module progress, completion summary and module links |
| `/certificates` | `Teacher` | Recorded-status eligibility, immutable module certificates and PDF download; see [contract](../docs/prog-02-contract.md) |
| `/modules`, `/modules/:moduleId` | `Teacher` | Module catalog and detail pages with ordered lessons and saved lesson completion |
| `/diagnostic` | `Teacher` | Existing diagnostic feature |
| `/admin/dashboard` | `Administrator` | Integrated school-scoped reporting |
| `/admin/content` | `Administrator` | Learning content management (modules, lessons, interactive scenarios, competency mappings); see [ADMIN-02 contract](../docs/admin-02-contract.md) |
| `/account` | Either role | Read own account and update email through the session-protected account API |
| `/access-denied` | Any authenticated session | Recovery guidance and logout |

Users with both roles can access both areas and default to `/admin/dashboard`.
Teachers default to `/dashboard`; missing or unsupported roles default to
`/access-denied`. Only permitted, implemented routes can be restored after login,
including their query string and fragment. `/` and unknown routes redirect through
`/login`, which selects the authenticated user's role destination.
Roles are case-sensitive strings, not aliases or objects. Navigation and route
guards share `features/auth/lib/roleAccess.js`. These guards do not authorize APIs.
See [AUTH-03 verification and handoff](../docs/auth-03-review.md).

Cayl owns teacher registration at `/register` and the recovery placeholders
at `/forgot-password` and `/reset-password`.

## School dashboard UI preview

For the screenshot-ready ADMIN-01 UI, run `npm run dev:school-demo` and sign in
through the real backend as an administrator. This mode displays labeled fictional
records; ordinary development and production use the persisted reporting API.
See [ADMIN-01 setup, checks and remaining work](../docs/admin-01-review.md).

## Authentication contract

The backend now implements these session endpoints:

| Method | Path | Contract |
| --- | --- | --- |
| GET | `/api/auth/csrf` | Return `{ token, headerName }` and establish a session for CSRF protection. |
| POST | `/api/auth/register` | Accept `{ email, password }` and create a teacher. Return 201 with an empty body. |
| POST | `/api/auth/login` | Accept `{ email, password }`; establish server session. |
| GET | `/api/auth/me` | Return authenticated user; 401 for no session. |
| POST | `/api/auth/logout` | Invalidate session; return 2xx (204 supported). |

Before each registration, login or logout POST, the client obtains a fresh CSRF token and sends
it as `X-CSRF-TOKEN`. Login returns 204 on success, 401 for wrong/unknown
credentials, 400 for invalid input and 403 for missing/invalid CSRF tokens.
The backend verifies BCrypt password hashes, changes the session ID on login,
rotates the CSRF token and stores identity in the server session. Logout
invalidates that session. Cookies are HttpOnly, SameSite=Lax, cookie-only,
with a 30-minute inactivity timeout. Configure Secure cookies and HTTPS in deployment.

`GET /api/account/me` returns the current user's identity and assignments.
`PATCH /api/account/me` accepts only `{ email }` and returns the updated identity.
The client obtains a fresh CSRF token before saving. The server requires a current
Teacher or Administrator role, validates and normalizes the email, and rejects
duplicates with 409. School, roles and passwords cannot be edited through this API.
See [account contract and verification](../docs/account-settings-fix.md).

User responses are JSON objects with `userId`, `email`, `schoolId` (nullable),
and `roles` (array of strings, possibly empty). The legacy account display can
also render role objects, but navigation accepts only the session's string roles.
A successful login is followed
by `/api/auth/me` verification before the UI considers the user signed in.
An account save is followed by another session refresh. Failed logout keeps
frontend state because server invalidation has not been confirmed.

Requests use `credentials: "include"`. Auth CORS accepts the explicitly configured
`aikademya.auth.allowed-origins`, defaulting to localhost and 127.0.0.1 on port 5173.
Use the same hostname for frontend and backend (for example, both `localhost`)
so SameSite cookies work; mixing localhost and 127.0.0.1 is cross-site.
The security filter chain covers authentication, account settings, school reporting, module progress,
[learning content management and competency-module reads](../docs/admin-02-contract.md),
[module lesson reads and completion](../docs/mod-02-contract.md), and
[certificate issuance and downloads](../docs/prog-02-contract.md).
Marking lessons complete now advances the persisted module status. The teacher
and school dashboards show the change when loaded or refreshed. All current
lessons and an answer to every interactive scenario are required. Any valid
answer counts; scenarios without choices are excluded. Existing completed modules
and issued certificates remain completed. See the
[PROG-01 integration contract](../docs/prog-01-contract.md).
Legacy `/api/certificates/**` CRUD remains blocked.
Unscoped user/user-role/role/school management CRUD routes are blocked; registration
still uses its dedicated endpoint. Other CRUD authorization remains separate work.
See [ADMIN-01 contract](../docs/admin-01-contract.md) for access and compatibility details.

Unavailable backend/account requests show readable errors. No mock sessions or
localStorage tokens/passwords are used.
Frontend route guards only control navigation; they do not authorize backend
access. Browser checks with an unavailable backend cannot validate real sign-in,
account saving, cookie persistence, or logout invalidation.

## Account provisioning and isolated verification

Existing database users have a nullable `password_hash` and cannot sign in until
a password has been securely provisioned. No default password or production seed
account is installed. Existing user CRUD does not accept or return password hashes.
Registration checks password confirmation in the form and sends only email and password.
The backend trims and lowercases the email, validates it (up to 254 characters),
and accepts nonblank passwords of at least 8 characters and at most 72 UTF-8 bytes.
It hashes the password and assigns the Teacher role in the same transaction.
Invalid input returns 400, an invalid CSRF token returns 403, and a duplicate email
returns 409. After creation the teacher follows the sign-in link to start a session.
Ambiguous legacy email records fail authentication rather than selecting one user.
Login currently supports BCrypt's 72-byte password limit.

For browser verification, run from `backend/`:

```powershell
.\mvnw.cmd spring-boot:test-run "-Dspring-boot.run.main-class=com.csit321g3.tres.AuthBrowserApplication"
```

This test-classpath-only entry point starts the real backend on loopback port 8080,
uses a disposable in-memory H2 database, and creates the fictional accounts defined
in `AuthBrowserApplication.java`. It never uses the persistent development database
and is not included in the production application. Start Vite normally and open
`http://localhost:5173/login` with the default localhost API URL. Stop both servers
when finished. The fixture verifies real hashing/session behavior; it does not
bypass authentication. AUTH-03 fixtures cover teacher, administrator, both roles,
and no assigned roles; credentials are defined only in that test launcher.

Manual browser checklist: empty/invalid fields; Show/Hide; placeholder links;
wrong password error; valid login to `/dashboard`; reload persistence; logout;
unauthenticated `/dashboard` redirect. Account-update integration remains a separate task.
