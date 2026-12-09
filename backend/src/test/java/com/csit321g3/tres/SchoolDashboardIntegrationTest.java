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

@SpringBootTest(properties = {
    "spring.datasource.url=jdbc:h2:mem:school-dashboard-tests;DB_CLOSE_DELAY=-1",
    "spring.jpa.hibernate.ddl-auto=create-drop", "spring.jpa.show-sql=false"
})
class SchoolDashboardIntegrationTest {
    @Autowired WebApplicationContext context;
    @Autowired UserRepository users;
    @Autowired RoleRepository roles;
    @Autowired UserRoleRepository assignments;
    @Autowired SchoolRepository schools;
    @Autowired DivisionRepository divisions;
    @Autowired ModuleProgressRepository progress;
    @Autowired LearningModuleRepository modules;
    @Autowired PasswordEncoder passwords;
    MockMvc mvc;
    User administrator, teacher, outsider;
    School school, otherSchool;
    Role adminRole, teacherRole;

    @BeforeEach void setup() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        progress.deleteAll(); assignments.deleteAll(); users.deleteAll();
        modules.deleteAll(); schools.deleteAll(); divisions.deleteAll(); roles.deleteAll();
        adminRole = role("Administrator"); teacherRole = role("Teacher");
        Division division = new Division(); division.setName("Test division"); divisions.save(division);
        school = school("School A", division); otherSchool = school("School B", division);
        administrator = user("admin-a@example.com", school, adminRole);
        teacher = user("teacher-a@example.com", school, teacherRole);
        outsider = user("teacher-b@example.com", otherSchool, teacherRole);
    }

    Role role(String name) { Role role = new Role(); role.setRoleName(name); return roles.save(role); }
    School school(String name, Division division) {
        School value = new School(); value.setSchoolName(name); value.setDivision(division); return schools.save(value);
    }
    User user(String email, School school, Role... userRoles) {
        User value = new User(); value.setEmail(email); value.setSchool(school);
        value.setPasswordHash(passwords.encode("school-test-only")); users.save(value);
        for (Role role : userRoles) {
            UserRole link = new UserRole(); link.setUser(value); link.setRole(role); assignments.save(link);
        }
        return value;
    }
    MockHttpSession login(User user) throws Exception {
        var token = mvc.perform(get("/api/auth/csrf")).andExpect(status().isOk()).andReturn();
        var session = (MockHttpSession) token.getRequest().getSession();
        String csrf = JsonPath.read(token.getResponse().getContentAsString(), "$.token");
        mvc.perform(post("/api/auth/login").session(session).header("X-CSRF-TOKEN", csrf)
            .contentType("application/json").content("{\"email\":\"" + user.getEmail() + "\",\"password\":\"school-test-only\"}"))
            .andExpect(status().isNoContent());
        return session;
    }

    @Test void readsOnlyCurrentSchoolTeachersAndRejectsClientScopeSelectors() throws Exception {
        user("admin-only@example.com", school, adminRole);
        user("both@example.com", school, adminRole, teacherRole);
        var session = login(administrator);
        mvc.perform(get("/api/school-dashboard").session(session)).andExpect(status().isOk())
            .andExpect(header().string("Cache-Control", "no-store"))
            .andExpect(jsonPath("$.schoolId").value(school.getSchoolId()))
            .andExpect(jsonPath("$.schoolName").value("School A"))
            .andExpect(jsonPath("$.teachers.length()").value(2))
            .andExpect(jsonPath("$.teachers[0].email").value("both@example.com"))
            .andExpect(jsonPath("$.teachers[1].email").value("teacher-a@example.com"))
            .andExpect(jsonPath("$.teachers[0].passwordHash").doesNotExist());
        for (String parameter : new String[]{"schoolId", "userId"}) {
            mvc.perform(get("/api/school-dashboard").param(parameter, otherSchool.getSchoolId().toString()).session(session))
                .andExpect(status().isBadRequest());
        }
        mvc.perform(get("/api/school-dashboard/" + otherSchool.getSchoolId()).session(session))
            .andExpect(status().isNotFound());
    }

    @Test void deniesAnonymousTeacherAndAdministratorWithoutSchool() throws Exception {
        mvc.perform(get("/api/school-dashboard")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/school-dashboard").session(login(teacher))).andExpect(status().isForbidden());
        User unassigned = user("no-school@example.com", null, adminRole);
        mvc.perform(get("/api/school-dashboard").session(login(unassigned))).andExpect(status().isForbidden());
    }

    @Test void rechecksRevokedRolesAndChangedSchoolOnExistingSessions() throws Exception {
        var session = login(administrator);
        administrator.setSchool(otherSchool); users.save(administrator);
        mvc.perform(get("/api/school-dashboard").session(session)).andExpect(status().isOk())
            .andExpect(jsonPath("$.schoolId").value(otherSchool.getSchoolId()))
            .andExpect(jsonPath("$.teachers.length()").value(1))
            .andExpect(jsonPath("$.teachers[0].email").value(outsider.getEmail()));
        assignments.deleteAll(assignments.findByUserUserId(administrator.getUserId()));
        mvc.perform(get("/api/school-dashboard").session(session)).andExpect(status().isForbidden());
        users.delete(administrator);
        mvc.perform(get("/api/school-dashboard").session(session)).andExpect(status().isUnauthorized());
    }

    @Test void emptySchoolAndCorsAreHandled() throws Exception {
        User emptyAdmin = user("empty@example.com", school("Empty school", school.getDivision()), adminRole);
        mvc.perform(get("/api/school-dashboard").session(login(emptyAdmin))).andExpect(status().isOk())
            .andExpect(jsonPath("$.teachers").isEmpty());
        mvc.perform(options("/api/school-dashboard").header("Origin", "http://localhost:5173")
            .header("Access-Control-Request-Method", "GET")).andExpect(status().isOk())
            .andExpect(header().string("Access-Control-Allow-Credentials", "true"));
        mvc.perform(options("/api/school-dashboard").header("Origin", "https://untrusted.example")
            .header("Access-Control-Request-Method", "GET")).andExpect(status().isForbidden());
    }

    LearningModule module(String title) {
        LearningModule module = new LearningModule(); module.setTitle(title); return modules.save(module);
    }
    ModuleProgress progress(User user, LearningModule module, ProgressStatus status) {
        ModuleProgress row = new ModuleProgress(); row.setUser(user); row.setModule(module); row.setStatus(status);
        if (status != null) row.setUpdatedAt(java.time.Instant.parse("2026-12-05T00:00:00Z"));
        return progress.save(row);
    }

    @Test void aggregatesPersistedStatusesWithoutCountingDuplicateOrForeignSchoolLinks() throws Exception {
        var first = module("First"); var second = module("Second"); var third = module("Legacy");
        progress(teacher, first, ProgressStatus.COMPLETED);
        progress(teacher, first, ProgressStatus.IN_PROGRESS); // Historical duplicate.
        progress(teacher, second, ProgressStatus.IN_PROGRESS);
        progress(teacher, third, null); // Existing row with no status.
        progress(outsider, first, ProgressStatus.COMPLETED);
        user("zero@example.com", school, teacherRole);
        mvc.perform(get("/api/school-dashboard").session(login(administrator))).andExpect(status().isOk())
            .andExpect(jsonPath("$.teachers.length()").value(2))
            .andExpect(jsonPath("$.teachers[0].total").value(3))
            .andExpect(jsonPath("$.teachers[0].started").value(2))
            .andExpect(jsonPath("$.teachers[0].completed").value(1))
            .andExpect(jsonPath("$.teachers[0].lastUpdated").value("2026-12-05T00:00:00Z"))
            .andExpect(jsonPath("$.teachers[1].total").value(0))
            .andExpect(jsonPath("$.teachers[1].completed").value(0));
    }

    @Test void progressReadsCannotBypassSchoolAndOwnerRestrictions() throws Exception {
        var module = module("Shared");
        var own = progress(teacher, module, ProgressStatus.IN_PROGRESS);
        var foreign = progress(outsider, module, ProgressStatus.COMPLETED);
        mvc.perform(get("/api/module-progress")).andExpect(status().isUnauthorized());
        var adminSession = login(administrator);
        mvc.perform(get("/api/module-progress").session(adminSession)).andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1)).andExpect(jsonPath("$[0].userId").value(teacher.getUserId()));
        mvc.perform(get("/api/module-progress/" + foreign.getProgressId()).session(adminSession)).andExpect(status().isNotFound());
        var teacherSession = login(teacher);
        mvc.perform(get("/api/module-progress/" + own.getProgressId()).session(teacherSession)).andExpect(status().isOk());
        mvc.perform(get("/api/module-progress/" + foreign.getProgressId()).session(teacherSession)).andExpect(status().isNotFound());
        mvc.perform(get("/api/module-progress").session(teacherSession)).andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1));
    }

    @Test void persistedProgressUpdatesFlowIntoDashboardAndMutationsRequireSchoolAdminAndCsrf() throws Exception {
        var module = module("Linked module");
        var teacherSession = login(teacher);
        var adminSession = login(administrator);
        String body = "{\"userId\":" + teacher.getUserId() + ",\"moduleId\":" + module.getId() + "}";
        // Teachers cannot manually forge module progress writes; CSRF is also required.
        mvc.perform(post("/api/module-progress").session(teacherSession).with(csrf())
            .contentType("application/json").content(body)).andExpect(status().isForbidden());
        mvc.perform(post("/api/module-progress").session(adminSession).contentType("application/json").content(body))
            .andExpect(status().isForbidden());
        var created = mvc.perform(post("/api/module-progress").session(adminSession).with(csrf())
            .contentType("application/json").content(body)).andExpect(status().isCreated())
            .andExpect(jsonPath("$.status").value("NOT_STARTED")).andReturn();
        int id = JsonPath.read(created.getResponse().getContentAsString(), "$.progressId");
        String completed = body.substring(0, body.length() - 1) + ",\"status\":\"COMPLETED\"}";
        mvc.perform(put("/api/module-progress/" + id).session(teacherSession).with(csrf())
            .contentType("application/json").content(completed)).andExpect(status().isForbidden());
        mvc.perform(put("/api/module-progress/" + id).session(adminSession).with(csrf())
            .contentType("application/json").content(completed)).andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("COMPLETED")).andExpect(jsonPath("$.updatedAt").isString());
        // Older clients omitting status must preserve the persisted state on the same link.
        mvc.perform(put("/api/module-progress/" + id).session(adminSession).with(csrf())
            .contentType("application/json").content(body)).andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("COMPLETED"));
        mvc.perform(get("/api/school-dashboard").session(adminSession)).andExpect(status().isOk())
            .andExpect(jsonPath("$.teachers[0].completed").value(1));
        mvc.perform(put("/api/module-progress/" + id).session(adminSession).with(csrf())
            .contentType("application/json").content(completed.replace("COMPLETED", "FAKE"))).andExpect(status().isBadRequest());
        // Admin cannot mutate a teacher in another school.
        String outsiderBody = "{\"userId\":" + outsider.getUserId() + ",\"moduleId\":" + module.getId() + ",\"status\":\"COMPLETED\"}";
        mvc.perform(post("/api/module-progress").session(adminSession).with(csrf())
            .contentType("application/json").content(outsiderBody)).andExpect(status().isForbidden());
        mvc.perform(delete("/api/module-progress/" + id).session(teacherSession).with(csrf())).andExpect(status().isForbidden());
        mvc.perform(delete("/api/module-progress/" + id).session(adminSession).with(csrf())).andExpect(status().isNoContent());
    }

    @Test void legacyIdentityCrudCannotRewriteSchoolOrGrantAdministratorAccess() throws Exception {
        var session = login(teacher);
        for (String resource : new String[]{"users", "user-roles", "roles", "schools"}) {
            mvc.perform(get("/api/" + resource)).andExpect(status().isUnauthorized());
            mvc.perform(get("/api/" + resource).session(session)).andExpect(status().isForbidden());
            mvc.perform(post("/api/" + resource).session(session).with(csrf())
                .contentType("application/json").content("{}" )).andExpect(status().isForbidden());
            mvc.perform(put("/api/" + resource + "/" + teacher.getUserId()).session(session).with(csrf())
                .contentType("application/json").content("{}" )).andExpect(status().isForbidden());
        }
        // Dashboard administrators do not implicitly gain user/role management permissions.
        mvc.perform(get("/api/users").session(login(administrator))).andExpect(status().isForbidden());
    }
}
