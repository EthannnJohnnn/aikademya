package com.csit321g3.tres;

import com.csit321g3.tres.repository.LessonRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = {
    "spring.datasource.url=jdbc:h2:mem:lesson-schema-update",
    "spring.sql.init.mode=always",
    "spring.sql.init.schema-locations=classpath:mod02-legacy.sql",
    "spring.jpa.hibernate.ddl-auto=update"
})
class LessonSchemaUpdateTest {
    @Autowired LessonRepository lessons;

    @Test void schemaUpdateRetainsExistingRowsAndMakesThemReadableInTheViewer() {
        var legacy = lessons.findForViewer(1L, 123).getFirst();
        assertEquals(1L, legacy.id());
        assertEquals("Pre-viewer lesson", legacy.title());
        assertNull(legacy.contentText());
        assertNull(legacy.imageUrl());
        assertNull(legacy.imageAlt());
        assertNull(legacy.lessonOrder());
        assertFalse(legacy.completed());
    }
}
