package com.csit321g3.tres;

import com.csit321g3.tres.dto.IssueCertificateRequest;
import com.csit321g3.tres.entity.*;
import com.csit321g3.tres.repository.*;
import com.csit321g3.tres.service.TeacherCertificateService;
import com.jayway.jsonpath.JsonPath;
import java.nio.file.*;
import java.util.concurrent.*;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.pdfbox.text.PDFTextStripper;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:certificate-tests;DB_CLOSE_DELAY=-1",
    "spring.jpa.hibernate.ddl-auto=create-drop", "spring.jpa.show-sql=false"})
class TeacherCertificateIntegrationTest {
    @Autowired WebApplicationContext context;
    @Autowired CertificateRepository certificates;
    @Autowired UserRepository users;
    @Autowired UserRoleRepository assignments;
    @Autowired RoleRepository roles;
    @Autowired LearningModuleRepository modules;
    @Autowired LessonRepository lessons;
    @Autowired LessonCompletionRepository lessonCompletions;
    @Autowired ScenarioRepository scenarios;
    @Autowired ScenarioOptionRepository scenarioOptions;
    @Autowired ScenarioResponseRepository scenarioResponses;
    @Autowired AssessmentRepository assessments;
    @Autowired AssessmentAttemptRepository attempts;
    @Autowired DiagnosticResultRepository diagnosticResults;
    @Autowired ModuleProgressRepository progress;
    @Autowired TeacherCertificateService service;
    MockMvc mvc;
    User teacher, other, admin;
    LearningModule module;

    @BeforeEach void setup() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        certificates.deleteAll();
        diagnosticResults.deleteAll();
        attempts.deleteAll();
        assessments.deleteAll();
        scenarioResponses.deleteAll();
        scenarioOptions.deleteAll();
        scenarios.deleteAll();
        lessonCompletions.deleteAll();
        lessons.deleteAll();
        progress.deleteAll();
        assignments.deleteAll();
        users.deleteAll();
        roles.deleteAll();
        modules.deleteAll();
        teacher = user("one@example.com", "Teacher"); other = user("two@example.com", "Teacher");
        admin = user("admin@example.com", "Administrator");
        module = new LearningModule(); module.setTitle("Inclusive teaching: practical foundations"); modules.save(module);
    }
    User user(String email, String roleName) {
        User u = new User(); u.setEmail(email); users.save(u);
        Role r = new Role(); r.setRoleName(roleName); roles.save(r);
        UserRole link = new UserRole(); link.setRole(r); link.setUser(u); assignments.save(link); return u;
    }
    Authentication auth(User u) {
        return new UsernamePasswordAuthenticationToken(u.getUserId(), null, AuthorityUtils.createAuthorityList("Teacher"));
    }
    ModuleProgress record(ProgressStatus status) {
        ModuleProgress p = new ModuleProgress(); p.setUser(teacher); p.setModule(module); p.setStatus(status); return progress.save(p);
    }
    void recordDiagnostic(User u) {
        Assessment a = new Assessment(); a.setTitle("Fixture Diagnostic"); assessments.save(a);
        AssessmentAttempt attempt = new AssessmentAttempt(); attempt.setUser(u); attempt.setAssessment(a); attempts.save(attempt);
        DiagnosticResult result = new DiagnosticResult(); result.setAttempt(attempt); result.setEvaluationStatus(EvaluationStatus.COMPLETE);
        diagnosticResults.save(result);
    }
    Lesson addLesson(String content) {
        Lesson l = new Lesson(); l.setModule(module); l.setTitle("Lesson 1"); l.setContentText(content); return lessons.save(l);
    }
    void completeModuleRequirements() {
        recordDiagnostic(teacher);
        Lesson l = addLesson("Core classroom AI literacy lesson.");
        lessonCompletions.save(new LessonCompletion(teacher, l));
        Scenario s = new Scenario(); s.setLesson(l); s.setSituation("Verify an AI draft."); scenarios.save(s);
        ScenarioOption wrong = scenarioOptions.save(new ScenarioOption(s, "Skip review", "Always review first.", false, 1));
        ScenarioOption right = scenarioOptions.save(new ScenarioOption(s, "Verify sources", "Great practice.", true, 2));
        assertNotNull(wrong.getId());
        scenarioResponses.save(new ScenarioResponse(teacher, s, right, java.time.Instant.now()));
        record(ProgressStatus.COMPLETED);
    }
    String issue(String name) throws Exception {
        return mvc.perform(post("/api/my-certificates/modules/" + module.getId()).with(authentication(auth(teacher)))
            .with(csrf().asHeader()).contentType("application/json").content("{\"recipientName\":\"" + name + "\"}"))
            .andExpect(status().isOk()).andExpect(header().string("Cache-Control", "no-store"))
            .andReturn().getResponse().getContentAsString();
    }

    @Test void requiresRealRecordedCompletionAndValidInput() throws Exception {
        mvc.perform(get("/api/my-certificates").with(authentication(auth(teacher))))
            .andExpect(status().isOk()).andExpect(content().json("[]"));
        // Even if module_progress says COMPLETED, missing diagnostic/lessons/scenarios keeps the certificate locked.
        record(ProgressStatus.COMPLETED);
        mvc.perform(get("/api/my-certificates").with(authentication(auth(teacher))))
            .andExpect(jsonPath("$[0].eligible").value(false));
        mvc.perform(post("/api/my-certificates/modules/" + module.getId()).with(authentication(auth(teacher)))
            .with(csrf().asHeader()).contentType("application/json").content("{\"recipientName\":\"Sample Teacher\"}"))
            .andExpect(status().isConflict());

        // Add lesson + interactive scenario, complete lesson, pick NON-recommended option -> still locked!
        Lesson l = addLesson("Core lesson");
        Scenario s = new Scenario(); s.setLesson(l); s.setSituation("Check claims"); scenarios.save(s);
        ScenarioOption wrong = scenarioOptions.save(new ScenarioOption(s, "Skip", "Verify first", false, 1));
        ScenarioOption right = scenarioOptions.save(new ScenarioOption(s, "Verify", "Recommended", true, 2));
        lessonCompletions.save(new LessonCompletion(teacher, l));
        ScenarioResponse resp = scenarioResponses.save(new ScenarioResponse(teacher, s, wrong, java.time.Instant.now()));
        mvc.perform(get("/api/my-certificates").with(authentication(auth(teacher))))
            .andExpect(jsonPath("$[0].eligible").value(false));

        // Pick recommended option, still missing diagnostic -> still locked!
        resp.setSelectedOption(right); scenarioResponses.save(resp);
        mvc.perform(get("/api/my-certificates").with(authentication(auth(teacher))))
            .andExpect(jsonPath("$[0].eligible").value(false));
        mvc.perform(post("/api/my-certificates/modules/" + module.getId()).with(authentication(auth(teacher)))
            .with(csrf().asHeader()).contentType("application/json").content("{\"recipientName\":\"Sample Teacher\"}"))
            .andExpect(status().isConflict());

        // Complete diagnostic -> now eligible!
        recordDiagnostic(teacher);
        mvc.perform(get("/api/my-certificates").with(authentication(auth(teacher))))
            .andExpect(jsonPath("$.length()").value(1)).andExpect(jsonPath("$[0].eligible").value(true));
        for (String name : new String[]{"", " ", "x".repeat(121), "\\uD83D\\uDE00"}) {
            mvc.perform(post("/api/my-certificates/modules/" + module.getId()).with(authentication(auth(teacher)))
                .with(csrf().asHeader()).contentType("application/json").content("{\"recipientName\":\"" + name + "\"}"))
                .andExpect(status().isBadRequest());
        }
        mvc.perform(post("/api/my-certificates/modules/999999").with(authentication(auth(teacher))).with(csrf().asHeader())
            .contentType("application/json").content("{\"recipientName\":\"Sample\"}"))
            .andExpect(status().isNotFound());
        assertEquals(0, certificates.count());
    }

    @Test void savesFrozenSnapshotAndMatchingPdfDespiteLaterProgressAndCatalogChanges() throws Exception {
        completeModuleRequirements();
        String first = issue("  María Peña  ");
        int id = JsonPath.read(first, "$.certificateId");
        assertEquals("María Peña", JsonPath.read(first, "$.recipientName"));
        progress.deleteAll(); module.setTitle("Changed title"); modules.save(module);
        String again = issue("Different Name");
        assertEquals(first, again);
        scenarioResponses.deleteAll(); scenarioOptions.deleteAll(); scenarios.deleteAll();
        lessonCompletions.deleteAll(); lessons.deleteAll(); modules.deleteAll();
        mvc.perform(get("/api/my-certificates").with(authentication(auth(teacher))))
            .andExpect(jsonPath("$[0].certificate.certificateId").value(id));
        byte[] bytes = mvc.perform(get("/api/my-certificates/" + id + "/pdf").with(authentication(auth(teacher))))
            .andExpect(status().isOk()).andExpect(content().contentType("application/pdf"))
            .andExpect(header().string("Cache-Control", "no-store")).andReturn().getResponse().getContentAsByteArray();
        try (var pdf = Loader.loadPDF(bytes)) {
            assertEquals(1, pdf.getNumberOfPages());
            String text = new PDFTextStripper().getText(pdf);
            assertTrue(text.contains("María Peña"));
            assertTrue(text.contains("Inclusive teaching: practical foundations"));
            assertTrue(text.contains((String) JsonPath.read(first, "$.verificationCode")));
            assertTrue(text.contains(((String) JsonPath.read(first, "$.issuedAt")).substring(0, 10)));
            assertTrue(text.contains("self-reported"));
            Files.write(Path.of("target/certificate-sample.pdf"), bytes);
            ImageIO.write(new PDFRenderer(pdf).renderImageWithDPI(0, 100), "png", Path.of("target/certificate-sample.png").toFile());
        }
    }

    @Test void blocksForeignLegacyRevokedRoleAndAnonymousAccessAndRequiresCsrf() throws Exception {
        completeModuleRequirements();
        int id = JsonPath.read(issue("Sample Teacher"), "$.certificateId");
        Certificate legacy = new Certificate(); legacy.setUser(teacher); legacy.setVerificationCode("legacy-code"); certificates.save(legacy);
        for (String suffix : new String[]{"", "/pdf"}) {
            mvc.perform(get("/api/my-certificates/" + id + suffix)).andExpect(status().isUnauthorized());
            mvc.perform(get("/api/my-certificates/" + id + suffix).with(authentication(auth(other)))).andExpect(status().isNotFound());
            mvc.perform(get("/api/my-certificates/" + legacy.getCertificateId() + suffix).with(authentication(auth(teacher))))
                .andExpect(status().isNotFound());
        }
        mvc.perform(get("/api/my-certificates").with(authentication(auth(admin)))).andExpect(status().isForbidden());
        mvc.perform(get("/api/my-certificates").param("userId", other.getUserId().toString()).with(authentication(auth(teacher))))
            .andExpect(status().isBadRequest());
        mvc.perform(post("/api/my-certificates/modules/" + module.getId()).with(authentication(auth(teacher)))
            .contentType("application/json").content("{\"recipientName\":\"Sample\"}"))
            .andExpect(status().isForbidden());
        assignments.deleteAll(assignments.findByUserUserId(teacher.getUserId()));
        mvc.perform(get("/api/my-certificates/" + id).with(authentication(auth(teacher)))).andExpect(status().isForbidden());
    }

    @Test void concurrentFirstRequestsReturnOneAward() throws Exception {
        completeModuleRequirements();
        CountDownLatch start = new CountDownLatch(1);
        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            Callable<Integer> call = () -> { start.await(); return service.issue(auth(teacher), module.getId(),
                new IssueCertificateRequest("Concurrent Teacher")).certificateId(); };
            Future<Integer> a = pool.submit(call), b = pool.submit(call); start.countDown();
            assertEquals(a.get(20, TimeUnit.SECONDS), b.get(20, TimeUnit.SECONDS));
            assertEquals(1, certificates.count());
        }
    }

    @Test void permitsConfiguredCredentialedCorsAndRejectsOtherOrigins() throws Exception {
        mvc.perform(options("/api/my-certificates/modules/1").header("Origin", "http://localhost:5173")
            .header("Access-Control-Request-Method", "POST").header("Access-Control-Request-Headers", "X-CSRF-TOKEN,Content-Type"))
            .andExpect(status().isOk()).andExpect(header().string("Access-Control-Allow-Credentials", "true"));
        mvc.perform(options("/api/my-certificates").header("Origin", "https://other.example")
            .header("Access-Control-Request-Method", "GET")).andExpect(status().isForbidden());
    }

    @Test void longAccentedNamesAndTitlesProduceReadableSinglePage() throws Exception {
        module.setTitle("Practical learning and inclusive classroom approaches ".repeat(4)); modules.save(module);
        completeModuleRequirements();
        String name = "María Peña del Rosario ".repeat(5).strip();
        int id = JsonPath.read(issue(name), "$.certificateId");
        byte[] bytes = mvc.perform(get("/api/my-certificates/" + id + "/pdf").with(authentication(auth(teacher))))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
        try (var pdf = Loader.loadPDF(bytes)) {
            assertEquals(1, pdf.getNumberOfPages());
            String text = new PDFTextStripper().getText(pdf).replaceAll("\\s+", " ");
            assertTrue(text.contains(name)); assertTrue(text.contains(module.getTitle().strip()));
            ImageIO.write(new PDFRenderer(pdf).renderImageWithDPI(0, 100), "png", Path.of("target/certificate-long.png").toFile());
        }
    }
}
