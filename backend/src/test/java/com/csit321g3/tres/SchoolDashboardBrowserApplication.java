package com.csit321g3.tres;

import com.csit321g3.tres.entity.*;
import com.csit321g3.tres.repository.*;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.security.crypto.password.PasswordEncoder;

/** Real API/session browser fixture; test classpath only, never seeds the local persistent database. */
public class SchoolDashboardBrowserApplication {
    public static void main(String[] args) {
        var context = SpringApplication.run(AikademyaApplication.class,
            "--spring.datasource.url=jdbc:h2:mem:school-browser;DB_CLOSE_DELAY=-1",
            "--spring.jpa.hibernate.ddl-auto=create-drop", "--spring.jpa.show-sql=false",
            "--server.address=127.0.0.1", "--server.port=8081", "--spring.h2.console.enabled=false",
            "--aikademya.auth.allowed-origins=http://localhost:5174,http://127.0.0.1:5174");
        var roles = context.getBean(RoleRepository.class);
        Role teacher = roles.findFirstByRoleNameIgnoreCaseOrderByRoleIdAsc(Role.TEACHER).orElseThrow();
        Role admin = new Role(); admin.setRoleName("Administrator"); roles.save(admin);
        Division division = new Division(); division.setName("Disposable test division");
        context.getBean(DivisionRepository.class).save(division);
        School school = school(context, "Integration Test School A", division);
        School other = school(context, "Integration Test School B", division);
        School empty = school(context, "Empty Integration Test School", division);
        account(context, "administrator@example.com", school, admin);
        account(context, "other-admin@example.com", other, admin);
        account(context, "empty-admin@example.com", empty, admin);
        account(context, "unassigned-admin@example.com", null, admin);
        User first = account(context, "teacher@example.com", school, teacher);
        User second = account(context, "second@example.com", school, teacher);
        account(context, "not-started@example.com", school, teacher);
        User foreign = account(context, "foreign@example.com", other, teacher);
        LearningModule module = new LearningModule(); module.setTitle("Disposable module");
        context.getBean(LearningModuleRepository.class).save(module);
        progress(context, first, module, ProgressStatus.COMPLETED);
        progress(context, second, module, ProgressStatus.IN_PROGRESS);
        progress(context, foreign, module, ProgressStatus.COMPLETED);
        System.out.println("Disposable school dashboard integration accounts are ready on port 8081.");
    }

    private static School school(ConfigurableApplicationContext context, String name, Division division) {
        School school = new School(); school.setSchoolName(name); school.setDivision(division);
        return context.getBean(SchoolRepository.class).save(school);
    }
    private static User account(ConfigurableApplicationContext context, String email, School school, Role role) {
        User user = new User(); user.setEmail(email); user.setSchool(school);
        user.setPasswordHash(context.getBean(PasswordEncoder.class).encode("school-test-only"));
        context.getBean(UserRepository.class).save(user);
        UserRole link = new UserRole(); link.setUser(user); link.setRole(role);
        context.getBean(UserRoleRepository.class).save(link);
        return user;
    }
    private static void progress(ConfigurableApplicationContext context, User user, LearningModule module, ProgressStatus status) {
        ModuleProgress row = new ModuleProgress(); row.setUser(user); row.setModule(module); row.setStatus(status);
        row.setUpdatedAt(java.time.Instant.now()); context.getBean(ModuleProgressRepository.class).save(row);
    }
}
