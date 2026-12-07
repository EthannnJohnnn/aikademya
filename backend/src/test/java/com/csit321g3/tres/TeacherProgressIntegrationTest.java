package com.csit321g3.tres;

import com.csit321g3.tres.entity.*;
import com.csit321g3.tres.repository.*;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest(properties = { "spring.datasource.url=jdbc:h2:mem:teacher-progress-tests;DB_CLOSE_DELAY=-1",
    "spring.jpa.hibernate.ddl-auto=create-drop", "spring.jpa.show-sql=false" })
class TeacherProgressIntegrationTest {
    @Autowired WebApplicationContext context;
    @Autowired UserRepository users;
    @Autowired RoleRepository roles;
    @Autowired UserRoleRepository assignments;
    @Autowired ModuleProgressRepository progress;
    @Autowired LearningModuleRepository modules;
    @Autowired PasswordEncoder passwords;
    MockMvc mvc;
    User teacher, other, admin;

    @BeforeEach void setup() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        progress.deleteAll(); assignments.deleteAll(); users.deleteAll(); modules.deleteAll(); roles.deleteAll();
        Role teacherRole = role("Teacher"), adminRole = role("Administrator");
        teacher = user("teacher@example.com", teacherRole);
        other = user("other@example.com", teacherRole);
        admin = user("admin@example.com", adminRole);
    }
    Role role(String name) { Role role = new Role(); role.setRoleName(name); return roles.save(role); }
    User user(String email, Role role) {
        User user = new User(); user.setEmail(email); user.setPasswordHash(passwords.encode("progress-test-only"));
        users.save(user); assign(user, role); return user;
    }
    void assign(User user, Role role) {
        UserRole link = new UserRole(); link.setUser(user); link.setRole(role); assignments.save(link);
    }
    LearningModule module(String title) {
        LearningModule value = new LearningModule(); value.setTitle(title); return modules.save(value);
    }
    ModuleProgress record(User user, LearningModule module, ProgressStatus status) {
        ModuleProgress row = new ModuleProgress(); row.setUser(user); row.setModule(module); row.setStatus(status);
        return progress.save(row);
    }
    MockHttpSession login(User user) throws Exception {
        var token = mvc.perform(get("/api/auth/csrf")).andExpect(status().isOk()).andReturn();
        var session = (MockHttpSession) token.getRequest().getSession();
        String csrfToken = JsonPath.read(token.getResponse().getContentAsString(), "$.token");
        mvc.perform(post("/api/auth/login").session(session).header("X-CSRF-TOKEN", csrfToken)
            .contentType("application/json").content("{\"email\":\"" + user.getEmail() + "\",\"password\":\"progress-test-only\"}"))
            .andExpect(status().isNoContent());
        return session;
    }

    @Test void ownModulesAreDistinctAndLegacyStatusesAreNotStarted() throws Exception {
        LearningModule first = module("Alpha"), second = module("Beta"), third = module("Gamma");
        record(teacher, first, ProgressStatus.IN_PROGRESS);
        var completed = record(teacher, first, ProgressStatus.COMPLETED);
        completed.setUpdatedAt(java.time.Instant.parse("2026-12-06T00:00:00Z")); progress.save(completed);
        record(teacher, second, ProgressStatus.IN_PROGRESS); record(teacher, third, null);
        record(other, module("Other teacher private module"), ProgressStatus.COMPLETED);
        mvc.perform(get("/api/module-progress/mine").session(login(teacher)))
            .andExpect(status().isOk()).andExpect(header().string("Cache-Control", "no-store"))
            .andExpect(jsonPath("$.modules.length()").value(3))
            .andExpect(jsonPath("$.modules[0].moduleId").value(first.getId()))
            .andExpect(jsonPath("$.modules[0].title").value("Alpha"))
            .andExpect(jsonPath("$.modules[0].status").value("COMPLETED"))
            .andExpect(jsonPath("$.modules[0].updatedAt").value("2026-12-06T00:00:00Z"))
            .andExpect(jsonPath("$.modules[1].status").value("IN_PROGRESS"))
            .andExpect(jsonPath("$.modules[2].status").value("NOT_STARTED"));
    }

    @Test void enforcesCurrentTeacherRoleAndNeverUsesAdministratorScope() throws Exception {
        mvc.perform(get("/api/module-progress/mine")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/module-progress/mine").session(login(admin))).andExpect(status().isForbidden());
        assign(teacher, assignments.findByUserUserId(admin.getUserId()).getFirst().getRole());
        record(other, module("Foreign"), ProgressStatus.COMPLETED);
        var session = login(teacher); // Both roles, no school: teacher view remains available and empty.
        mvc.perform(get("/api/module-progress/mine").session(session)).andExpect(status().isOk())
            .andExpect(jsonPath("$.modules").isEmpty());
        mvc.perform(get("/api/module-progress/mine").param("userId", other.getUserId().toString()).session(session))
            .andExpect(status().isBadRequest());
        assignments.deleteAll(assignments.findByUserUserId(teacher.getUserId()));
        mvc.perform(get("/api/module-progress/mine").session(session)).andExpect(status().isForbidden());
    }

    @Test void repeatedModuleCompletionPersistsAcrossRefreshAndNewLoginWithoutDoubleCounting() throws Exception {
        var module = module("Saved module");
        var row = record(teacher, module, ProgressStatus.NOT_STARTED);
        var session = login(teacher);
        String body = "{\"userId\":" + teacher.getUserId() + ",\"moduleId\":" + module.getId() + ",\"status\":\"COMPLETED\"}";
        String updatedAt = null;
        for (int i = 0; i < 2; i++) {
            mvc.perform(put("/api/module-progress/" + row.getProgressId()).session(session).with(csrf())
                .contentType("application/json").content(body)).andExpect(status().isOk()).andReturn();
            // Compare persisted timestamps; H2 rounds the initial Instant to microseconds.
            String actual = progress.findById(row.getProgressId()).orElseThrow().getUpdatedAt().toString();
            if (updatedAt != null) assertEquals(updatedAt, actual);
            updatedAt = actual;
        }
        for (var activeSession : new MockHttpSession[]{session, login(teacher)}) {
            mvc.perform(get("/api/module-progress/mine").session(activeSession)).andExpect(status().isOk())
                .andExpect(jsonPath("$.modules.length()").value(1))
                .andExpect(jsonPath("$.modules[0].status").value("COMPLETED"));
        }
        var outsider = login(other);
        mvc.perform(get("/api/module-progress/" + row.getProgressId()).session(outsider)).andExpect(status().isNotFound());
        mvc.perform(put("/api/module-progress/" + row.getProgressId()).session(outsider).with(csrf())
            .contentType("application/json").content(body)).andExpect(status().isForbidden());
        String spoofed = body.replace("\"userId\":" + teacher.getUserId(), "\"userId\":" + other.getUserId());
        mvc.perform(put("/api/module-progress/" + row.getProgressId()).session(outsider).with(csrf())
            .contentType("application/json").content(spoofed)).andExpect(status().isNotFound());
    }

    @Test void credentialedBrowserReadsSupportOnlyConfiguredOrigins() throws Exception {
        mvc.perform(options("/api/module-progress/mine").header("Origin", "http://localhost:5173")
            .header("Access-Control-Request-Method", "GET")).andExpect(status().isOk())
            .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"))
            .andExpect(header().string("Access-Control-Allow-Credentials", "true"));
        mvc.perform(get("/api/module-progress/mine").session(login(teacher)).header("Origin", "http://localhost:5173"))
            .andExpect(status().isOk()).andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"));
        mvc.perform(options("/api/module-progress/mine").header("Origin", "https://untrusted.example")
            .header("Access-Control-Request-Method", "GET")).andExpect(status().isForbidden());
    }
}
