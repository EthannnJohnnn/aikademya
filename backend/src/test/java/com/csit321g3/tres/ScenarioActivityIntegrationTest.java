package com.csit321g3.tres;

import com.csit321g3.tres.entity.*;
import com.csit321g3.tres.repository.*;
import com.jayway.jsonpath.JsonPath;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:scenario-activity",
    "spring.jpa.hibernate.ddl-auto=create-drop", "spring.jpa.show-sql=false"})
class ScenarioActivityIntegrationTest {
    @Autowired WebApplicationContext context;
    @Autowired UserRepository users;
    @Autowired RoleRepository roles;
    @Autowired UserRoleRepository assignments;
    @Autowired LearningModuleRepository modules;
    @Autowired LessonRepository lessons;
    @Autowired ScenarioOptionRepository options;
    @Autowired ScenarioResponseRepository responses;
    MockMvc mvc;
    User teacher;
    Long moduleId;
    Long lessonId;
    String path;

    @BeforeEach void setup() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        teacher = teacher();
        moduleId = module();
        lessonId = lesson(moduleId);
        path = "/api/modules/" + moduleId + "/lessons/" + lessonId + "/scenarios";
    }

    User teacher() {
        var user = new User();
        user.setEmail(java.util.UUID.randomUUID() + "@example.test");
        users.save(user);
        var assignment = new UserRole();
        assignment.setRole(roles.findFirstByRoleNameIgnoreCaseOrderByRoleIdAsc(Role.TEACHER).orElseThrow());
        assignment.setUser(user);
        assignments.save(assignment);
        return user;
    }

    Long module() {
        var module = new LearningModule();
        module.setTitle("Scenario Fixture");
        return modules.save(module).getId();
    }

    Long lesson(Long parentModuleId) {
        var lesson = new Lesson();
        lesson.setModule(modules.findById(parentModuleId).orElseThrow());
        lesson.setTitle("Verify classroom claims");
        lesson.setContentText("Read carefully before sharing.");
        return lessons.save(lesson).getId();
    }

    RequestPostProcessor as(User user) {
        return authentication(new UsernamePasswordAuthenticationToken(user.getUserId(), null, List.of()));
    }

    long createScenario(Long parentLessonId, String extraJson) throws Exception {
        String json = "{\"lessonId\":" + parentLessonId + ",\"situation\":\"An AI tool drafts quiz items.\"" + extraJson + "}";
        var result = mvc.perform(post("/api/scenarios").contentType("application/json").content(json))
            .andExpect(status().isCreated()).andReturn();
        return ((Number) JsonPath.read(result.getResponse().getContentAsString(), "$.id")).longValue();
    }

    String sampleOptions() {
        return ",\"options\":["
            + "{\"label\":\"Share immediately without checking\",\"feedback\":\"Unverified AI outputs may include factual errors or grade-level mismatches.\",\"recommended\":false,\"optionOrder\":2},"
            + "{\"label\":\"Verify facts against the curriculum guide first\",\"feedback\":\"Checking sources and curriculum standards ensures accurate, responsible classroom use.\",\"recommended\":true,\"optionOrder\":1}"
            + "]";
    }

    @Test void readsOrderedScenariosWithoutLeakingAnswersAndPreservesLegacyUpdates() throws Exception {
        mvc.perform(get(path).with(as(teacher))).andExpect(status().isOk()).andExpect(jsonPath("$").isEmpty());
        long legacy = createScenario(lessonId, "");
        long ordered = createScenario(lessonId, ",\"title\":\"Quiz review\",\"prompt\":\"What is your best next step?\","
            + "\"scenarioOrder\":1" + sampleOptions());
        long otherLesson = lesson(moduleId);
        createScenario(otherLesson, sampleOptions());

        // Legacy situation-only PUT preserves title, prompt, order, and authored options
        mvc.perform(put("/api/scenarios/" + ordered).contentType("application/json")
                .content("{\"lessonId\":" + lessonId + ",\"situation\":\"An AI tool drafts a Grade 7 science quiz.\"}"))
            .andExpect(status().isOk());

        mvc.perform(get(path).with(as(teacher))).andExpect(status().isOk())
            .andExpect(header().string("Cache-Control", "no-store"))
            .andExpect(jsonPath("$.length()").value(2))
            .andExpect(jsonPath("$[0].id").value(ordered))
            .andExpect(jsonPath("$[0].title").value("Quiz review"))
            .andExpect(jsonPath("$[0].situation").value("An AI tool drafts a Grade 7 science quiz."))
            .andExpect(jsonPath("$[0].prompt").value("What is your best next step?"))
            .andExpect(jsonPath("$[0].scenarioOrder").value(1))
            .andExpect(jsonPath("$[0].options.length()").value(2))
            .andExpect(jsonPath("$[0].options[0].optionOrder").value(1))
            .andExpect(jsonPath("$[0].options[0].label").value("Verify facts against the curriculum guide first"))
            .andExpect(jsonPath("$[0].options[0].feedback").doesNotExist())
            .andExpect(jsonPath("$[0].options[0].recommended").doesNotExist())
            .andExpect(jsonPath("$[0].attempt").doesNotExist())
            .andExpect(jsonPath("$[1].id").value(legacy))
            .andExpect(jsonPath("$[1].options").isEmpty());
    }

    @Test void rejectsInvalidAuthoringAndMismatchedHierarchyOrEmptyOptions() throws Exception {
        // Fewer than two options
        mvc.perform(post("/api/scenarios").contentType("application/json")
                .content("{\"lessonId\":" + lessonId + ",\"situation\":\"Example\",\"options\":[{\"label\":\"Only one\",\"feedback\":\"Need more\",\"recommended\":true}]}"))
            .andExpect(status().isBadRequest());
        // No recommended option
        mvc.perform(post("/api/scenarios").contentType("application/json")
                .content("{\"lessonId\":" + lessonId + ",\"situation\":\"Example\",\"options\":[{\"label\":\"A\",\"feedback\":\"No\",\"recommended\":false},{\"label\":\"B\",\"feedback\":\"No\",\"recommended\":false}]}"))
            .andExpect(status().isBadRequest());

        mvc.perform(get("/api/modules/0/lessons/" + lessonId + "/scenarios").with(as(teacher)))
            .andExpect(status().isBadRequest());
        mvc.perform(get("/api/modules/" + module() + "/lessons/" + lessonId + "/scenarios").with(as(teacher)))
            .andExpect(status().isNotFound());

        long legacyScenario = createScenario(lessonId, "");
        mvc.perform(put(path + "/" + legacyScenario + "/response").with(as(teacher)).with(csrf())
                .contentType("application/json").content("{\"optionId\":1}"))
            .andExpect(status().isConflict());

        long interactive = createScenario(lessonId, sampleOptions());
        long otherScenario = createScenario(lessonId, sampleOptions());
        Long foreignOptionId = options.findByScenarioIdInOrderByOptionOrderAscIdAsc(List.of(otherScenario)).getFirst().getId();
        mvc.perform(put(path + "/" + interactive + "/response").with(as(teacher)).with(csrf())
                .contentType("application/json").content("{\"optionId\":" + foreignOptionId + "}"))
            .andExpect(status().isNotFound());
        mvc.perform(put(path + "/" + interactive + "/response").with(as(teacher)).with(csrf())
                .contentType("application/json").content("{\"optionId\":0}"))
            .andExpect(status().isBadRequest());
    }

    @Test void checksCurrentTeacherCsrfAndConfiguredOrigin() throws Exception {
        long scenarioId = createScenario(lessonId, sampleOptions());
        Long optionId = options.findByScenarioIdInOrderByOptionOrderAscIdAsc(List.of(scenarioId)).getFirst().getId();
        String responsePath = path + "/" + scenarioId + "/response";

        mvc.perform(get(path)).andExpect(status().isUnauthorized());
        mvc.perform(put(responsePath).with(as(teacher)).contentType("application/json")
                .content("{\"optionId\":" + optionId + "}"))
            .andExpect(status().isForbidden());
        mvc.perform(options(responsePath).header("Origin", "http://localhost:5173")
                .header("Access-Control-Request-Method", "PUT")
                .header("Access-Control-Request-Headers", "Content-Type, X-CSRF-TOKEN"))
            .andExpect(status().isOk())
            .andExpect(header().string("Access-Control-Allow-Credentials", "true"));
        mvc.perform(options(path).header("Origin", "https://other.test").header("Access-Control-Request-Method", "GET"))
            .andExpect(status().isForbidden());

        assignments.deleteAll(assignments.findByUserUserId(teacher.getUserId()));
        mvc.perform(get(path).with(as(teacher))).andExpect(status().isForbidden());
        mvc.perform(put(responsePath).with(as(teacher)).with(csrf()).contentType("application/json")
                .content("{\"optionId\":" + optionId + "}"))
            .andExpect(status().isForbidden());
    }

    @Test void persistsFeedbackSupportsRetriesStaysPrivateAndCleansUpOnDelete() throws Exception {
        long scenarioId = createScenario(lessonId, sampleOptions());
        List<ScenarioOption> orderedOptions = options.findByScenarioIdInOrderByOptionOrderAscIdAsc(List.of(scenarioId));
        ScenarioOption recommended = orderedOptions.get(0);
        ScenarioOption nonRecommended = orderedOptions.get(1);
        String responsePath = path + "/" + scenarioId + "/response";

        // First pick non-recommended option
        mvc.perform(put(responsePath).with(as(teacher)).with(csrf()).contentType("application/json")
                .content("{\"optionId\":" + nonRecommended.getId() + "}"))
            .andExpect(status().isOk())
            .andExpect(header().string("Cache-Control", "no-store"))
            .andExpect(jsonPath("$.selectedOptionId").value(nonRecommended.getId()))
            .andExpect(jsonPath("$.recommended").value(false))
            .andExpect(jsonPath("$.feedback").value(nonRecommended.getFeedback()))
            .andExpect(jsonPath("$.respondedAt").isNotEmpty());

        // Concurrent retries to recommended option persist a single updated row
        var barrier = new CyclicBarrier(2);
        Callable<Integer> submit = () -> {
            barrier.await(5, TimeUnit.SECONDS);
            return mvc.perform(put(responsePath).with(as(teacher)).with(csrf()).contentType("application/json")
                    .content("{\"optionId\":" + recommended.getId() + "}"))
                .andReturn().getResponse().getStatus();
        };
        try (var workers = Executors.newFixedThreadPool(2)) {
            for (var reply : workers.invokeAll(List.of(submit, submit), 15, TimeUnit.SECONDS)) {
                assertEquals(200, reply.get());
            }
        }
        assertEquals(1, responses.count());

        // Reload restores recommended attempt for this teacher only
        mvc.perform(get(path).with(as(teacher))).andExpect(status().isOk())
            .andExpect(jsonPath("$[0].attempt.selectedOptionId").value(recommended.getId()))
            .andExpect(jsonPath("$[0].attempt.recommended").value(true))
            .andExpect(jsonPath("$[0].attempt.feedback").value(recommended.getFeedback()));

        mvc.perform(get(path).with(as(teacher()))).andExpect(status().isOk())
            .andExpect(jsonPath("$[0].attempt").doesNotExist());

        // An answer starts progress, but does not mark its lesson complete.
        mvc.perform(get("/api/module-progress/mine").with(as(teacher)))
            .andExpect(jsonPath("$.modules.length()").value(1))
            .andExpect(jsonPath("$.modules[0].status").value("IN_PROGRESS"));

        // Deleting scenario cascades cleanly to options and responses
        mvc.perform(delete("/api/scenarios/" + scenarioId)).andExpect(status().isNoContent());
        assertEquals(0, responses.count());
        assertEquals(0, options.findByScenarioIdInOrderByOptionOrderAscIdAsc(List.of(scenarioId)).size());
    }
}
