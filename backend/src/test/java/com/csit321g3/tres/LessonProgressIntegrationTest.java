package com.csit321g3.tres;

import com.csit321g3.tres.config.LessonProgressReconciliation;
import com.csit321g3.tres.entity.*;
import com.csit321g3.tres.repository.*;
import com.csit321g3.tres.service.LessonProgressService;
import com.jayway.jsonpath.JsonPath;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.test.util.AopTestUtils;
import org.springframework.web.context.WebApplicationContext;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:lesson-progress-integration;DB_CLOSE_DELAY=-1",
    "spring.jpa.hibernate.ddl-auto=create-drop", "spring.jpa.show-sql=false"})
class LessonProgressIntegrationTest {
    @Autowired WebApplicationContext context;
    @Autowired UserRepository users;
    @Autowired RoleRepository roles;
    @Autowired UserRoleRepository assignments;
    @Autowired LearningModuleRepository modules;
    @Autowired LessonRepository lessons;
    @Autowired LessonCompletionRepository completions;
    @Autowired ScenarioRepository scenarios;
    @Autowired ScenarioOptionRepository options;
    @Autowired ScenarioResponseRepository responses;
    @Autowired ModuleProgressRepository progress;
    @Autowired DivisionRepository divisions;
    @Autowired SchoolRepository schools;
    @Autowired AssessmentRepository assessments;
    @Autowired AssessmentAttemptRepository attempts;
    @Autowired DiagnosticResultRepository diagnosticResults;
    @Autowired PasswordEncoder passwords;
    @Autowired LessonProgressReconciliation reconciliation;
    @MockitoSpyBean LessonProgressService aggregation;
    MockMvc mvc;
    User teacher;
    LearningModule module;

    @BeforeEach void setup() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        teacher = account("Teacher");
        module = new LearningModule(); module.setTitle("Progress fixture " + UUID.randomUUID());
        module = modules.save(module);
    }

    User account(String roleName) {
        var user = new User(); user.setEmail(UUID.randomUUID() + "@example.test");
        user.setPasswordHash(passwords.encode("lesson-progress-test-only")); users.save(user);
        var role = roles.findFirstByRoleNameIgnoreCaseOrderByRoleIdAsc(roleName).orElseGet(() -> {
            var value = new Role(); value.setRoleName(roleName); return roles.save(value);
        });
        var link = new UserRole(); link.setUser(user); link.setRole(role); assignments.save(link);
        return user;
    }

    Lesson lesson(String content) {
        var lesson = new Lesson(); lesson.setModule(module); lesson.setTitle("Required lesson");
        lesson.setContentText(content); return lessons.save(lesson);
    }

    ModuleProgress record(ProgressStatus status) {
        var row = new ModuleProgress(); row.setUser(teacher); row.setModule(module); row.setStatus(status);
        row.setUpdatedAt(Instant.parse("2026-12-01T00:00:00Z")); return progress.save(row);
    }

    List<ModuleProgress> rows() {
        return progress.findByUserUserIdAndModuleIdOrderByProgressIdAsc(teacher.getUserId(), module.getId());
    }

    String completion(Lesson lesson) { return "/api/modules/" + module.getId() + "/lessons/" + lesson.getId() + "/completion"; }
    RequestPostProcessor as(User user) {
        return authentication(new UsernamePasswordAuthenticationToken(user.getUserId(), null, List.of()));
    }
    void complete(Lesson lesson) throws Exception {
        mvc.perform(put(completion(lesson)).with(as(teacher)).with(csrf().asHeader())).andExpect(status().isNoContent());
    }

    record Session(MockHttpSession session, String token) {}
    Session login(User user) throws Exception {
        var initial = mvc.perform(get("/api/auth/csrf")).andReturn();
        var session = (MockHttpSession) initial.getRequest().getSession();
        String token = JsonPath.read(initial.getResponse().getContentAsString(), "$.token");
        String oldId = session.getId();
        mvc.perform(post("/api/auth/login").session(session)
            .with(request -> { request.setRequestedSessionId(oldId); return request; })
            .header("X-CSRF-TOKEN", token).contentType("application/json")
            .content("{\"email\":\"" + user.getEmail() + "\",\"password\":\"lesson-progress-test-only\"}"))
            .andExpect(status().isNoContent());
        var refreshed = mvc.perform(get("/api/auth/csrf").session(session)).andReturn();
        return new Session(session, JsonPath.read(refreshed.getResponse().getContentAsString(), "$.token"));
    }

    @Test void realSessionCompletionUpdatesTeacherAndSchoolDashboardsAndSurvivesRelogin() throws Exception {
        var division = new Division(); division.setName("Fixture division"); divisions.save(division);
        var school = new School(); school.setSchoolName("Fixture school"); school.setDivision(division); schools.save(school);
        teacher.setSchool(school); users.save(teacher);
        var admin = account("Administrator"); admin.setSchool(school); users.save(admin);
        var first = lesson("Read first"); var last = lesson("Read last");
        var session = login(teacher);
        mvc.perform(get("/api/modules/" + module.getId() + "/lessons").session(session.session())).andExpect(status().isOk());
        assertTrue(rows().isEmpty(), "Reading must not create progress");
        mvc.perform(put(completion(first)).session(session.session()).header("X-CSRF-TOKEN", session.token()))
            .andExpect(status().isNoContent());
        mvc.perform(get("/api/module-progress/mine").session(session.session()))
            .andExpect(jsonPath("$.modules[0].status").value("IN_PROGRESS"));
        mvc.perform(get("/api/school-dashboard").with(as(admin)))
            .andExpect(jsonPath("$.teachers[0].total").value(1))
            .andExpect(jsonPath("$.teachers[0].started").value(1))
            .andExpect(jsonPath("$.teachers[0].completed").value(0));
        mvc.perform(put(completion(last)).session(session.session()).header("X-CSRF-TOKEN", session.token()))
            .andExpect(status().isNoContent());
        Instant completedAt = rows().getFirst().getUpdatedAt();
        complete(last); complete(first);
        assertEquals(1, rows().size()); assertEquals(completedAt, rows().getFirst().getUpdatedAt());
        mvc.perform(post("/api/auth/logout").session(session.session()).header("X-CSRF-TOKEN", session.token()))
            .andExpect(status().isNoContent());
        mvc.perform(get("/api/module-progress/mine").session(login(teacher).session()))
            .andExpect(jsonPath("$.modules.length()").value(1))
            .andExpect(jsonPath("$.modules[0].status").value("COMPLETED"));
        mvc.perform(get("/api/school-dashboard").with(as(admin)))
            .andExpect(jsonPath("$.teachers[0].completed").value(1));
        mvc.perform(get("/api/module-progress/mine").with(as(account("Teacher"))))
            .andExpect(jsonPath("$.modules").isEmpty());
    }

    @Test void simultaneousDifferentLessonsCreateOneCompletedProgressRow() throws Exception {
        var first = lesson("First"); var second = lesson("Second");
        var barrier = new CyclicBarrier(2);
        try (var workers = Executors.newFixedThreadPool(2)) {
            List<Callable<Integer>> requests = List.of(first, second).stream().map(lesson -> (Callable<Integer>) () -> {
                barrier.await(5, TimeUnit.SECONDS);
                return mvc.perform(put(completion(lesson)).with(as(teacher)).with(csrf().asHeader()))
                    .andReturn().getResponse().getStatus();
            }).toList();
            for (var result : workers.invokeAll(requests, 20, TimeUnit.SECONDS)) assertEquals(204, result.get());
        }
        assertEquals(1, rows().size()); assertEquals(ProgressStatus.COMPLETED, rows().getFirst().getStatus());
        assertTrue(completions.existsByTeacherUserIdAndLessonId(teacher.getUserId(), first.getId()));
        assertTrue(completions.existsByTeacherUserIdAndLessonId(teacher.getUserId(), second.getId()));
    }

    @Test void emptyAndUnauthoredLessonsCannotCreateCompletedProgress() throws Exception {
        aggregation.reconcile(teacher.getUserId(), module.getId());
        assertTrue(rows().isEmpty());
        var authored = lesson("Read this"); var blank = lesson(" ");
        complete(authored);
        mvc.perform(put(completion(blank)).with(as(teacher)).with(csrf().asHeader())).andExpect(status().isConflict());
        assertEquals(ProgressStatus.IN_PROGRESS, rows().getFirst().getStatus());
        assertFalse(completions.existsByTeacherUserIdAndLessonId(teacher.getUserId(), blank.getId()));
    }

    @Test void legacyMarksAreReconciledWithoutDuplicatesOrTimestampChurn() throws Exception {
        var first = lesson("First"); var last = lesson("Last");
        var old = record(null); record(ProgressStatus.NOT_STARTED);
        completions.save(new LessonCompletion(teacher, first));
        reconciliation.run(new DefaultApplicationArguments());
        assertEquals(2, rows().size());
        assertEquals(old.getProgressId(), rows().getFirst().getProgressId());
        assertEquals(ProgressStatus.IN_PROGRESS, rows().getFirst().getStatus());
        completions.save(new LessonCompletion(teacher, last));
        reconciliation.run(new DefaultApplicationArguments());
        var timestamp = rows().getFirst().getUpdatedAt();
        assertEquals(ProgressStatus.COMPLETED, rows().getFirst().getStatus());
        reconciliation.run(new DefaultApplicationArguments());
        assertEquals(2, rows().size()); assertEquals(timestamp, rows().getFirst().getUpdatedAt());
    }

    @Test void existingImageLessonMarkCreatesMissingProgressOnReconciliation() {
        var image = lesson(null); image.setImageUrl("https://example.test/lesson.png"); lessons.save(image);
        completions.save(new LessonCompletion(teacher, image));
        assertTrue(rows().isEmpty());
        reconciliation.run(new DefaultApplicationArguments());
        assertEquals(1, rows().size());
        assertEquals(ProgressStatus.COMPLETED, rows().getFirst().getStatus());
    }

    @Test void completedAchievementsDoNotRegressAfterContentChanges() throws Exception {
        var first = lesson("Read");
        complete(first);
        var timestamp = rows().getFirst().getUpdatedAt();
        lesson(null); // A newly added required lesson must not revoke an existing achievement.
        first.setContentText(null); lessons.save(first);
        complete(first); // A repeated saved mark remains valid even if content has changed.
        aggregation.reconcile(teacher.getUserId(), module.getId());
        assertEquals(ProgressStatus.COMPLETED, rows().getFirst().getStatus());
        assertEquals(timestamp, rows().getFirst().getUpdatedAt());
        var weaker = record(ProgressStatus.NOT_STARTED);
        complete(first);
        assertEquals(ProgressStatus.NOT_STARTED, progress.findById(weaker.getProgressId()).orElseThrow().getStatus());
        assertEquals(timestamp, rows().getFirst().getUpdatedAt());
    }

    @Test void historicalCompletedDuplicateIsPreserved() throws Exception {
        record(ProgressStatus.NOT_STARTED);
        var achievement = record(ProgressStatus.COMPLETED);
        var first = lesson("First"); lesson("Remaining");
        complete(first);
        assertEquals(2, rows().size());
        assertEquals(achievement.getUpdatedAt(), progress.findById(achievement.getProgressId()).orElseThrow().getUpdatedAt());
        mvc.perform(get("/api/module-progress/mine").with(as(teacher)))
            .andExpect(jsonPath("$.modules[0].status").value("COMPLETED"));
    }

    @Test void aggregationFailureRollsBackTheLessonMark() {
        var first = lesson("Read");
        LessonProgressService target = AopTestUtils.getUltimateTargetObject(aggregation);
        try {
            doThrow(new IllegalStateException("Injected transaction failure")).when(target).advance(any(), any());
            assertThrows(Exception.class, () -> complete(first));
            verify(target).advance(any(), any());
            assertFalse(completions.existsByTeacherUserIdAndLessonId(teacher.getUserId(), first.getId()));
            assertTrue(rows().isEmpty());
        } finally { reset(target); }
    }

    Scenario scenario(Lesson lesson, boolean interactive) {
        var scenario = new Scenario(); scenario.setLesson(lesson); scenario.setSituation("Check an AI-generated claim.");
        scenarios.save(scenario);
        if (interactive) options.saveAll(List.of(
            new ScenarioOption(scenario, "Use without checking", "Verify the source first.", false, 1),
            new ScenarioOption(scenario, "Check the source", "Good practice.", true, 2)));
        return scenario;
    }

    ScenarioOption firstOption(Scenario scenario) {
        return options.findByScenarioIdInOrderByOptionOrderAscIdAsc(List.of(scenario.getId())).getFirst();
    }

    ScenarioOption recommendedOption(Scenario scenario) {
        return options.findByScenarioIdInOrderByOptionOrderAscIdAsc(List.of(scenario.getId())).getLast();
    }

    void recordDiagnostic(User u) {
        var a = new Assessment(); a.setTitle("Progress Diagnostic"); assessments.save(a);
        var attempt = new AssessmentAttempt(); attempt.setUser(u); attempt.setAssessment(a); attempts.save(attempt);
        var result = new DiagnosticResult(); result.setAttempt(attempt); result.setEvaluationStatus(EvaluationStatus.COMPLETE);
        diagnosticResults.save(result);
    }

    String responsePath(Scenario scenario) {
        return "/api/modules/" + module.getId() + "/lessons/" + scenario.getLesson().getId()
            + "/scenarios/" + scenario.getId() + "/response";
    }

    void answer(Scenario scenario) throws Exception {
        mvc.perform(put(responsePath(scenario)).with(as(teacher)).with(csrf().asHeader())
            .contentType("application/json").content("{\"optionId\":" + firstOption(scenario).getId() + "}"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.recommended").value(false));
    }

    void answerRecommended(Scenario scenario) throws Exception {
        mvc.perform(put(responsePath(scenario)).with(as(teacher)).with(csrf().asHeader())
            .contentType("application/json").content("{\"optionId\":" + recommendedOption(scenario).getId() + "}"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.recommended").value(true));
    }

    @Test void allLessonsAndRecommendedScenarioAnswersAreRequiredAndSurviveRelogin() throws Exception {
        var lesson = lesson("Read");
        var first = scenario(lesson, true); var last = scenario(lesson, true);
        scenario(lesson, false); // No published choices: excluded, not an impossible requirement.
        var division = new Division(); division.setName("Scenario division"); divisions.save(division);
        var school = new School(); school.setSchoolName("Scenario school"); school.setDivision(division); schools.save(school);
        teacher.setSchool(school); users.save(teacher);
        var admin = account("Administrator"); admin.setSchool(school); users.save(admin);
        recordDiagnostic(teacher);
        // Lesson completion is locked until its interactive scenarios are passed with the recommended choice.
        mvc.perform(put(completion(lesson)).with(as(teacher)).with(csrf().asHeader())).andExpect(status().isConflict());
        answer(first);
        assertEquals(ProgressStatus.IN_PROGRESS, rows().getFirst().getStatus());
        mvc.perform(put(completion(lesson)).with(as(teacher)).with(csrf().asHeader())).andExpect(status().isConflict());
        answerRecommended(first);
        mvc.perform(get("/api/my-certificates").with(as(teacher)))
            .andExpect(jsonPath("$[0].eligible").value(false));
        var session = login(teacher);
        mvc.perform(put(responsePath(last)).session(session.session()).header("X-CSRF-TOKEN", session.token())
            .contentType("application/json").content("{\"optionId\":" + recommendedOption(last).getId() + "}"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.recommended").value(true));
        mvc.perform(put(completion(lesson)).session(session.session()).header("X-CSRF-TOKEN", session.token()))
            .andExpect(status().isNoContent());
        mvc.perform(post("/api/auth/logout").session(session.session()).header("X-CSRF-TOKEN", session.token()))
            .andExpect(status().isNoContent());
        mvc.perform(get("/api/module-progress/mine").session(login(teacher).session()))
            .andExpect(jsonPath("$.modules[0].status").value("COMPLETED"));
        mvc.perform(get("/api/school-dashboard").with(as(admin)))
            .andExpect(jsonPath("$.teachers[0].completed").value(1));
        mvc.perform(get("/api/my-certificates").with(as(teacher)))
            .andExpect(jsonPath("$[0].eligible").value(true));
        mvc.perform(get("/api/module-progress/mine").with(as(account("Teacher"))))
            .andExpect(jsonPath("$.modules").isEmpty());
    }

    @Test void scenarioFirstCreatesProgressAndRetriesDoNotInflateOrChangeTimestamps() throws Exception {
        var lesson = lesson("Read"); var scenario = scenario(lesson, true);
        answer(scenario);
        assertEquals(1, rows().size());
        assertEquals(ProgressStatus.IN_PROGRESS, rows().getFirst().getStatus());
        var progressAt = rows().getFirst().getUpdatedAt();
        var responseAt = responses.findByTeacherUserIdAndScenarioId(teacher.getUserId(), scenario.getId()).orElseThrow().getRespondedAt();
        answer(scenario);
        assertEquals(progressAt, rows().getFirst().getUpdatedAt());
        assertEquals(responseAt, responses.findByTeacherUserIdAndScenarioId(teacher.getUserId(), scenario.getId()).orElseThrow().getRespondedAt());
        var alternative = options.findByScenarioIdInOrderByOptionOrderAscIdAsc(List.of(scenario.getId())).getLast();
        mvc.perform(put(responsePath(scenario)).with(as(teacher)).with(csrf().asHeader()).contentType("application/json")
            .content("{\"optionId\":" + alternative.getId() + "}"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.recommended").value(true));
        assertEquals(progressAt, rows().getFirst().getUpdatedAt());
        complete(lesson);
        assertEquals(ProgressStatus.COMPLETED, rows().getFirst().getStatus());
        assertEquals(1, rows().size());
    }

    @Test void concurrentLastLessonAndScenarioReachCompletedWithoutLostUpdate() throws Exception {
        var lesson1 = lesson("Read first");
        var lesson2 = lesson("Read second");
        var scenario = scenario(lesson2, true);
        var barrier = new CyclicBarrier(2);
        try (var workers = Executors.newFixedThreadPool(2)) {
            Callable<Void> lessonRequest = () -> { barrier.await(5, TimeUnit.SECONDS); complete(lesson1); return null; };
            Callable<Void> scenarioRequest = () -> { barrier.await(5, TimeUnit.SECONDS); answerRecommended(scenario); return null; };
            for (var result : workers.invokeAll(List.of(lessonRequest, scenarioRequest), 20, TimeUnit.SECONDS)) result.get();
        }
        complete(lesson2);
        assertEquals(1, rows().size());
        assertEquals(ProgressStatus.COMPLETED, rows().getFirst().getStatus());
    }

    @Test void oldScenarioOnlyResponsesAreReconciledAndIncompleteModulesWaitForRecommendedAnswers() throws Exception {
        var lesson = lesson("Read"); var scenario = scenario(lesson, true);
        responses.save(new ScenarioResponse(teacher, scenario, recommendedOption(scenario), Instant.now()));
        reconciliation.run(new DefaultApplicationArguments());
        assertEquals(ProgressStatus.IN_PROGRESS, rows().getFirst().getStatus());
        completions.save(new LessonCompletion(teacher, lesson));
        var unanswered = scenario(lesson, true);
        reconciliation.run(new DefaultApplicationArguments());
        assertEquals(ProgressStatus.IN_PROGRESS, rows().getFirst().getStatus());
        answer(unanswered);
        assertEquals(ProgressStatus.IN_PROGRESS, rows().getFirst().getStatus());
        answerRecommended(unanswered);
        assertEquals(ProgressStatus.COMPLETED, rows().getFirst().getStatus());
    }

    @Test void addingScenariosDoesNotRevokeHistoricalCompletionOrIssuedCertificate() throws Exception {
        recordDiagnostic(teacher);
        var lesson = lesson("Read"); complete(lesson);
        var completedAt = rows().getFirst().getUpdatedAt();
        String award = mvc.perform(post("/api/my-certificates/modules/" + module.getId()).with(as(teacher))
            .with(csrf().asHeader()).contentType("application/json").content("{\"recipientName\":\"Fixture Teacher\"}"))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        int id = JsonPath.read(award, "$.certificateId");
        var scenario = scenario(lesson, true);
        aggregation.reconcile(teacher.getUserId(), module.getId());
        assertEquals(ProgressStatus.COMPLETED, rows().getFirst().getStatus());
        answerRecommended(scenario);
        assertEquals(completedAt, rows().getFirst().getUpdatedAt());
        mvc.perform(get("/api/my-certificates/" + id + "/pdf").with(as(teacher)))
            .andExpect(status().isOk()).andExpect(content().contentType("application/pdf"));
    }

    @Test void aggregationFailureRollsBackScenarioResponse() {
        var scenario = scenario(lesson("Read"), true);
        LessonProgressService target = AopTestUtils.getUltimateTargetObject(aggregation);
        try {
            doThrow(new IllegalStateException("Injected scenario aggregation failure")).when(target).advance(any(), any());
            assertThrows(Exception.class, () -> answer(scenario));
            verify(target).advance(any(), any());
            assertTrue(responses.findByTeacherUserIdAndScenarioId(teacher.getUserId(), scenario.getId()).isEmpty());
            assertTrue(rows().isEmpty());
        } finally { reset(target); }
    }
}
