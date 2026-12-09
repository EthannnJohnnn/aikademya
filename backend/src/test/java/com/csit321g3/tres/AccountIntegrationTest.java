package com.csit321g3.tres;

import com.csit321g3.tres.entity.*;
import com.csit321g3.tres.repository.*;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
    "spring.datasource.url=jdbc:h2:mem:account-tests;DB_CLOSE_DELAY=-1",
    "spring.jpa.hibernate.ddl-auto=create-drop", "spring.jpa.show-sql=false"
})
class AccountIntegrationTest {
    @Autowired WebApplicationContext context;
    @Autowired UserRepository users;
    @Autowired UserRoleRepository assignments;
    @Autowired RoleRepository roles;
    @Autowired SchoolRepository schools;
    @Autowired DivisionRepository divisions;
    @Autowired PasswordEncoder encoder;
    @Autowired JdbcTemplate jdbc;
    MockMvc mvc;
    User teacher;
    User administrator;
    Integer schoolId;

    @BeforeEach void setup() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        assignments.deleteAll();
        users.deleteAll();
        schools.deleteAll();
        divisions.deleteAll();
        roles.deleteAll();
        Division division = new Division(); division.setName("Account test division"); divisions.save(division);
        School school = new School(); school.setSchoolName("Account test school"); school.setDivision(division);
        schoolId = schools.save(school).getSchoolId();
        teacher = account("teacher@example.com", school, "Teacher");
        administrator = account("administrator@example.com", school, "Administrator");
        account("both@example.com", null, "Teacher", "Administrator");
        account("unsupported@example.com", null, "Unsupported");
    }

    User account(String email, School school, String... roleNames) {
        User user = new User(); user.setEmail(email); user.setSchool(school);
        user.setPasswordHash(encoder.encode("account-test-only")); users.save(user);
        for (String name : roleNames) {
            Role role = new Role(); role.setRoleName(name); roles.save(role);
            UserRole assignment = new UserRole(); assignment.setUser(user); assignment.setRole(role);
            assignments.save(assignment);
        }
        return user;
    }

    record Token(MockHttpSession session, String value) {}
    Token token(MockHttpSession session) throws Exception {
        var request = get("/api/auth/csrf");
        if (session != null) request.session(session);
        var result = mvc.perform(request).andExpect(status().isOk()).andReturn();
        return new Token((MockHttpSession) result.getRequest().getSession(),
            JsonPath.read(result.getResponse().getContentAsString(), "$.token"));
    }

    MockHttpSession login(String email) throws Exception {
        Token csrf = token(null);
        mvc.perform(post("/api/auth/login").session(csrf.session())
            .header("X-CSRF-TOKEN", csrf.value()).contentType("application/json")
            .content("{\"email\":\"" + email + "\",\"password\":\"account-test-only\"}"))
            .andExpect(status().isNoContent());
        return csrf.session();
    }

    ResultActions update(MockHttpSession session, String body) throws Exception {
        Token csrf = token(session);
        return mvc.perform(patch("/api/account/me").session(csrf.session())
            .header("Origin", "http://localhost:5173").header("X-CSRF-TOKEN", csrf.value())
            .contentType("application/json").content(body));
    }

    @Test void readsOnlyCurrentAccountForTeacherAdministratorAndBothRoles() throws Exception {
        for (String email : new String[]{"teacher@example.com", "administrator@example.com", "both@example.com"}) {
            User user = users.findByEmailIgnoreCase(email).getFirst();
            mvc.perform(get("/api/account/me").session(login(email)).param("userId", "999")
                .header("Origin", "http://localhost:5173"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.userId").value(user.getUserId()))
                .andExpect(jsonPath("$.email").value(email)).andExpect(jsonPath("$.roles").isArray())
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.normalizedEmail").doesNotExist())
                .andExpect(header().string("Access-Control-Allow-Credentials", "true"));
        }
    }

    @Test void updatesEmailAndSessionWithoutChangingAssignmentsOrPassword() throws Exception {
        var session = login("teacher@example.com");
        String hash = teacher.getPasswordHash();
        update(session, "{\"email\":\" Updated@Example.com \",\"userId\":" + administrator.getUserId()
            + ",\"schoolId\":999,\"roles\":[\"Administrator\"],\"passwordHash\":\"ignored\"}")
            .andExpect(status().isOk()).andExpect(jsonPath("$.email").value("updated@example.com"))
            .andExpect(jsonPath("$.userId").value(teacher.getUserId()))
            .andExpect(jsonPath("$.schoolId").value(schoolId))
            .andExpect(jsonPath("$.roles[0]").value("Teacher"));
        assertEquals(hash, users.findById(teacher.getUserId()).orElseThrow().getPasswordHash());
        assertEquals("administrator@example.com", users.findById(administrator.getUserId()).orElseThrow().getEmail());
        mvc.perform(get("/api/auth/me").session(session)).andExpect(status().isOk())
            .andExpect(jsonPath("$.email").value("updated@example.com"));
        update(session, "{\"email\":\"updated@example.com\"}").andExpect(status().isOk());
        Token csrf = token(session);
        mvc.perform(post("/api/auth/logout").session(session).header("X-CSRF-TOKEN", csrf.value()))
            .andExpect(status().isNoContent());
        mvc.perform(get("/api/account/me").session(login("updated@example.com"))).andExpect(status().isOk());
        Token anonymous = token(null);
        mvc.perform(post("/api/auth/login").session(anonymous.session()).header("X-CSRF-TOKEN", anonymous.value())
            .contentType("application/json").content("{\"email\":\"teacher@example.com\",\"password\":\"account-test-only\"}"))
            .andExpect(status().isUnauthorized());
    }

    @Test void invalidAndDuplicateEmailsLeaveOriginalAccountUnchanged() throws Exception {
        var session = login("teacher@example.com");
        for (String body : new String[]{"{}", "{\"email\":null}", "{\"email\":\" \"}",
                "{\"email\":\"not-an-email\"}", "{\"email\":\"a@b\"}",
                "{\"email\":\"" + "a".repeat(255) + "@example.com\"}"}) {
            update(session, body).andExpect(status().isBadRequest());
        }
        update(session, "{\"email\":\" ADMINISTRATOR@example.com \"}").andExpect(status().isConflict());
        jdbc.update("insert into users (email) values (?)", " Legacy@Example.com ");
        update(session, "{\"email\":\"legacy@example.com\"}").andExpect(status().isConflict());
        assertEquals("teacher@example.com", users.findById(teacher.getUserId()).orElseThrow().getEmail());
    }

    @Test void requiresSessionCurrentRoleAndCsrf() throws Exception {
        mvc.perform(get("/api/account/me")).andExpect(status().isUnauthorized());
        update(null, "{\"email\":\"anonymous@example.com\"}").andExpect(status().isUnauthorized());
        var session = login("teacher@example.com");
        mvc.perform(patch("/api/account/me").session(session).contentType("application/json")
            .content("{\"email\":\"unprotected@example.com\"}")).andExpect(status().isForbidden());
        var unsupported = login("unsupported@example.com");
        mvc.perform(get("/api/account/me").session(unsupported)).andExpect(status().isForbidden());
        update(unsupported, "{\"email\":\"unsupported-new@example.com\"}").andExpect(status().isForbidden());
        assignments.deleteAll(assignments.findByUserUserId(teacher.getUserId()));
        mvc.perform(get("/api/account/me").session(session)).andExpect(status().isForbidden());
        update(session, "{\"email\":\"revoked@example.com\"}").andExpect(status().isForbidden());
        users.deleteById(teacher.getUserId());
        mvc.perform(get("/api/account/me").session(session)).andExpect(status().isUnauthorized());
    }

    @Test void patchCorsAllowsConfiguredOriginOnly() throws Exception {
        mvc.perform(options("/api/account/me").header("Origin", "http://localhost:5173")
            .header("Access-Control-Request-Method", "PATCH")
            .header("Access-Control-Request-Headers", "content-type,x-csrf-token"))
            .andExpect(status().isOk()).andExpect(header().string("Access-Control-Allow-Credentials", "true"))
            .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"));
        mvc.perform(options("/api/account/me").header("Origin", "https://untrusted.example")
            .header("Access-Control-Request-Method", "PATCH")).andExpect(status().isForbidden());
        update(login("administrator@example.com"), "{\"email\":\"admin-updated@example.com\"}")
            .andExpect(status().isOk()).andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"));
    }

    @Test void updatesFullNameReturnsSchoolAndDivisionAndChangesPasswordSecurely() throws Exception {
        var session = login("teacher@example.com");
        // Profile read includes schoolName and divisionName.
        mvc.perform(get("/api/account/me").session(session))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.schoolName").value("Account test school"))
            .andExpect(jsonPath("$.divisionName").value("Account test division"));

        // Save fullName along with email, and verify email-only updates preserve fullName.
        update(session, "{\"email\":\"teacher@example.com\",\"fullName\":\"  Maria   Santos  \"}")
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.fullName").value("Maria Santos"));
        update(session, "{\"email\":\"teacher@example.com\"}")
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.fullName").value("Maria Santos"));

        // Wrong current password -> 422; same new password -> 409; short password -> 400.
        Token csrf = token(session);
        mvc.perform(patch("/api/account/me/password").session(session)
            .header("X-CSRF-TOKEN", csrf.value()).contentType("application/json")
            .content("{\"currentPassword\":\"wrong-pass\",\"newPassword\":\"new-strong-pass\"}"))
            .andExpect(status().is(422));
        mvc.perform(patch("/api/account/me/password").session(session)
            .header("X-CSRF-TOKEN", csrf.value()).contentType("application/json")
            .content("{\"currentPassword\":\"account-test-only\",\"newPassword\":\"account-test-only\"}"))
            .andExpect(status().isConflict());
        mvc.perform(patch("/api/account/me/password").session(session)
            .header("X-CSRF-TOKEN", csrf.value()).contentType("application/json")
            .content("{\"currentPassword\":\"account-test-only\",\"newPassword\":\"short\"}"))
            .andExpect(status().isBadRequest());

        // Valid password change -> 204, and login now works with the new password (and rejects the old one).
        mvc.perform(patch("/api/account/me/password").session(session)
            .header("X-CSRF-TOKEN", csrf.value()).contentType("application/json")
            .content("{\"currentPassword\":\"account-test-only\",\"newPassword\":\"new-strong-pass\"}"))
            .andExpect(status().isNoContent());

        Token anonOld = token(null);
        mvc.perform(post("/api/auth/login").session(anonOld.session())
            .header("X-CSRF-TOKEN", anonOld.value()).contentType("application/json")
            .content("{\"email\":\"teacher@example.com\",\"password\":\"account-test-only\"}"))
            .andExpect(status().isUnauthorized());

        Token anonNew = token(null);
        mvc.perform(post("/api/auth/login").session(anonNew.session())
            .header("X-CSRF-TOKEN", anonNew.value()).contentType("application/json")
            .content("{\"email\":\"teacher@example.com\",\"password\":\"new-strong-pass\"}"))
            .andExpect(status().isNoContent());
    }
}
