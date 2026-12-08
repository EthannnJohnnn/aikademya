package com.csit321g3.tres;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
    "spring.datasource.url=jdbc:h2:mem:certificate-legacy-access;DB_CLOSE_DELAY=-1",
    "spring.jpa.hibernate.ddl-auto=create-drop", "spring.jpa.show-sql=false"
})
class CertificateLegacyAccessTest {
    @Autowired WebApplicationContext context;

    @Test void legacyCrudCannotReadForeignRecordsOrManufactureAwards() throws Exception {
        var mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        mvc.perform(get("/api/certificates")).andExpect(status().isUnauthorized());
        for (String role : new String[]{"Teacher", "Administrator"}) {
            var identity = new UsernamePasswordAuthenticationToken(1, null, AuthorityUtils.createAuthorityList(role));
            mvc.perform(get("/api/certificates").with(authentication(identity))).andExpect(status().isForbidden());
            mvc.perform(get("/api/certificates/1").with(authentication(identity))).andExpect(status().isForbidden());
            mvc.perform(post("/api/certificates").with(authentication(identity)).with(csrf())
                .contentType("application/json").content("{\"userId\":1,\"verificationCode\":\"arbitrary\"}"))
                .andExpect(status().isForbidden());
            mvc.perform(put("/api/certificates/1").with(authentication(identity)).with(csrf())
                .contentType("application/json").content("{\"userId\":1,\"verificationCode\":\"arbitrary\"}"))
                .andExpect(status().isForbidden());
            mvc.perform(delete("/api/certificates/1").with(authentication(identity)).with(csrf()))
                .andExpect(status().isForbidden());
        }
    }
}
