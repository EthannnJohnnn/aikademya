package com.csit321g3.tres;

import com.csit321g3.tres.repository.ScenarioRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = {
    "spring.datasource.url=jdbc:h2:mem:scenario-schema-update",
    "spring.sql.init.mode=always",
    "spring.sql.init.schema-locations=classpath:mod03-legacy.sql",
    "spring.jpa.hibernate.ddl-auto=update"
})
class ScenarioSchemaUpdateTest {
    @Autowired ScenarioRepository scenarios;

    @Test void schemaUpdateRetainsExistingScenarioRowsWithNullableFields() {
        var rows = scenarios.findOrderedByLessonId(1L);
        assertEquals(1, rows.size());
        var legacy = rows.getFirst();
        assertEquals(1L, legacy.getId());
        assertEquals("A teacher receives an AI-generated summary with unverified citations.", legacy.getSituation());
        assertNull(legacy.getTitle());
        assertNull(legacy.getPrompt());
        assertNull(legacy.getScenarioOrder());
    }
}
