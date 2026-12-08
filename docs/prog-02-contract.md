# PROG-02 module certificate contract

Approved by Ethan on 7 December 2026 for issue #34. Supersedes the unresolved
decisions in [the initial checkpoint](prog-02-checkpoint.md).

## Award policy

- One award per teacher per module. At first issuance the server requires an
  existing progress row for that teacher/module with status `COMPLETED`.
  Duplicate progress rows use Completed if any row is Completed, consistent
  with ADMIN-01. Null status is Not started. Zero tracked modules earns nothing.
- This is **self-reported recorded completion**, not verified lesson completion,
  a program award, assessment scoring, or independently assessed proficiency.
  Both the page and PDF disclose this basis.
- Teacher supplies a nonblank recipient name (maximum 120 characters). It is
  self-declared, not a verified legal identity. Name, catalog title, server UTC
  timestamp and UUID identifier are frozen on first issuance. Repeat issuance
  returns the same record even after progress or catalog changes.
- Names/titles must be supported by the bundled Noto Sans font. Unsupported
  characters return 400 before issuance rather than creating an undownloadable
  award. Latin accents including ñ are supported. No fabricated signatures.
- Current database Teacher role is required on every request. Administrator-only
  users cannot access awards. Both-role users can access their own awards only.

## API

Session cookies on all calls; CSRF token from `/api/auth/csrf` for POST.
All responses use `Cache-Control: no-store`. No client owner/school selectors.

| Method / path | Response |
| --- | --- |
| GET `/api/my-certificates` | Array of `{moduleId, moduleTitle, eligible, reason, certificate}` for own tracked modules plus previously issued awards |
| POST `/api/my-certificates/modules/{moduleId}` | `{recipientName}` request; 200 saved award on first or repeat request |
| GET `/api/my-certificates/{id}` | Own award snapshot |
| GET `/api/my-certificates/{id}/pdf` | PDF attachment generated from that same snapshot |

Snapshot fields: Integer `certificateId`, Long `moduleId`, `recipientName`,
`trainingTitle`, ISO UTC `issuedAt`, UUID string `verificationCode`.
The UI/PDF display the UTC date. The UUID is an identifier, not a public
verification URL or digital signature.

401 missing session; 403 missing Teacher role or invalid CSRF; 404 missing,
foreign or legacy certificate; 409 module not Completed; 400 invalid input.
Unknown modules return 404. Query parameters are rejected. Body owner/code/date
fields are never used to issue or retrieve an award.

## Persistence and dependencies

Nullable `award_module_id`, `recipient_name`, `training_title`, `issued_at`
columns are added to `certificates`. Existing records are retained, excluded
from the new award API and do not infer eligibility. Unique user/module award
constraint plus a transaction/user-row lock prevents duplicate first requests.
The scalar module ID and frozen title intentionally preserve awards after
catalog deletion. No cascade deletes or migrations to historical awards.

Existing H2 development schema uses Hibernate update; test an existing legacy
schema before rollout. A future PostgreSQL/MySQL migration needs its own reviewed
DDL/data migration. Never run create-drop against a real database.

Legacy `/api/certificates/**` remains denied for all roles. No supported HTTP
mutation exists for issued awards. Frontend uses `/certificates` under the
existing Teacher route guard; server authorization remains independent.

PDF generation uses Apache PDFBox 3.0.8 and bundled Noto Sans (OFL license in
`backend/src/main/resources/fonts/OFL.txt`). Source:
https://github.com/notofonts/noto-fonts/tree/main/hinted/ttf/NotoSans
PDFBox release: https://pdfbox.apache.org/download.html

PROG-01 integration and Cayl's automatic lesson/activity completion can later
replace the eligibility predicate under a new agreement. They do not block the
explicitly approved recorded-status policy. Public verification, email,
administrator issuance/editing and assessment scoring remain out of scope.
