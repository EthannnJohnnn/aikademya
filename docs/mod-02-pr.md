# feat(content): add the teacher lesson viewer

## Purpose and result

Teachers can open a module, read its lessons in order, move between them, and save their own completion for each lesson. A refresh restores the saved mark. The existing catalog and direct module links remain the entry points.

## Traceability

- Refs #27. [GitHub issue](https://github.com/EthannnJohnnn/aikademya/issues/27) · [ClickUp task](https://app.clickup.com/t/14yqt4488rf)
- Owner — Cayl Joseph Redublado
- Peer reviewer — pending assignment

## Scope

- Extend existing lesson CRUD with optional text, an HTTPS image, alternative text and display order. Serve a module's lessons with the signed-in teacher's completion state.
- Extend the MOD-01 detail page with a responsive two-column lesson outline and reader workspace, in-module lesson progress bar, smart resume to the first incomplete lesson (`?lesson=<id>` sync + resume shortcut), previous/next controls with adjacent lesson title hints, a server-confirmed completion button, and recovery for unavailable content or failed requests.
- Defer cross-activity module status transitions and competency mapping approval. [Integration proposals](mod-02-contract.md)

## Verification

| Check / command | Environment | Expected result | Actual result / evidence |
| --- | --- | --- | --- |
| `.\mvnw.cmd "-Dspring.datasource.url=jdbc:h2:mem:mod02-suite" "-Dspring.jpa.hibernate.ddl-auto=create-drop" test` | `backend/`, Java 21, isolated H2 | CRUD and the new viewer work for existing and new data | Pass. 39 tests. A dedicated update-mode test starts from the old table and reads its existing row. Viewer tests cover scoping, ordering, legacy PUT, validation, missing records, CSRF, role checks, concurrent and repeated completion, and deletion. |
| `node --test tests/*.test.js` | `frontend/`, Node 26 | All frontend suites pass | Pass. 43 tests (including lesson outline, progress bar, smart resume, and adjacent navigation hints). Parallel Vite test servers reported HMR port warnings. |
| `npm.cmd run lint` and `npm.cmd run build` | `frontend/` | Lint and production compilation succeed | Pass. One existing lint warning in AccountSettingsPage. |
| Register and sign in through the session API, open a module, navigate to each end, save a mark, reload | Headless Edge, real Vite on 5187 and Spring on 8097, disposable H2 | Correct content and boundary states, one saved mark after reload | Pass (recorded prior to the final UI polish pass). An out-of-order fixture displayed in authored order. Edge decoded the test illustration. The title-only lesson displayed its unavailable state. An empty module showed its empty state. |
| Interrupt the list GET and completion PUT, then use the viewer's retry controls | Same browser and servers | Read error stays distinct from empty, failed save leaves the control available | Pass (recorded prior to the final UI polish pass). Browser-injected network failures exercised both paths. Subsequent reads and writes reached the real API. The image response was a fixture supplied by the browser harness. |
| Inspect the same lesson at 1280 × 900 and 390 × 844 | Edge | Text, image and controls fit | Pass (pre-polish layout screenshots attached; re-capture after final polish recommended). [Desktop](evidence/mod-02-desktop.png) · [Mobile](evidence/mod-02-mobile.png) |
| `git diff --check origin/main` and relative documentation link check | Repository root | Clean patch and resolvable local links | Pass. |
| Automatic module status updates and diagnostic recommendations | PROG-01 / PATH-01 | End-to-end verification after agreement | Not run. The required shared rules are awaiting review. |

## Integration and handoff

- Lesson retrieval and teacher-specific completion are integrated end to end. `GET /api/modules/{moduleId}/lessons` returns ordered viewer DTOs. `PUT /api/modules/{moduleId}/lessons/{lessonId}/completion` returns 204 and repeated requests preserve one mark. The API examples, status codes and rollout requirements are in the [MOD-02 contract](mod-02-contract.md).
- Shared files include the existing lesson DTO/entity/service/repository, AuthSecurityConfig for the nested viewer paths, ModulePage and module styles, the session API's CSRF-header helper, architecture documentation and the frontend README.
- Ethan and Cayl should agree required activities, duplicate module-link handling, and how lesson/scenario facts update PROG-01. The current dashboard continues to read recorded module status. [PROG-01 PR #42](https://github.com/EthannnJohnnn/aikademya/pull/42)
- Christian should confirm the reviewed competency-to-module pairs and their source requirements with the content and diagnostic owners. PATH-01 can already open the viewer through the module ID. [PATH-01 #41](https://github.com/EthannnJohnnn/aikademya/issues/41)
- Externally managed databases need the four nullable lesson columns and completion table before deployment. Rolling the app back can retain those additions and saved marks.

## Review checklist

- [ ] Scope and outstanding shared integration decisions reviewed against Issue #27.
- [ ] Test evidence, screenshots and verification limits reviewed.
- [ ] Shared interfaces, schema compatibility and proposal boundaries reviewed.
- [ ] Diff inspected for unrelated changes, secrets and real personal data.
- [ ] Human author inspected the AI-assisted changes and verified the claims.
