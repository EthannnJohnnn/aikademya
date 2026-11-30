package com.csit321g3.tres;

import com.csit321g3.tres.entity.User;
import com.csit321g3.tres.repository.UserRepository;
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

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
    "spring.datasource.url=jdbc:h2:mem:auth-tests;DB_CLOSE_DELAY=-1",
    "spring.jpa.hibernate.ddl-auto=create-drop", "spring.jpa.show-sql=false"
})
class AuthIntegrationTest {
    @Autowired WebApplicationContext context;
    @Autowired UserRepository users;
    @Autowired org.springframework.jdbc.core.JdbcTemplate jdbc;
    @Autowired PasswordEncoder encoder;
    MockMvc mvc;

    @BeforeEach void setup() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        users.deleteAll();
        User user = new User();
        user.setEmail("teacher@example.com");
        user.setPasswordHash(encoder.encode("auth01-test-only"));
        users.save(user);
    }

    record Token(MockHttpSession session, String value) {}
    Token token(MockHttpSession session) throws Exception {
        var request = get("/api/auth/csrf");
        if (session != null) request.session(session);
        var result = mvc.perform(request).andExpect(status().isOk()).andReturn();
        return new Token((MockHttpSession) result.getRequest().getSession(),
            JsonPath.read(result.getResponse().getContentAsString(), "$.token"));
    }
    MockHttpSession login() throws Exception {
        Token csrf = token(null);
        String before = csrf.session().getId();
        mvc.perform(post("/api/auth/login").session(csrf.session())
            // Model the browser presenting the session ID issued by the CSRF request.
            .with(request -> {
                request.setRequestedSessionId(before);
                return request;
            })
            .header("X-CSRF-TOKEN", csrf.value()).contentType("application/json")
            .content("{\"email\":\"teacher@example.com\",\"password\":\"auth01-test-only\"}"))
            .andExpect(status().isNoContent());
        assertNotEquals(before, csrf.session().getId(), "Login must rotate the session ID");
        return csrf.session();
    }

    @Test void loginPersistsIdentityAndLogoutInvalidatesSession() throws Exception {
        mvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized());
        var session = login();
        mvc.perform(get("/api/auth/me").session(session)).andExpect(status().isOk())
            .andExpect(jsonPath("$.email").value("teacher@example.com"))
            .andExpect(jsonPath("$.userId").isNumber())
            .andExpect(jsonPath("$.roles").isArray())
            .andExpect(jsonPath("$.passwordHash").doesNotExist());
        Token csrf = token(session);
        mvc.perform(post("/api/auth/logout").session(session).header("X-CSRF-TOKEN", csrf.value()))
            .andExpect(status().isNoContent());
        assertTrue(session.isInvalid());
        mvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized());
    }

    @Test void wrongPasswordAndUnknownEmailReturn401WithoutAuthenticating() throws Exception {
        for (String email : new String[]{"teacher@example.com", "unknown@example.com"}) {
            Token csrf = token(null);
            mvc.perform(post("/api/auth/login").session(csrf.session())
                .header("X-CSRF-TOKEN", csrf.value()).contentType("application/json")
                .content("{\"email\":\"" + email + "\",\"password\":\"wrong-password\"}"))
                .andExpect(status().isUnauthorized());
            mvc.perform(get("/api/auth/me").session(csrf.session())).andExpect(status().isUnauthorized());
        }
    }

    @Test void legacyAndDuplicateAccountsFailClosed() throws Exception {
        User legacy = new User(); legacy.setEmail("legacy@example.com"); users.save(legacy);
        // Simulate a row written before normalized_email was introduced.
        jdbc.update("insert into users (email) values (?)", "TEACHER@example.com");
        for (String email : new String[]{"teacher@example.com", "legacy@example.com"}) {
            Token csrf = token(null);
            mvc.perform(post("/api/auth/login").session(csrf.session())
                .header("X-CSRF-TOKEN", csrf.value()).contentType("application/json")
                .content("{\"email\":\"" + email + "\",\"password\":\"auth01-test-only\"}"))
                .andExpect(status().isUnauthorized());
        }
    }

    @Test void csrfRequiredAndRotatedOnLogin() throws Exception {
        mvc.perform(post("/api/auth/login").contentType("application/json").content("{}"))
            .andExpect(status().isForbidden());
        Token old = token(null);
        mvc.perform(post("/api/auth/login").session(old.session()).header("X-CSRF-TOKEN", old.value())
            .contentType("application/json").content("{\"email\":\"teacher@example.com\",\"password\":\"auth01-test-only\"}"))
            .andExpect(status().isNoContent());
        mvc.perform(post("/api/auth/logout").session(old.session()).header("X-CSRF-TOKEN", old.value()))
            .andExpect(status().isForbidden());
        mvc.perform(get("/api/auth/me").session(old.session())).andExpect(status().isOk());
    }

    @Test void validationAndCors() throws Exception {
        Token csrf = token(null);
        mvc.perform(post("/api/auth/login").session(csrf.session()).header("X-CSRF-TOKEN", csrf.value())
            .contentType("application/json").content("{\"email\":\"bad\",\"password\":\"\"}"))
            .andExpect(status().isBadRequest());
        mvc.perform(options("/api/auth/login").header("Origin", "http://localhost:5173")
            .header("Access-Control-Request-Method", "POST")
            .header("Access-Control-Request-Headers", "content-type,x-csrf-token"))
            .andExpect(status().isOk()).andExpect(header().string("Access-Control-Allow-Credentials", "true"));
        mvc.perform(options("/api/auth/login").header("Origin", "https://untrusted.example")
            .header("Access-Control-Request-Method", "POST")).andExpect(status().isForbidden());
    }
}
