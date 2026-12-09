# PATH-02 personalized pathway display contract

- Status: **Implemented on branch feature/50-personalized-pathway; automated checks and disposable-H2 browser smoke test pass**
- ClickUp: https://app.clickup.com/t/1300440000010246/14yqt4488rh
- Owner: Christian Jake Alalim
- Source of modules: Persisted `LearningPathway` / `PathwayModule` rows for the signed-in teacher and the selected diagnostic result. PATH-02 displays assigned rows; it does not generate recommendations or persist PATH-01's output.

## Data and ordering

- A pathway is associated with a teacher and a diagnostic result.
- `PathwayModule.sequenceNumber` is the display order; tie-break by `pathwayModuleId` for deterministic rendering.
- Module title/description and navigation use the existing `LearningModule` record and `/modules/{moduleId}` route. `moduleId` is a Java `Long`.
- Progress comes from the current teacher's `ModuleProgress` rows for each module. Missing progress means `NOT_STARTED`. If legacy duplicates exist, preserve the highest status (matching `LessonProgressService`) and report the latest non-null `updatedAt`.
- The next module is the first sequence-ordered module whose status is not `COMPLETED`. If every module is completed, there is no next module and the UI shows a completion state.

## Teacher-scoped API

`GET /api/my-learning-pathways/{resultId}`

The frontend route is `/pathway/:resultId`; the DIAG-03 results page links to it.

- Session authentication and a current database `Teacher` role are required. The backend derives the user from the session; clients never provide `userId`.
- Verify the result belongs to the current teacher. Return `404` for a missing or foreign result and `403` when the current user lacks the Teacher role.
- For an owned result with no pathway assignment, return `200` with an empty `modules` array so the page can show its empty state.
- Return `Cache-Control: no-store` and support credentialed CORS from configured frontend origins.
- If duplicate pathway rows exist for the same teacher/result, return `409` rather than choosing an arbitrary path.

Example response (illustrative IDs and values):

```json
{
  "resultId": 18,
  "pathwayId": 7,
  "assessmentTitle": "AI Literacy",
  "modules": [
    {
      "moduleId": 12,
      "title": "Effective Prompt Engineering for Teachers",
      "description": "Practice writing clear classroom prompts.",
      "sequenceNumber": 1,
      "status": "IN_PROGRESS",
      "updatedAt": "2026-12-08T10:00:00Z",
      "isNext": true
    }
  ]
}
```

## Boundaries and dependencies

- Existing generic pathway CRUD reads are not teacher-scoped and must not be used by the teacher UI.
- PATH-01 recommendations remain a separate result-based feature. Assignment/generation of `LearningPathway` and `PathwayModule` rows is not included in PATH-02; the UI displays rows that already exist.
- PATH-02 needs a valid owned diagnostic result and persisted pathway rows to show steps. Without rows it displays the empty state.
- Shared integration points include `frontend/src/app/App.jsx`, the DIAG-03 results page, and the existing pathway/progress entities and repositories. Coordinate these changes with PATH-01 and PROG-01.

## Disposable browser verification

The test-only PersonalizedPathwayBrowserApplication uses an in-memory H2 database. It seeds a teacher, an unscored owned diagnostic result, three ordered modules, one pathway, and sample progress states; it does not seed rubric points or modify a persistent database.

Run from backend/:

```bash
./mvnw spring-boot:test-run "-Dspring-boot.run.main-class=com.csit321g3.tres.PersonalizedPathwayBrowserApplication"
```

The fixture binds to port 8081 to avoid an existing dev server on 8080. From frontend/, run Vite on port 5174 with its API base pointed at the fixture backend:

```bash
VITE_API_BASE_URL=http://localhost:8081 npm run dev -- --host localhost --port 5174
```

Sign in as `teacher@example.com` using the test-only password defined in `PersonalizedPathwayBrowserApplication`, then open the result URL printed by the backend. Click View personalized learning pathway. Manual smoke test passed: the page showed Completed, In Progress, and Not Started steps in sequence; the In Progress step was marked next; opening its module and marking its lesson complete updated the pathway to 2 of 3 completed and moved the next-step indicator. The fixture result is NOT_EVALUATED; this verifies pathway display and progress integration, not diagnostic scoring or pathway-assignment generation. Stop both servers with Ctrl+C when finished.
