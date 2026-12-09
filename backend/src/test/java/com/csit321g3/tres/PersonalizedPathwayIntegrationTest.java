package com.csit321g3.tres;

import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.csit321g3.tres.entity.Assessment;
import com.csit321g3.tres.entity.AssessmentAttempt;
import com.csit321g3.tres.entity.Competency;
import com.csit321g3.tres.entity.CompetencyModule;
import com.csit321g3.tres.entity.DiagnosticResult;
import com.csit321g3.tres.entity.EvaluationStatus;
import com.csit321g3.tres.entity.LearningModule;
import com.csit321g3.tres.entity.LearningPathway;
import com.csit321g3.tres.entity.ModuleProgress;
import com.csit321g3.tres.entity.PathwayModule;
import com.csit321g3.tres.entity.ProgressStatus;
import com.csit321g3.tres.entity.Question;
import com.csit321g3.tres.entity.QuestionChoice;
import com.csit321g3.tres.entity.QuestionType;
import com.csit321g3.tres.entity.Response;
import com.csit321g3.tres.entity.Role;
import com.csit321g3.tres.entity.User;
import com.csit321g3.tres.entity.UserRole;
import com.csit321g3.tres.repository.AssessmentAttemptRepository;
import com.csit321g3.tres.repository.AssessmentRepository;
import com.csit321g3.tres.repository.CompetencyModuleRepository;
import com.csit321g3.tres.repository.CompetencyRepository;
import com.csit321g3.tres.repository.DiagnosticResultRepository;
import com.csit321g3.tres.repository.LearningModuleRepository;
import com.csit321g3.tres.repository.LearningPathwayRepository;
import com.csit321g3.tres.repository.ModuleProgressRepository;
import com.csit321g3.tres.repository.PathwayModuleRepository;
import com.csit321g3.tres.repository.QuestionRepository;
import com.csit321g3.tres.repository.ResponseRepository;
import com.csit321g3.tres.repository.RoleRepository;
import com.csit321g3.tres.repository.UserRepository;
import com.csit321g3.tres.repository.UserRoleRepository;
import com.jayway.jsonpath.JsonPath;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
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

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:pathway-display-tests;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.show-sql=false"
})
class PersonalizedPathwayIntegrationTest {
    @Autowired WebApplicationContext context;
    @Autowired UserRepository users;
    @Autowired UserRoleRepository userRoles;
    @Autowired RoleRepository roles;
    @Autowired AssessmentRepository assessments;
    @Autowired AssessmentAttemptRepository attempts;
    @Autowired DiagnosticResultRepository results;
    @Autowired LearningPathwayRepository pathways;
    @Autowired PathwayModuleRepository pathwayModules;
    @Autowired LearningModuleRepository modules;
    @Autowired ModuleProgressRepository progress;
    @Autowired CompetencyRepository competencies;
    @Autowired CompetencyModuleRepository competencyModules;
    @Autowired QuestionRepository questions;
    @Autowired ResponseRepository responses;
    @Autowired PasswordEncoder passwordEncoder;
    MockMvc mvc;

    @BeforeEach
    void setup() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    record Session(MockHttpSession session, String csrf) {}
    record ResultFixture(User owner, DiagnosticResult result) {}

    private User createUser(String roleName) {
        User user = new User();
        user.setEmail("pathway-" + UUID.randomUUID() + "@example.com");
        user.setPasswordHash(passwordEncoder.encode("pathway-test-only"));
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

    private Session login(String email) throws Exception {
        var csrfResponse = mvc.perform(get("/api/auth/csrf"))
                .andExpect(status().isOk()).andReturn();
        MockHttpSession session = (MockHttpSession) csrfResponse.getRequest().getSession();
        String oldId = session.getId();
        String csrf = JsonPath.read(csrfResponse.getResponse().getContentAsString(), "$.token");
        mvc.perform(post("/api/auth/login").session(session)
                        .with(request -> { request.setRequestedSessionId(oldId); return request; })
                        .header("X-CSRF-TOKEN", csrf).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"pathway-test-only\"}"))
                .andExpect(status().isNoContent());
        assertNotEquals(oldId, session.getId());
        var refreshed = mvc.perform(get("/api/auth/csrf").session(session))
                .andExpect(status().isOk()).andReturn();
        return new Session(session, JsonPath.read(refreshed.getResponse().getContentAsString(), "$.token"));
    }

    private ResultFixture createResult(User owner) {
        Assessment assessment = new Assessment();
        assessment.setTitle("PATH-02 integration fixture");
        assessment = assessments.save(assessment);
        AssessmentAttempt attempt = new AssessmentAttempt();
        attempt.setUser(owner);
        attempt.setAssessment(assessment);
        attempt = attempts.save(attempt);
        DiagnosticResult result = new DiagnosticResult();
        result.setAttempt(attempt);
        result.setEvaluationStatus(EvaluationStatus.COMPLETE);
        result.setTotalScore(java.math.BigDecimal.valueOf(50));
        result = results.save(result);
        return new ResultFixture(owner, result);
    }

    private LearningModule createModule(String title) {
        LearningModule module = new LearningModule();
        module.setTitle(title);
        module.setDescription(title + " description");
        return modules.save(module);
    }

    private void assign(LearningPathway pathway, LearningModule module, int sequenceNumber) {
        PathwayModule row = new PathwayModule();
        row.setPathway(pathway);
        row.setModule(module);
        row.setSequenceNumber(sequenceNumber);
        pathwayModules.save(row);
    }

    private void setProgress(User user, LearningModule module, ProgressStatus status, Instant updatedAt) {
        ModuleProgress row = new ModuleProgress();
        row.setUser(user);
        row.setModule(module);
        row.setStatus(status);
        row.setUpdatedAt(updatedAt);
        progress.save(row);
    }

    @Test
    void returnsOwnPathwayInSequenceWithProgressAndNextModule() throws Exception {
        User teacher = createUser(Role.TEACHER);
        ResultFixture fixture = createResult(teacher);
        LearningPathway pathway = new LearningPathway();
        pathway.setUser(teacher);
        pathway.setResult(fixture.result());
        pathway = pathways.save(pathway);

        LearningModule first = createModule("Completed Module");
        LearningModule next = createModule("In Progress Module");
        LearningModule later = createModule("Not Started Module");
        assign(pathway, later, 3);
        assign(pathway, first, 1);
        assign(pathway, next, 2);
        setProgress(teacher, first, ProgressStatus.COMPLETED, Instant.parse("2026-12-01T00:00:00Z"));
        setProgress(teacher, next, ProgressStatus.IN_PROGRESS, Instant.parse("2026-12-02T00:00:00Z"));

        Session session = login(teacher.getEmail());
        mvc.perform(get("/api/my-learning-pathways/" + fixture.result().getResultId())
                        .session(session.session()))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.resultId").value(fixture.result().getResultId()))
                .andExpect(jsonPath("$.pathwayId").value(pathway.getPathwayId()))
                .andExpect(jsonPath("$.modules.length()").value(3))
                .andExpect(jsonPath("$.modules[0].moduleId").value(first.getId()))
                .andExpect(jsonPath("$.modules[0].sequenceNumber").value(1))
                .andExpect(jsonPath("$.modules[0].status").value("COMPLETED"))
                .andExpect(jsonPath("$.modules[0].isNext").value(false))
                .andExpect(jsonPath("$.modules[1].moduleId").value(next.getId()))
                .andExpect(jsonPath("$.modules[1].status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.modules[1].isNext").value(true))
                .andExpect(jsonPath("$.modules[2].moduleId").value(later.getId()))
                .andExpect(jsonPath("$.modules[2].status").value("NOT_STARTED"))
                .andExpect(jsonPath("$.modules[2].isNext").value(false));

        setProgress(teacher, next, ProgressStatus.COMPLETED, Instant.parse("2026-12-03T00:00:00Z"));
        mvc.perform(get("/api/my-learning-pathways/" + fixture.result().getResultId())
                        .session(session.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.modules[1].isNext").value(false))
                .andExpect(jsonPath("$.modules[2].isNext").value(true));
    }

    @Test
    void returnsEmptyPathwayForOwnedResultWithoutAssignments() throws Exception {
        User teacher = createUser(Role.TEACHER);
        ResultFixture fixture = createResult(teacher);
        Session session = login(teacher.getEmail());

        mvc.perform(get("/api/my-learning-pathways/" + fixture.result().getResultId())
                        .session(session.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.modules").isEmpty());
    }

    @Test
    void protectsPathwayByTeacherRoleAndResultOwnership() throws Exception {
        User owner = createUser(Role.TEACHER);
        User otherTeacher = createUser(Role.TEACHER);
        User administrator = createUser("Administrator");
        ResultFixture fixture = createResult(owner);
        Session otherSession = login(otherTeacher.getEmail());
        Session adminSession = login(administrator.getEmail());

        mvc.perform(get("/api/my-learning-pathways/" + fixture.result().getResultId())
                        .session(otherSession.session()))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/my-learning-pathways/" + fixture.result().getResultId())
                        .session(adminSession.session()))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/my-learning-pathways/999999"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void allowsConfiguredFrontendCorsPreflight() throws Exception {
        mvc.perform(options("/api/my-learning-pathways/1")
                        .header("Origin", "http://localhost:5173")
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"))
                .andExpect(header().string("Access-Control-Allow-Credentials", "true"));
    }

    @Test
    void rejectsDuplicatePathwaysForSameOwnedResult() throws Exception {
        User teacher = createUser(Role.TEACHER);
        ResultFixture fixture = createResult(teacher);
        for (int index = 0; index < 2; index++) {
            LearningPathway pathway = new LearningPathway();
            pathway.setUser(teacher);
            pathway.setResult(fixture.result());
            pathways.save(pathway);
        }
        Session session = login(teacher.getEmail());

        mvc.perform(get("/api/my-learning-pathways/" + fixture.result().getResultId())
                        .session(session.session()))
                .andExpect(status().isConflict());
    }

    @Test
    void evaluationAutomaticallyGeneratesPrioritizedPersonalizedPathway() throws Exception {
        User teacher = createUser(Role.TEACHER);
        Assessment assessment = new Assessment();
        assessment.setTitle("Auto-Pathway Diagnostic");
        assessment = assessments.save(assessment);

        Competency weak = new Competency();
        weak.setName("Weak Competency");
        weak = competencies.save(weak);
        Competency strong = new Competency();
        strong.setName("Strong Competency");
        strong = competencies.save(strong);

        LearningModule weakMod = createModule("Weak Priority Module");
        LearningModule strongMod = createModule("Strong Enrichment Module");
        competencyModules.save(new CompetencyModule(weak, weakMod, 1));
        competencyModules.save(new CompetencyModule(strong, strongMod, 1));

        Question qWeak = new Question();
        qWeak.setAssessment(assessment);
        qWeak.setCompetencyId(weak.getCompetencyId());
        qWeak.setQuestionType(QuestionType.STANDARD);
        qWeak.setPrompt("Weak question");
        QuestionChoice wLow = new QuestionChoice();
        wLow.setLabel("Low");
        wLow.setPosition(1);
        wLow.setRubricPoints(BigDecimal.ONE);
        QuestionChoice wHigh = new QuestionChoice();
        wHigh.setLabel("High");
        wHigh.setPosition(2);
        wHigh.setRubricPoints(BigDecimal.valueOf(3));
        qWeak.setChoices(List.of(wLow, wHigh));
        qWeak = questions.save(qWeak);

        Question qStrong = new Question();
        qStrong.setAssessment(assessment);
        qStrong.setCompetencyId(strong.getCompetencyId());
        qStrong.setQuestionType(QuestionType.STANDARD);
        qStrong.setPrompt("Strong question");
        QuestionChoice sLow = new QuestionChoice();
        sLow.setLabel("Low");
        sLow.setPosition(1);
        sLow.setRubricPoints(BigDecimal.ONE);
        QuestionChoice sHigh = new QuestionChoice();
        sHigh.setLabel("High");
        sHigh.setPosition(2);
        sHigh.setRubricPoints(BigDecimal.valueOf(3));
        qStrong.setChoices(List.of(sLow, sHigh));
        qStrong = questions.save(qStrong);

        AssessmentAttempt attempt = new AssessmentAttempt();
        attempt.setUser(teacher);
        attempt.setAssessment(assessment);
        attempt = attempts.save(attempt);

        Response r1 = new Response();
        r1.setAttempt(attempt);
        r1.setQuestion(qWeak);
        r1.setChoice(qWeak.getChoices().get(0)); // 33.3% IMPROVEMENT
        responses.save(r1);

        Response r2 = new Response();
        r2.setAttempt(attempt);
        r2.setQuestion(qStrong);
        r2.setChoice(qStrong.getChoices().get(1)); // 100% STRENGTH
        responses.save(r2);

        Session session = login(teacher.getEmail());
        String evalBody = mvc.perform(post("/api/assessment-attempts/" + attempt.getAttemptId() + "/diagnostic-result")
                        .session(session.session()).header("X-CSRF-TOKEN", session.csrf()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        int resultId = ((Number) JsonPath.read(evalBody, "$.resultId")).intValue();

        mvc.perform(get("/api/my-learning-pathways/" + resultId).session(session.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.modules.length()").value(1))
                .andExpect(jsonPath("$.modules[0].moduleId").value(weakMod.getId()))
                .andExpect(jsonPath("$.modules[0].sequenceNumber").value(1))
                .andExpect(jsonPath("$.modules[0].isNext").value(true));

        mvc.perform(get("/api/my-learning-pathways/latest").session(session.session()))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.resultId").value(resultId))
                .andExpect(jsonPath("$.assessmentTitle").value("Auto-Pathway Diagnostic"))
                .andExpect(jsonPath("$.modules.length()").value(1))
                .andExpect(jsonPath("$.modules[0].moduleId").value(weakMod.getId()));
    }

    @Test
    void latestEndpointReturnsEmptyBeforeDiagnosticAndEnforcesTeacherRole() throws Exception {
        User teacher = createUser(Role.TEACHER);
        User administrator = createUser("Administrator");
        Session teacherSession = login(teacher.getEmail());
        Session adminSession = login(administrator.getEmail());

        mvc.perform(get("/api/my-learning-pathways/latest").session(teacherSession.session()))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.modules").isEmpty());

        mvc.perform(get("/api/my-learning-pathways/latest").session(adminSession.session()))
                .andExpect(status().isForbidden());

        mvc.perform(get("/api/my-learning-pathways/latest"))
                .andExpect(status().isUnauthorized());
    }
}
