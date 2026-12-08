package com.csit321g3.tres;

import com.csit321g3.tres.entity.Assessment;
import com.csit321g3.tres.entity.AssessmentAttempt;
import com.csit321g3.tres.entity.DiagnosticResult;
import com.csit321g3.tres.entity.EvaluationStatus;
import com.csit321g3.tres.entity.LearningModule;
import com.csit321g3.tres.entity.LearningPathway;
import com.csit321g3.tres.entity.Lesson;
import com.csit321g3.tres.entity.LessonCompletion;
import com.csit321g3.tres.entity.ModuleProgress;
import com.csit321g3.tres.entity.PathwayModule;
import com.csit321g3.tres.entity.ProgressStatus;
import com.csit321g3.tres.entity.Role;
import com.csit321g3.tres.entity.User;
import com.csit321g3.tres.entity.UserRole;
import com.csit321g3.tres.repository.AssessmentAttemptRepository;
import com.csit321g3.tres.repository.AssessmentRepository;
import com.csit321g3.tres.repository.DiagnosticResultRepository;
import com.csit321g3.tres.repository.LearningModuleRepository;
import com.csit321g3.tres.repository.LearningPathwayRepository;
import com.csit321g3.tres.repository.LessonCompletionRepository;
import com.csit321g3.tres.repository.LessonRepository;
import com.csit321g3.tres.repository.ModuleProgressRepository;
import com.csit321g3.tres.repository.PathwayModuleRepository;
import com.csit321g3.tres.repository.RoleRepository;
import com.csit321g3.tres.repository.UserRepository;
import com.csit321g3.tres.repository.UserRoleRepository;
import java.time.Instant;
import java.util.List;
import org.springframework.boot.SpringApplication;
import org.springframework.security.crypto.password.PasswordEncoder;

/** Test-classpath-only fixture for manually verifying the PATH-02 teacher pathway page. */
public class PersonalizedPathwayBrowserApplication {
    public static void main(String[] args) {
        var context = SpringApplication.run(AikademyaApplication.class,
                "--spring.datasource.url=jdbc:h2:mem:pathway-browser;DB_CLOSE_DELAY=-1",
                "--spring.jpa.hibernate.ddl-auto=create-drop",
                "--spring.jpa.show-sql=false",
                "--server.address=127.0.0.1",
                "--server.port=8081",
                "--aikademya.auth.allowed-origins=http://localhost:5173,http://127.0.0.1:5173,http://localhost:5174",
                "--spring.h2.console.enabled=false");

        RoleRepository roles = context.getBean(RoleRepository.class);
        Role teacherRole = roles.findFirstByRoleNameIgnoreCaseOrderByRoleIdAsc(Role.TEACHER).orElseThrow();
        UserRepository users = context.getBean(UserRepository.class);
        UserRoleRepository userRoles = context.getBean(UserRoleRepository.class);
        PasswordEncoder passwords = context.getBean(PasswordEncoder.class);
        User teacher = createTeacher(users, userRoles, passwords, teacherRole);

        Assessment assessment = new Assessment();
        assessment.setTitle("PATH-02 display fixture (not scored)");
        assessment = context.getBean(AssessmentRepository.class).save(assessment);
        AssessmentAttempt attempt = new AssessmentAttempt();
        attempt.setUser(teacher);
        attempt.setAssessment(assessment);
        attempt = context.getBean(AssessmentAttemptRepository.class).save(attempt);
        DiagnosticResult result = new DiagnosticResult();
        result.setAttempt(attempt);
        result.setEvaluationStatus(EvaluationStatus.NOT_EVALUATED);
        result.setTotalScore(null);
        result = context.getBean(DiagnosticResultRepository.class).save(result);

        LearningPathway pathway = new LearningPathway();
        pathway.setUser(teacher);
        pathway.setResult(result);
        pathway = context.getBean(LearningPathwayRepository.class).save(pathway);

        LearningModule completed = createModule(context.getBean(LearningModuleRepository.class),
                "PATH-02 Test: Prompt Practice", "Completed sample module.");
        LearningModule inProgress = createModule(context.getBean(LearningModuleRepository.class),
                "PATH-02 Test: Verify Content", "In-progress sample module.");
        LearningModule notStarted = createModule(context.getBean(LearningModuleRepository.class),
                "PATH-02 Test: Ethical Use", "Not-started sample module.");

        PathwayModuleRepository pathwayModules = context.getBean(PathwayModuleRepository.class);
        assign(pathwayModules, pathway, notStarted, 3);
        assign(pathwayModules, pathway, completed, 1);
        assign(pathwayModules, pathway, inProgress, 2);

        LessonRepository lessons = context.getBean(LessonRepository.class);
        Lesson completedLesson = addLesson(lessons, completed, "Prompt Practice");
        addLesson(lessons, inProgress, "Verify Content");
        addLesson(lessons, notStarted, "Ethical Use");
        context.getBean(LessonCompletionRepository.class).save(new LessonCompletion(teacher, completedLesson));

        ModuleProgressRepository progress = context.getBean(ModuleProgressRepository.class);
        addProgress(progress, teacher, completed, ProgressStatus.COMPLETED);
        addProgress(progress, teacher, inProgress, ProgressStatus.IN_PROGRESS);

        System.out.println("PATH-02 disposable browser fixture ready.");
        System.out.println("Teacher account: teacher@example.com (test-only password is defined in this fixture).");
        System.out.println("Open http://localhost:5174/diagnostic/results/" + result.getResultId());
        System.out.println("Expected pathway result: completed, in-progress, then not-started modules.");
    }

    private static User createTeacher(UserRepository users, UserRoleRepository links,
            PasswordEncoder passwords, Role teacherRole) {
        User teacher = new User();
        teacher.setEmail("teacher@example.com");
        teacher.setPasswordHash(passwords.encode("auth01-test-only"));
        teacher = users.save(teacher);
        UserRole assignment = new UserRole();
        assignment.setUser(teacher);
        assignment.setRole(teacherRole);
        links.save(assignment);
        return teacher;
    }

    private static LearningModule createModule(LearningModuleRepository repository, String title, String description) {
        LearningModule module = new LearningModule();
        module.setTitle(title);
        module.setDescription(description);
        return repository.save(module);
    }

    private static void assign(PathwayModuleRepository repository, LearningPathway pathway,
            LearningModule module, int sequence) {
        PathwayModule row = new PathwayModule();
        row.setPathway(pathway);
        row.setModule(module);
        row.setSequenceNumber(sequence);
        repository.save(row);
    }

    private static Lesson addLesson(LessonRepository repository, LearningModule module, String title) {
        Lesson lesson = new Lesson();
        lesson.setModule(module);
        lesson.setTitle(title);
        lesson.setContentText("Sample fixture content for the PATH-02 module navigation check.");
        lesson.setLessonOrder(1);
        return repository.save(lesson);
    }

    private static void addProgress(ModuleProgressRepository repository, User teacher,
            LearningModule module, ProgressStatus status) {
        ModuleProgress row = new ModuleProgress();
        row.setUser(teacher);
        row.setModule(module);
        row.setStatus(status);
        row.setUpdatedAt(Instant.now());
        repository.save(row);
    }
}
