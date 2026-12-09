package com.csit321g3.tres;

import com.csit321g3.tres.entity.*;
import com.csit321g3.tres.repository.*;
import com.jayway.jsonpath.JsonPath;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
    "spring.datasource.url=jdbc:h2:mem:admin02-integration",
    "spring.jpa.hibernate.ddl-auto=create-drop",
    "spring.jpa.show-sql=false"
})
class AdminContentIntegrationTest {
    @Autowired WebApplicationContext context;
    @Autowired UserRepository users;
    @Autowired RoleRepository roles;
    @Autowired UserRoleRepository assignments;
    @Autowired CompetencyModuleRepository mappings;
    MockMvc mvc;
    User admin;
    User teacher;

    @BeforeEach void setup() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        admin = userWithRole("Administrator");
        teacher = userWithRole(Role.TEACHER);
    }

    User userWithRole(String roleName) {
        Role role = roles.findFirstByRoleNameIgnoreCaseOrderByRoleIdAsc(roleName).orElseGet(() -> {
            Role created = new Role();
            created.setRoleName(roleName);
            return roles.save(created);
        });
        User user = new User();
        user.setEmail(java.util.UUID.randomUUID() + "@example.test");
        users.save(user);
        UserRole link = new UserRole();
        link.setUser(user);
        link.setRole(role);
        assignments.save(link);
        return user;
    }

    RequestPostProcessor as(User user) {
        return authentication(new UsernamePasswordAuthenticationToken(user.getUserId(), null, List.of()));
    }

    @Test void enforcesAdministratorAuthorizationCsrfAndCorsOnContentManagement() throws Exception {
        mvc.perform(get("/api/admin/content/modules")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/admin/content/modules").with(as(teacher))).andExpect(status().isForbidden());
        mvc.perform(post("/api/admin/content/modules").with(as(admin))
                .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"No CSRF\"}"))
            .andExpect(status().isForbidden());
        mvc.perform(options("/api/admin/content/modules")
                .header("Origin", "http://localhost:5173")
                .header("Access-Control-Request-Method", "DELETE")
                .header("Access-Control-Request-Headers", "Content-Type, X-CSRF-TOKEN"))
            .andExpect(status().isOk())
            .andExpect(header().string("Access-Control-Allow-Credentials", "true"));
        mvc.perform(options("/api/admin/content/modules")
                .header("Origin", "https://untrusted.test")
                .header("Access-Control-Request-Method", "GET"))
            .andExpect(status().isForbidden());
        // Platform-wide Administrator without a school assignment can manage learning content
        mvc.perform(get("/api/admin/content/modules").with(as(admin)))
            .andExpect(status().isOk())
            .andExpect(header().string("Cache-Control", "no-store"));
    }

    @Test void managesModulesLessonsAndInteractiveScenariosWithValidationAndDeleteGuards() throws Exception {
        // Validation check
        mvc.perform(post("/api/admin/content/modules").with(as(admin)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"   \"}"))
            .andExpect(status().isBadRequest());

        // Create & update module
        String modBody = mvc.perform(post("/api/admin/content/modules").with(as(admin)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"Responsible AI\",\"description\":\"Initial description\"}"))
            .andExpect(status().isCreated())
            .andExpect(header().string("Cache-Control", "no-store"))
            .andExpect(jsonPath("$.lessonCount").value(0))
            .andReturn().getResponse().getContentAsString();
        long moduleId = ((Number) JsonPath.read(modBody, "$.id")).longValue();

        mvc.perform(put("/api/admin/content/modules/" + moduleId).with(as(admin)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"Responsible and Ethical Use of AI\",\"description\":\"Updated description\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.title").value("Responsible and Ethical Use of AI"))
            .andExpect(jsonPath("$.description").value("Updated description"));

        // Create & update lesson
        String lessonBody = mvc.perform(post("/api/admin/content/lessons").with(as(admin)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"moduleId\":" + moduleId + ",\"title\":\"Transparency in grading\","
                    + "\"contentText\":\"Explain AI usage clearly.\",\"imageUrl\":\"https://example.test/img.png\","
                    + "\"imageAlt\":\"Diagram\",\"lessonOrder\":1}"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.scenarioCount").value(0))
            .andReturn().getResponse().getContentAsString();
        long lessonId = ((Number) JsonPath.read(lessonBody, "$.id")).longValue();

        mvc.perform(put("/api/admin/content/lessons/" + lessonId).with(as(admin)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"moduleId\":" + moduleId + ",\"title\":\"Transparency in classroom AI\","
                    + "\"contentText\":\"Explain AI policies clearly.\",\"lessonOrder\":2}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.title").value("Transparency in classroom AI"))
            .andExpect(jsonPath("$.lessonOrder").value(2));

        // Create & update interactive scenario with options & feedback
        String scenarioJson = "{\"lessonId\":" + lessonId + ",\"title\":\"Student essay check\","
            + "\"situation\":\"A student turns in an AI-assisted outline.\",\"prompt\":\"What should you do?\","
            + "\"scenarioOrder\":1,\"options\":["
            + "{\"label\":\"Discuss acceptable use and ask for revision notes\",\"feedback\":\"Promotes integrity and learning.\",\"recommended\":true,\"optionOrder\":1},"
            + "{\"label\":\"Fail the student immediately without conversation\",\"feedback\":\"Discuss expectations first.\",\"recommended\":false,\"optionOrder\":2}"
            + "]}";
        String scenarioBody = mvc.perform(post("/api/admin/content/scenarios").with(as(admin)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(scenarioJson))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.options.length()").value(2))
            .andExpect(jsonPath("$.options[0].feedback").value("Promotes integrity and learning."))
            .andExpect(jsonPath("$.options[0].recommended").value(true))
            .andReturn().getResponse().getContentAsString();
        long scenarioId = ((Number) JsonPath.read(scenarioBody, "$.id")).longValue();

        mvc.perform(get("/api/admin/content/lessons/" + lessonId + "/scenarios").with(as(admin)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].id").value(scenarioId))
            .andExpect(jsonPath("$[0].options[0].recommended").value(true));

        // Deletion guards return 409 while children exist
        mvc.perform(delete("/api/admin/content/lessons/" + lessonId).with(as(admin)).with(csrf()))
            .andExpect(status().isConflict());
        mvc.perform(delete("/api/admin/content/modules/" + moduleId).with(as(admin)).with(csrf()))
            .andExpect(status().isConflict());

        // Delete bottom-up succeeds cleanly
        mvc.perform(delete("/api/admin/content/scenarios/" + scenarioId).with(as(admin)).with(csrf()))
            .andExpect(status().isNoContent());
        mvc.perform(delete("/api/admin/content/lessons/" + lessonId).with(as(admin)).with(csrf()))
            .andExpect(status().isNoContent());
        mvc.perform(delete("/api/admin/content/modules/" + moduleId).with(as(admin)).with(csrf()))
            .andExpect(status().isNoContent());
    }

    @Test void managesCompetencyModuleMappingsAndServesOrderedPath01Endpoint() throws Exception {
        String compBody = mvc.perform(post("/api/admin/content/competencies").with(as(admin)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Prompt Construction\"}"))
            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        int competencyId = ((Number) JsonPath.read(compBody, "$.competencyId")).intValue();

        String modABody = mvc.perform(post("/api/admin/content/modules").with(as(admin)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"Effective Prompt Engineering for Teachers\",\"description\":\"Craft clear prompts.\"}"))
            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        long modA = ((Number) JsonPath.read(modABody, "$.id")).longValue();

        String modBBody = mvc.perform(post("/api/admin/content/modules").with(as(admin)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"Prompt Foundations\",\"description\":\"Start with clear goals.\"}"))
            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        long modB = ((Number) JsonPath.read(modBBody, "$.id")).longValue();

        // Assign two modules out of order, then verify teacher PATH-01 read sorts by displayOrder asc
        mvc.perform(put("/api/admin/content/competencies/" + competencyId + "/modules/" + modA).with(as(admin)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"displayOrder\":2}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.displayOrder").value(2));
        mvc.perform(put("/api/admin/content/competencies/" + competencyId + "/modules/" + modB).with(as(admin)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"displayOrder\":1}"))
            .andExpect(status().isOk());

        // Teacher-scoped PATH-01 endpoint checks auth, role, 404, and exact response shape
        mvc.perform(get("/api/competencies/" + competencyId + "/modules")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/competencies/999999/modules").with(as(teacher))).andExpect(status().isNotFound());
        mvc.perform(get("/api/competencies/" + competencyId + "/modules").with(as(teacher)))
            .andExpect(status().isOk())
            .andExpect(header().string("Cache-Control", "no-store"))
            .andExpect(jsonPath("$.length()").value(2))
            .andExpect(jsonPath("$[0].id").value(modB))
            .andExpect(jsonPath("$[0].title").value("Prompt Foundations"))
            .andExpect(jsonPath("$[0].description").value("Start with clear goals."))
            .andExpect(jsonPath("$[0].displayOrder").value(1))
            .andExpect(jsonPath("$[1].id").value(modA))
            .andExpect(jsonPath("$[1].displayOrder").value(2));

        // Update display order (upsert without duplicating) and remove mapping
        mvc.perform(put("/api/admin/content/competencies/" + competencyId + "/modules/" + modA).with(as(admin)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"displayOrder\":1}"))
            .andExpect(status().isOk());
        mvc.perform(delete("/api/admin/content/competencies/" + competencyId + "/modules/" + modB).with(as(admin)).with(csrf()))
            .andExpect(status().isNoContent());

        mvc.perform(get("/api/competencies/" + competencyId + "/modules").with(as(teacher)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].id").value(modA));

        // Deleting a mapped module cleans up its competency link cleanly
        mvc.perform(delete("/api/admin/content/modules/" + modA).with(as(admin)).with(csrf()))
            .andExpect(status().isNoContent());
        mvc.perform(get("/api/competencies/" + competencyId + "/modules").with(as(teacher)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$").isEmpty());
    }

    @Test void uploadsValidImageRejectsInvalidFormatsAndServesToAuthenticatedUsers() throws Exception {
        byte[] pngHeader = new byte[] {
            (byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 13
        };
        MockMultipartFile validPng = new MockMultipartFile("file", "diagram.png", "image/png", pngHeader);
        MockMultipartFile fakeImage = new MockMultipartFile("file", "script.png", "image/png", "<svg/>".getBytes());

        mvc.perform(multipart("/api/admin/content/images").file(validPng).with(as(teacher)).with(csrf()))
            .andExpect(status().isForbidden());
        mvc.perform(multipart("/api/admin/content/images").file(fakeImage).with(as(admin)).with(csrf()))
            .andExpect(status().isBadRequest());

        String uploadBody = mvc.perform(multipart("/api/admin/content/images").file(validPng).with(as(admin)).with(csrf()))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.contentType").value("image/png"))
            .andExpect(jsonPath("$.filename").value("diagram.png"))
            .andReturn().getResponse().getContentAsString();
        String imageUrl = JsonPath.read(uploadBody, "$.url");

        // Unauthenticated requests are denied; authenticated Teacher receives the uploaded image bytes
        mvc.perform(get(imageUrl)).andExpect(status().isUnauthorized());
        mvc.perform(get(imageUrl).with(as(teacher)))
            .andExpect(status().isOk())
            .andExpect(header().string("Content-Type", "image/png"))
            .andExpect(header().string("X-Content-Type-Options", "nosniff"))
            .andExpect(content().bytes(pngHeader));

        // LessonRequest accepts the uploaded /api/images/{id} URL
        String modBody = mvc.perform(post("/api/admin/content/modules").with(as(admin)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"Visual Module\"}"))
            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        long moduleId = ((Number) JsonPath.read(modBody, "$.id")).longValue();

        mvc.perform(post("/api/admin/content/lessons").with(as(admin)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"moduleId\":" + moduleId + ",\"title\":\"Illustrated Lesson\","
                    + "\"imageUrl\":\"" + imageUrl + "\",\"imageAlt\":\"Uploaded diagram\"}"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.imageUrl").value(imageUrl));
    }

    @Test void reordersLessonsAndMappingsAtomicallyAndManagesCompetencyLifecycle() throws Exception {
        String modBody = mvc.perform(post("/api/admin/content/modules").with(as(admin)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"Reorder Module\"}"))
            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        long mod1 = ((Number) JsonPath.read(modBody, "$.id")).longValue();

        String mod2Body = mvc.perform(post("/api/admin/content/modules").with(as(admin)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"Second Module\"}"))
            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        long mod2 = ((Number) JsonPath.read(mod2Body, "$.id")).longValue();

        long lesson1 = ((Number) JsonPath.read(mvc.perform(post("/api/admin/content/lessons").with(as(admin)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"moduleId\":" + mod1 + ",\"title\":\"First\",\"lessonOrder\":1}"))
            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(), "$.id")).longValue();
        long lesson2 = ((Number) JsonPath.read(mvc.perform(post("/api/admin/content/lessons").with(as(admin)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"moduleId\":" + mod1 + ",\"title\":\"Second\",\"lessonOrder\":2}"))
            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(), "$.id")).longValue();

        mvc.perform(put("/api/admin/content/modules/" + mod1 + "/lessons/reorder").with(as(admin)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"ids\":[" + lesson2 + "," + lesson1 + "]}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].id").value(lesson2))
            .andExpect(jsonPath("$[0].lessonOrder").value(1))
            .andExpect(jsonPath("$[1].id").value(lesson1))
            .andExpect(jsonPath("$[1].lessonOrder").value(2));

        mvc.perform(put("/api/admin/content/modules/" + mod1 + "/lessons/reorder").with(as(admin)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"ids\":[" + lesson1 + "]}"))
            .andExpect(status().isBadRequest());

        // Competency create, duplicate conflict, rename, mapping reorder, and delete
        int comp1 = ((Number) JsonPath.read(mvc.perform(post("/api/admin/content/competencies").with(as(admin)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Privacy Basics\"}"))
            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(), "$.competencyId")).intValue();

        mvc.perform(post("/api/admin/content/competencies").with(as(admin)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"privacy basics\"}"))
            .andExpect(status().isConflict());

        mvc.perform(put("/api/admin/content/competencies/" + comp1).with(as(admin)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Data Privacy Awareness\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.name").value("Data Privacy Awareness"));

        mvc.perform(put("/api/admin/content/competencies/" + comp1 + "/modules/" + mod1).with(as(admin)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"displayOrder\":1}"))
            .andExpect(status().isOk());
        mvc.perform(put("/api/admin/content/competencies/" + comp1 + "/modules/" + mod2).with(as(admin)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"displayOrder\":2}"))
            .andExpect(status().isOk());

        mvc.perform(put("/api/admin/content/competencies/" + comp1 + "/modules/reorder").with(as(admin)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"ids\":[" + mod2 + "," + mod1 + "]}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].id").value(mod2))
            .andExpect(jsonPath("$[0].displayOrder").value(1))
            .andExpect(jsonPath("$[1].id").value(mod1))
            .andExpect(jsonPath("$[1].displayOrder").value(2));

        mvc.perform(delete("/api/admin/content/competencies/" + comp1).with(as(admin)).with(csrf()))
            .andExpect(status().isNoContent());
    }

    @Test void managesDiagnosticAssessmentsAndQuestionsWithAdminAuthorization() throws Exception {
        // Non-admin teacher is rejected
        mvc.perform(get("/api/admin/content/assessments").with(as(teacher)))
            .andExpect(status().isForbidden());

        int compId = ((Number) JsonPath.read(mvc.perform(post("/api/admin/content/competencies").with(as(admin)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Diagnostic Prompting\"}"))
            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(), "$.competencyId")).intValue();

        String createdAssessment = mvc.perform(post("/api/admin/content/assessments").with(as(admin)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"Term 1 AI Diagnostic\"}"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.title").value("Term 1 AI Diagnostic"))
            .andExpect(jsonPath("$.questionCount").value(0))
            .andReturn().getResponse().getContentAsString();
        int assessmentId = ((Number) JsonPath.read(createdAssessment, "$.id")).intValue();

        // Duplicate diagnostic title returns 409
        mvc.perform(post("/api/admin/content/assessments").with(as(admin)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"term 1 ai diagnostic\"}"))
            .andExpect(status().isConflict());

        // Create scored diagnostic question
        String createdQuestion = mvc.perform(post("/api/admin/content/questions").with(as(admin)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"assessmentId\":" + assessmentId + ",\"competencyId\":" + compId
                    + ",\"questionType\":\"STANDARD\",\"prompt\":\"How should you review AI-generated quiz items?\","
                    + "\"choices\":[\"Use directly\",\"Review for accuracy\"],\"choicePoints\":[0,3]}"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.choices[1].rubricPoints").value(3))
            .andReturn().getResponse().getContentAsString();
        int questionId = ((Number) JsonPath.read(createdQuestion, "$.id")).intValue();

        // List questions and confirm assessment questionCount updates
        mvc.perform(get("/api/admin/content/assessments/" + assessmentId + "/questions").with(as(admin)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].id").value(questionId))
            .andExpect(jsonPath("$[0].choices.length()").value(2));

        // Cannot delete assessment while questions exist
        mvc.perform(delete("/api/admin/content/assessments/" + assessmentId).with(as(admin)).with(csrf()))
            .andExpect(status().isConflict());

        // Delete question then assessment cleanly
        mvc.perform(delete("/api/admin/content/questions/" + questionId).with(as(admin)).with(csrf()))
            .andExpect(status().isNoContent());
        mvc.perform(delete("/api/admin/content/assessments/" + assessmentId).with(as(admin)).with(csrf()))
            .andExpect(status().isNoContent());
    }
}
