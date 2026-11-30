package com.csit321g3.tres;

import com.csit321g3.tres.repository.UserRepository;
import com.jayway.jsonpath.JsonPath;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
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
    "spring.datasource.url=jdbc:h2:mem:registration-tests", "spring.jpa.hibernate.ddl-auto=create-drop",
    "spring.jpa.show-sql=false"
})
class RegistrationIntegrationTest {
    private static final String PASSWORD = "registration-fixture";
    @Autowired WebApplicationContext context;
    @Autowired UserRepository users;
    @Autowired PasswordEncoder passwords;
    @Autowired JdbcTemplate jdbc;
    MockMvc mvc;

    @BeforeEach void setup() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    record Client(MockHttpSession session, String token) {}
    Client newClient() throws Exception {
        var result = mvc.perform(get("/api/auth/csrf")).andExpect(status().isOk()).andReturn();
        return new Client((MockHttpSession) result.getRequest().getSession(),
            JsonPath.read(result.getResponse().getContentAsString(), "$.token"));
    }

    ResultActions submit(String path, Client client, String body) throws Exception {
        return mvc.perform(post("/api/auth/" + path).session(client.session())
            .header("X-CSRF-TOKEN", client.token()).contentType("application/json").content(body));
    }

    String credentials(String email, String password) {
        return "{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}";
    }

    @Test void registrationStoresHashAndExistingLoginReturnsOnlyTeacher() throws Exception {
        Client client = newClient();
        String body = """
            {"email":"  Teacher25@Example.com  ","password":"registration-fixture",
             "role":"Administrator","roles":["Administrator"],"roleId":99}
            """;
        submit("register", client, body).andExpect(status().isCreated()).andExpect(content().string(""));
        mvc.perform(get("/api/auth/me").session(client.session())).andExpect(status().isUnauthorized());
        var user = users.findByEmailIgnoreCase("teacher25@example.com").getFirst();
        assertEquals("teacher25@example.com", user.getEmail());
        assertTrue(passwords.matches(PASSWORD, user.getPasswordHash()));
        submit("login", client, credentials("TEACHER25@example.com", PASSWORD)).andExpect(status().isNoContent());
        mvc.perform(get("/api/auth/me").session(client.session())).andExpect(status().isOk())
            .andExpect(jsonPath("$.roles.length()").value(1)).andExpect(jsonPath("$.roles[0]").value("Teacher"))
            .andExpect(jsonPath("$.passwordHash").doesNotExist());
    }

    @Test void validatesCredentialsAndRequiresCsrf() throws Exception {
        Client client = newClient();
        String email = "invalid-input@example.com";
        mvc.perform(post("/api/auth/register").contentType("application/json").content(credentials(email, PASSWORD)))
            .andExpect(status().isForbidden());
        for (String body : List.of(credentials("bad-email", PASSWORD), credentials(email, "short"),
                credentials(email, "        "), credentials(email, "é".repeat(37)))) {
            submit("register", client, body).andExpect(status().isBadRequest());
        }
        assertTrue(users.findByEmailIgnoreCase(email).isEmpty());
    }

    @Test void reservesEmailsAlreadyUsedByLegacyAccounts() throws Exception {
        jdbc.update("insert into users (email) values (?)", " Legacy25@Example.com ");
        submit("register", newClient(), credentials("legacy25@example.com", PASSWORD)).andExpect(status().isConflict());
    }

    @Test void competingRegistrationsCreateExactlyOneTeacher() throws Exception {
        var start = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var clients = List.of(newClient(), newClient());
            var emails = List.of(" Race25@Example.com ", "race25@example.com");
            var requests = new java.util.ArrayList<java.util.concurrent.Future<Integer>>();
            for (int i = 0; i < clients.size(); i++) {
                Client client = clients.get(i);
                String body = credentials(emails.get(i), PASSWORD);
                requests.add(pool.submit(() -> {
                    assertTrue(start.await(5, TimeUnit.SECONDS));
                    return submit("register", client, body).andReturn().getResponse().getStatus();
                }));
            }
            start.countDown();
            var statuses = List.of(requests.get(0).get(10, TimeUnit.SECONDS), requests.get(1).get(10, TimeUnit.SECONDS));
            assertEquals(List.of(201, 409), statuses.stream().sorted().toList());
            assertEquals(1, users.findByEmailIgnoreCase("race25@example.com").size());
        }
    }
}
