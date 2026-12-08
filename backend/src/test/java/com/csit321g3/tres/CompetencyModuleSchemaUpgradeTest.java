package com.csit321g3.tres;

import com.csit321g3.tres.repository.CompetencyModuleRepository;
import com.csit321g3.tres.repository.CompetencyRepository;
import com.csit321g3.tres.repository.LearningModuleRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = {
    "spring.datasource.url=jdbc:h2:mem:admin02-schema-update",
    "spring.sql.init.mode=always",
    "spring.sql.init.schema-locations=classpath:admin02-legacy.sql",
    "spring.jpa.hibernate.ddl-auto=update"
})
class CompetencyModuleSchemaUpgradeTest {
    @Autowired CompetencyRepository competencies;
    @Autowired LearningModuleRepository modules;
    @Autowired CompetencyModuleRepository mappings;

    @Test void schemaUpdatePreservesExistingCompetenciesAndModulesAndAddsEmptyMappingTable() {
        assertEquals(1, competencies.count());
        assertEquals(1, modules.count());
        assertTrue(mappings.findMappedModules(1).isEmpty());
    }
}
