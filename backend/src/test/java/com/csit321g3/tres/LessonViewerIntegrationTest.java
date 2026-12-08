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

@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:lesson-viewer",
    "spring.jpa.hibernate.ddl-auto=create-drop", "spring.jpa.show-sql=false"})
class LessonViewerIntegrationTest {
    @Autowired WebApplicationContext context;
    @Autowired UserRepository users;
    @Autowired RoleRepository roles;
    @Autowired UserRoleRepository assignments;
    @Autowired LearningModuleRepository modules;
    @Autowired LessonCompletionRepository completions;
    MockMvc mvc;
    User teacher;
    Long moduleId;
    String path;

    @BeforeEach void setup() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        teacher = teacher();
        moduleId = module();
        path = "/api/modules/" + moduleId + "/lessons";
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
        module.setTitle("Fixture");
        return modules.save(module).getId();
    }

    RequestPostProcessor as(User user) {
        return authentication(new UsernamePasswordAuthenticationToken(user.getUserId(), null, List.of()));
    }

    long lesson(Long parent, String fields) throws Exception {
        String json = "{\"moduleId\":" + parent + ",\"title\":\"Lesson\"" + fields + "}";
        var result = mvc.perform(post("/api/lessons").contentType("application/json").content(json))
            .andExpect(status().isCreated()).andReturn();
        return ((Number) JsonPath.read(result.getResponse().getContentAsString(), "$.id")).longValue();
    }

    @Test void readsOnlyModuleLessonsInStableOrderAndPreservesLegacyUpdates() throws Exception {
        mvc.perform(get(path).with(as(teacher))).andExpect(status().isOk()).andExpect(jsonPath("$").isEmpty());
        long legacy = lesson(moduleId, "");
        long first = lesson(moduleId, ",\"lessonOrder\":2,\"contentText\":\"Read\","
            + "\"imageUrl\":\"https://example.test/fig.png\",\"imageAlt\":\"Example figure\"");
        long tied = lesson(moduleId, ",\"lessonOrder\":2");
        lesson(module(), "");
        mvc.perform(put("/api/lessons/" + first).contentType("application/json")
            .content("{\"moduleId\":" + moduleId + ",\"title\":\"Revised\"}")).andExpect(status().isOk());
        mvc.perform(get(path).with(as(teacher))).andExpect(status().isOk())
            .andExpect(header().string("Cache-Control", "no-store"))
            .andExpect(jsonPath("$.length()").value(3))
            .andExpect(jsonPath("$[0].id").value(first)).andExpect(jsonPath("$[0].title").value("Revised"))
            .andExpect(jsonPath("$[0].lessonOrder").value(2)).andExpect(jsonPath("$[0].contentText").value("Read"))
            .andExpect(jsonPath("$[0].imageUrl").value("https://example.test/fig.png"))
            .andExpect(jsonPath("$[0].imageAlt").value("Example figure"))
            .andExpect(jsonPath("$[0].completed").value(false))
            .andExpect(jsonPath("$[1].id").value(tied)).andExpect(jsonPath("$[2].id").value(legacy));
    }

    @Test void rejectsInvalidAuthoringAndMissingOrMismatchedLessons() throws Exception {
        for (String field : List.of("\"lessonOrder\":0", "\"imageUrl\":\"file:/local\"",
                "\"imageUrl\":\"https://u:p@example.test/img\"", "\"title\":\"" + "x".repeat(256) + "\"")) {
            String json = "{\"moduleId\":" + moduleId + "," +
                (field.startsWith("\"title\"") ? "" : "\"title\":\"Lesson\",") + field + "}";
            mvc.perform(post("/api/lessons").contentType("application/json").content(json))
                .andExpect(status().isBadRequest());
        }
        mvc.perform(get("/api/modules/0/lessons").with(as(teacher))).andExpect(status().isBadRequest());
        mvc.perform(get("/api/modules/999999/lessons").with(as(teacher))).andExpect(status().isNotFound());
        long foreign = lesson(module(), ",\"contentText\":\"Hello\"");
        mvc.perform(put(path + "/" + foreign + "/completion").with(as(teacher)).with(csrf()))
            .andExpect(status().isNotFound());
        long empty = lesson(moduleId, "");
        mvc.perform(put(path + "/" + empty + "/completion").with(as(teacher)).with(csrf()))
            .andExpect(status().isConflict());
    }

    @Test void checksCurrentTeacherCsrfAndConfiguredOrigin() throws Exception {
        long id = lesson(moduleId, ",\"contentText\":\"Hello\"");
        String completion = path + "/" + id + "/completion";
        mvc.perform(get(path)).andExpect(status().isUnauthorized());
        mvc.perform(put(completion).with(as(teacher))).andExpect(status().isForbidden());
        mvc.perform(options(completion).header("Origin", "http://localhost:5173")
            .header("Access-Control-Request-Method", "PUT").header("Access-Control-Request-Headers", "X-CSRF-TOKEN"))
            .andExpect(status().isOk()).andExpect(header().string("Access-Control-Allow-Credentials", "true"));
        mvc.perform(options(path).header("Origin", "https://other.test").header("Access-Control-Request-Method", "GET"))
            .andExpect(status().isForbidden());
        assignments.deleteAll(assignments.findByUserUserId(teacher.getUserId()));
        mvc.perform(get(path).with(as(teacher))).andExpect(status().isForbidden());
        mvc.perform(put(completion).with(as(teacher)).with(csrf())).andExpect(status().isForbidden());
    }

    @Test void simultaneousAndRepeatedMarksPersistOnceAndStayPrivate() throws Exception {
        long id = lesson(moduleId, ",\"contentText\":\"Read this\"");
        String completion = path + "/" + id + "/completion";
        var barrier = new CyclicBarrier(2);
        Callable<Integer> mark = () -> {
            barrier.await(5, TimeUnit.SECONDS);
            return mvc.perform(put(completion).with(as(teacher)).with(csrf())).andReturn().getResponse().getStatus();
        };
        try (var workers = Executors.newFixedThreadPool(2)) {
            for (var reply : workers.invokeAll(List.of(mark, mark), 15, TimeUnit.SECONDS)) {
                assertEquals(204, reply.get());
            }
        }
        mvc.perform(put(completion).with(as(teacher)).with(csrf())).andExpect(status().isNoContent());
        assertEquals(1, completions.count());
        mvc.perform(get(path).with(as(teacher))).andExpect(jsonPath("$[0].completed").value(true));
        mvc.perform(get(path).with(as(teacher()))).andExpect(jsonPath("$[0].completed").value(false));
        mvc.perform(get("/api/module-progress/mine").with(as(teacher)))
            .andExpect(jsonPath("$.modules.length()").value(1))
            .andExpect(jsonPath("$.modules[0].status").value("COMPLETED"));
        mvc.perform(delete("/api/lessons/" + id)).andExpect(status().isNoContent());
        assertEquals(0, completions.count());
    }
}
