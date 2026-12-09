package com.csit321g3.tres;

import static org.assertj.core.api.Assertions.assertThat;

import com.csit321g3.tres.config.DemoDataSeeder;
import com.csit321g3.tres.repository.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

@SpringBootTest
@ActiveProfiles("demo")
@TestPropertySource(properties = {
    "spring.datasource.url=jdbc:h2:mem:demo-seeder-test;DB_CLOSE_DELAY=-1",
    "spring.jpa.hibernate.ddl-auto=create-drop",
    "spring.jpa.show-sql=false"
})
class DemoDataSeederTest {
    @Autowired DemoDataSeeder seeder;
    @Autowired UserRepository users;
    @Autowired CompetencyRepository competencies;
    @Autowired LearningModuleRepository modules;
    @Autowired LessonRepository lessons;
    @Autowired AssessmentRepository assessments;
    @Autowired QuestionRepository questions;

    @Test
    void seedsCurriculumAndRemainsIdempotentAcrossRestarts() {
        long initialUsers = users.count();
        long initialCompetencies = competencies.count();
        long initialModules = modules.count();
        long initialLessons = lessons.count();
        long initialAssessments = assessments.count();
        long initialQuestions = questions.count();

        assertThat(initialUsers).isEqualTo(4);
        assertThat(initialCompetencies).isEqualTo(5);
        assertThat(initialModules).isEqualTo(5);
        assertThat(initialLessons).isEqualTo(11);
        assertThat(initialAssessments).isEqualTo(1);
        assertThat(initialQuestions).isEqualTo(6);

        // Running again simulates restarting against the persistent H2 file DB
        seeder.seed();

        assertThat(users.count()).isEqualTo(initialUsers);
        assertThat(competencies.count()).isEqualTo(initialCompetencies);
        assertThat(modules.count()).isEqualTo(initialModules);
        assertThat(lessons.count()).isEqualTo(initialLessons);
        assertThat(assessments.count()).isEqualTo(initialAssessments);
        assertThat(questions.count()).isEqualTo(initialQuestions);
    }
}
