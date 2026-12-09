package com.csit321g3.tres;

import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.csit321g3.tres.entity.Assessment;
import com.csit321g3.tres.entity.AssessmentAttempt;
import com.csit321g3.tres.entity.Competency;
import com.csit321g3.tres.entity.Question;
import com.csit321g3.tres.entity.QuestionChoice;
import com.csit321g3.tres.entity.QuestionType;
import com.csit321g3.tres.entity.Role;
import com.csit321g3.tres.entity.Response;
import com.csit321g3.tres.entity.User;
import com.csit321g3.tres.entity.UserRole;
import com.csit321g3.tres.repository.AssessmentAttemptRepository;
import com.csit321g3.tres.repository.AssessmentRepository;
import com.csit321g3.tres.repository.CompetencyRepository;
import com.csit321g3.tres.repository.QuestionRepository;
import com.csit321g3.tres.repository.ResponseRepository;
import com.csit321g3.tres.repository.RoleRepository;
import com.csit321g3.tres.repository.UserRoleRepository;
import com.csit321g3.tres.repository.DiagnosticResultRepository;
import com.csit321g3.tres.service.DiagnosticEvaluationService;
import com.csit321g3.tres.repository.UserRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import com.jayway.jsonpath.JsonPath;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:diagnostic-evaluation-tests;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.show-sql=false"
})
class DiagnosticEvaluationIntegrationTest {
    @Autowired WebApplicationContext context;
    @Autowired AssessmentRepository assessments;
    @Autowired AssessmentAttemptRepository attempts;
    @Autowired CompetencyRepository competencies;
    @Autowired QuestionRepository questions;
    @Autowired ResponseRepository responses;
    @Autowired UserRepository users;
    @Autowired RoleRepository roles;
    @Autowired UserRoleRepository userRoles;
    @Autowired DiagnosticResultRepository results;
    @Autowired DiagnosticEvaluationService evaluationService;
    @Autowired PasswordEncoder passwordEncoder;
    MockMvc mvc;

    @BeforeEach
    void setup() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    record Session(MockHttpSession session, String csrf) {}

    private Session login(String email) throws Exception {
        var csrfResponse = mvc.perform(get("/api/auth/csrf")).andExpect(status().isOk()).andReturn();
        MockHttpSession session = (MockHttpSession) csrfResponse.getRequest().getSession();
        String oldId = session.getId();
        String csrf = JsonPath.read(csrfResponse.getResponse().getContentAsString(), "$.token");
        mvc.perform(post("/api/auth/login").session(session)
                        .with(request -> { request.setRequestedSessionId(oldId); return request; })
                        .header("X-CSRF-TOKEN", csrf).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"evaluation-test-only\"}"))
                .andExpect(status().isNoContent());
        assertNotEquals(oldId, session.getId());
        var refreshed = mvc.perform(get("/api/auth/csrf").session(session)).andExpect(status().isOk()).andReturn();
        return new Session(session, JsonPath.read(refreshed.getResponse().getContentAsString(), "$.token"));
    }

    private User createUser(String email) {
        return createUser(email, Role.TEACHER);
    }

    private User createUser(String email, String roleName) {
        User user = new User();
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode("evaluation-test-only"));
        user = users.save(user);
        Role role = roles.findFirstByRoleNameIgnoreCaseOrderByRoleIdAsc(roleName).orElseGet(() -> {
            Role created = new Role();
            created.setRoleName(roleName);
            return roles.save(created);
        });
        UserRole assignment = new UserRole();
        assignment.setUser(user);
        assignment.setRole(role);
        userRoles.save(assignment);
        return user;
    }

    private Question addQuestion(Assessment assessment, Competency competency, String prompt,
            QuestionType type, List<BigDecimal> points) {
        Question question = new Question();
        question.setAssessment(assessment);
        question.setCompetencyId(competency.getCompetencyId());
        question.setPrompt(prompt);
        question.setQuestionType(type);
        List<QuestionChoice> choices = new java.util.ArrayList<>();
        for (int index = 0; index < 2; index++) {
            QuestionChoice choice = new QuestionChoice();
            choice.setLabel("Option " + index);
            choice.setPosition(index);
            if (points != null) choice.setRubricPoints(points.get(index));
            choice.setQuestion(question);
            choices.add(choice);
        }
        question.setChoices(choices);
        return questions.save(question);
    }

    private void answer(AssessmentAttempt attempt, Question question, int choiceIndex) {
        Response response = new Response();
        response.setAttempt(attempt);
        response.setQuestion(question);
        response.setChoice(question.getChoices().get(choiceIndex));
        responses.save(response);
    }

    @Test
    void scoresStandardQuestionsLeavesScenariosUnevaluatedAndScopesResultsToOwner() throws Exception {
        User owner = createUser("owner-evaluation@example.com");
        User other = createUser("other-evaluation@example.com");
        User administrator = createUser("admin-evaluation@example.com", "Administrator");
        Assessment assessment = new Assessment();
        assessment.setTitle("Approved-rubric fixture");
        assessment = assessments.save(assessment);
        Competency promptConstruction = createCompetency("Prompt Construction");
        Competency outputVerification = createCompetency("AI Output Verification");
        Competency ethicalUse = createCompetency("Ethical Use and Academic Integrity");

        Question qPrompt = addQuestion(assessment, promptConstruction, "Standard scored prompt item", QuestionType.STANDARD,
                List.of(BigDecimal.valueOf(3), BigDecimal.valueOf(5)));
        Question qOutput = addQuestion(assessment, outputVerification, "Standard scored verification item", QuestionType.STANDARD,
                List.of(BigDecimal.ZERO, BigDecimal.valueOf(5)));
        Question qEthics = addQuestion(assessment, ethicalUse, "Standard scored ethics item", QuestionType.STANDARD,
                List.of(BigDecimal.ZERO, BigDecimal.valueOf(5)));
        Question qScenario = addQuestion(assessment, promptConstruction, "Scenario item", QuestionType.SCENARIO, null);

        AssessmentAttempt attempt = new AssessmentAttempt();
        attempt.setUser(owner);
        attempt.setAssessment(assessment);
        attempt = attempts.save(attempt);
        answer(attempt, qPrompt, 0); // 3 / 5 = 60
        answer(attempt, qOutput, 1); // 5 / 5 = 100
        answer(attempt, qEthics, 0); // 0 / 5 = 0
        answer(attempt, qScenario, 1); // Recorded, not scored

        Session ownerSession = login(owner.getEmail());
        String resultBody = mvc.perform(post("/api/assessment-attempts/" + attempt.getAttemptId() + "/diagnostic-result")
                        .session(ownerSession.session()).header("X-CSRF-TOKEN", ownerSession.csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.evaluationStatus").value("PARTIAL"))
                .andExpect(jsonPath("$.overallScore").value(53.3))
                .andExpect(jsonPath("$.competencies[0].score").value(60.0))
                .andExpect(jsonPath("$.competencies[0].level").value("DEVELOPING"))
                .andExpect(jsonPath("$.competencies[0].unevaluatedScenarioResponseCount").value(1))
                .andExpect(jsonPath("$.competencies[1].score").value(100.0))
                .andExpect(jsonPath("$.competencies[2].score").value(0.0))
                .andExpect(jsonPath("$.competencies[2].level").value("IMPROVEMENT"))
                .andReturn().getResponse().getContentAsString();
        int resultId = ((Number) JsonPath.read(resultBody, "$.resultId")).intValue();

        mvc.perform(get("/api/diagnostic-results/" + resultId + "/summary").session(ownerSession.session()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.resultId").value(resultId));
        Session otherSession = login(other.getEmail());
        mvc.perform(get("/api/diagnostic-results/" + resultId + "/summary").session(otherSession.session()))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/diagnostic-results/" + resultId + "/summary"))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/assessment-attempts/" + attempt.getAttemptId() + "/diagnostic-result")
                        .session(otherSession.session()).header("X-CSRF-TOKEN", otherSession.csrf()))
                .andExpect(status().isNotFound());
        Session administratorSession = login(administrator.getEmail());
        mvc.perform(get("/api/diagnostic-results/" + resultId + "/summary").session(administratorSession.session()))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/assessment-attempts/" + attempt.getAttemptId() + "/diagnostic-result")
                        .session(administratorSession.session()).header("X-CSRF-TOKEN", administratorSession.csrf()))
                .andExpect(status().isForbidden());
    }

    @Test
    void standardQuestionsWithoutRubricPointsRemainUnevaluatedNotZero() throws Exception {
        User owner = createUser("no-rubric@example.com");
        Assessment assessment = new Assessment();
        assessment.setTitle("Unscored fixture");
        assessment = assessments.save(assessment);
        Competency competency = createCompetency("Privacy Awareness");
        Question question = addQuestion(assessment, competency, "Question without approved points", QuestionType.STANDARD, null);
        AssessmentAttempt attempt = new AssessmentAttempt();
        attempt.setUser(owner);
        attempt.setAssessment(assessment);
        attempt = attempts.save(attempt);
        answer(attempt, question, 0);

        Session session = login(owner.getEmail());
        mvc.perform(post("/api/assessment-attempts/" + attempt.getAttemptId() + "/diagnostic-result")
                        .session(session.session()).header("X-CSRF-TOKEN", session.csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.evaluationStatus").value("NOT_EVALUATED"))
                .andExpect(jsonPath("$.overallScore").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$.competencies[0].score").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$.competencies[0].unevaluatedStandardQuestionCount").value(1));
    }

    @Test
    void resultEndpointsRequireSessionAndAllowConfiguredFrontendPreflight() throws Exception {
        mvc.perform(get("/api/diagnostic-results/1/summary")).andExpect(status().isUnauthorized());
        mvc.perform(options("/api/assessment-attempts/1/diagnostic-result")
                        .header("Origin", "http://localhost:5173")
                        .header("Access-Control-Request-Method", "POST")
                        .header("Access-Control-Request-Headers", "content-type,x-csrf-token"))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header()
                        .string("Access-Control-Allow-Origin", "http://localhost:5173"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header()
                        .string("Access-Control-Allow-Credentials", "true"));
    }

    @Test
    void disablesLegacyDiagnosticResultCrudForAuthenticatedTeachers() throws Exception {
        User teacher = createUser("legacy-routes@example.com");
        Session session = login(teacher.getEmail());

        mvc.perform(get("/api/diagnostic-results").session(session.session()))
                .andExpect(status().isGone());
        mvc.perform(get("/api/diagnostic-results/1").session(session.session()))
                .andExpect(status().isGone());
        mvc.perform(post("/api/diagnostic-results").session(session.session())
                        .header("X-CSRF-TOKEN", session.csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"attemptId\":1,\"totalScore\":100}"))
                .andExpect(status().isGone());
        mvc.perform(put("/api/diagnostic-results/1").session(session.session())
                        .header("X-CSRF-TOKEN", session.csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"attemptId\":1,\"totalScore\":100}"))
                .andExpect(status().isGone());
        mvc.perform(delete("/api/diagnostic-results/1").session(session.session())
                        .header("X-CSRF-TOKEN", session.csrf()))
                .andExpect(status().isGone());
    }

    @Test
    void concurrentEvaluationRequestsReturnOnePersistedResult() throws Exception {
        User owner = createUser("concurrent-evaluation@example.com");
        Assessment assessment = new Assessment();
        assessment.setTitle("Concurrent evaluation fixture");
        assessment = assessments.save(assessment);
        Competency competency = createCompetency("Curriculum Alignment");
        Question question = addQuestion(assessment, competency, "Scored standard question", QuestionType.STANDARD,
                List.of(BigDecimal.ZERO, BigDecimal.valueOf(5)));
        AssessmentAttempt attempt = new AssessmentAttempt();
        attempt.setUser(owner);
        attempt.setAssessment(assessment);
        attempt = attempts.save(attempt);
        answer(attempt, question, 1);
        Integer attemptId = attempt.getAttemptId();
        Integer userId = owner.getUserId();

        try (var executor = Executors.newFixedThreadPool(2)) {
            CountDownLatch ready = new CountDownLatch(2);
            CountDownLatch start = new CountDownLatch(1);
            var first = executor.submit(() -> {
                ready.countDown();
                start.await();
                return evaluationService.evaluateAttempt(attemptId, userId);
            });
            var second = executor.submit(() -> {
                ready.countDown();
                start.await();
                return evaluationService.evaluateAttempt(attemptId, userId);
            });
            org.junit.jupiter.api.Assertions.assertTrue(ready.await(5, TimeUnit.SECONDS));
            start.countDown();
            Integer firstResultId = first.get(10, TimeUnit.SECONDS).resultId();
            Integer secondResultId = second.get(10, TimeUnit.SECONDS).resultId();
            org.junit.jupiter.api.Assertions.assertEquals(firstResultId, secondResultId);
        }
        org.junit.jupiter.api.Assertions.assertTrue(results.findByAttempt_AttemptId(attemptId).isPresent());
        org.junit.jupiter.api.Assertions.assertEquals(1,
                results.findByAttempt_AttemptId(attemptId).stream().count());
    }

    @Test
    void enforcesOneCompletedAttemptPerAssessmentReusesUnsubmittedAndListsTeacherHistory() throws Exception {
        User teacher = createUser("single-attempt@example.com");
        User administrator = createUser("single-attempt-admin@example.com", "Administrator");
        Assessment firstAssessment = new Assessment();
        firstAssessment.setTitle("Baseline Diagnostic");
        firstAssessment = assessments.save(firstAssessment);
        Assessment secondAssessment = new Assessment();
        secondAssessment.setTitle("Post-Training Diagnostic");
        secondAssessment = assessments.save(secondAssessment);
        Competency comp = createCompetency("Prompting Mastery");
        Question q1 = addQuestion(firstAssessment, comp, "Baseline item", QuestionType.STANDARD,
                List.of(BigDecimal.ONE, BigDecimal.valueOf(5)));

        // Calling POST /api/assessment-attempts repeatedly before submitting reuses the same attempt (no orphan bloat).
        String payload1 = "{\"userId\":" + teacher.getUserId() + ",\"assessmentId\":" + firstAssessment.getAssessmentId() + "}";
        String attemptBody1 = mvc.perform(post("/api/assessment-attempts")
                        .contentType(MediaType.APPLICATION_JSON).content(payload1))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String attemptBody2 = mvc.perform(post("/api/assessment-attempts")
                        .contentType(MediaType.APPLICATION_JSON).content(payload1))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        int attemptId1 = ((Number) JsonPath.read(attemptBody1, "$.attemptId")).intValue();
        int attemptId2 = ((Number) JsonPath.read(attemptBody2, "$.attemptId")).intValue();
        org.junit.jupiter.api.Assertions.assertEquals(attemptId1, attemptId2);

        // Submit and evaluate the first assessment.
        AssessmentAttempt attempt = attempts.findById(attemptId1).orElseThrow();
        answer(attempt, q1, 1);
        Session teacherSession = login(teacher.getEmail());
        String resultBody = mvc.perform(post("/api/assessment-attempts/" + attemptId1 + "/diagnostic-result")
                        .session(teacherSession.session()).header("X-CSRF-TOKEN", teacherSession.csrf()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        int resultId = ((Number) JsonPath.read(resultBody, "$.resultId")).intValue();

        // Retaking the SAME assessment is blocked with 409 Conflict, while a DIFFERENT assessment is allowed.
        mvc.perform(post("/api/assessment-attempts")
                        .contentType(MediaType.APPLICATION_JSON).content(payload1))
                .andExpect(status().isConflict());
        String payload2 = "{\"userId\":" + teacher.getUserId() + ",\"assessmentId\":" + secondAssessment.getAssessmentId() + "}";
        mvc.perform(post("/api/assessment-attempts")
                        .contentType(MediaType.APPLICATION_JSON).content(payload2))
                .andExpect(status().isCreated());

        // GET /api/diagnostic-results/mine lists completed assessments for this teacher and enforces Teacher role.
        mvc.perform(get("/api/diagnostic-results/mine").session(teacherSession.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].resultId").value(resultId))
                .andExpect(jsonPath("$[0].assessmentId").value(firstAssessment.getAssessmentId()))
                .andExpect(jsonPath("$[0].assessmentTitle").value("Baseline Diagnostic"))
                .andExpect(jsonPath("$[0].overallScore").value(100.0));
        mvc.perform(get("/api/diagnostic-results/mine").session(login(administrator.getEmail()).session()))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/diagnostic-results/mine"))
                .andExpect(status().isUnauthorized());
    }

    private Competency createCompetency(String name) {
        Competency competency = new Competency();
        competency.setName(name);
        return competencies.save(competency);
    }
}
