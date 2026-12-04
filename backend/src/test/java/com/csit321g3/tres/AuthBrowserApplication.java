package com.csit321g3.tres;

import com.csit321g3.tres.entity.User;
import com.csit321g3.tres.entity.Role;
import com.csit321g3.tres.entity.UserRole;
import com.csit321g3.tres.repository.UserRepository;
import com.csit321g3.tres.repository.RoleRepository;
import com.csit321g3.tres.repository.UserRoleRepository;
import org.springframework.boot.SpringApplication;
import org.springframework.security.crypto.password.PasswordEncoder;

/** Test-classpath-only server: real authentication against disposable H2 accounts. */
public class AuthBrowserApplication {
    public static void main(String[] args) {
        var context = SpringApplication.run(AikademyaApplication.class,
            "--spring.datasource.url=jdbc:h2:mem:auth-browser;DB_CLOSE_DELAY=-1",
            "--spring.jpa.hibernate.ddl-auto=create-drop", "--spring.jpa.show-sql=false",
            "--server.address=127.0.0.1", "--server.port=8080", "--spring.h2.console.enabled=false");
        var roles = context.getBean(RoleRepository.class);
        // Registration initializes the Teacher role before this test launcher returns.
        Role teacher = roles.findFirstByRoleNameIgnoreCaseOrderByRoleIdAsc(Role.TEACHER).orElseThrow();
        Role administrator = new Role(); administrator.setRoleName("Administrator"); roles.save(administrator);
        var users = context.getBean(UserRepository.class);
        var assignments = context.getBean(UserRoleRepository.class);
        var passwords = context.getBean(PasswordEncoder.class);
        createAccount(users, assignments, passwords, "teacher@example.com", teacher);
        createAccount(users, assignments, passwords, "administrator@example.com", administrator);
        createAccount(users, assignments, passwords, "both@example.com", teacher, administrator);
        createAccount(users, assignments, passwords, "unassigned@example.com");
        System.out.println("Disposable AUTH-03 browser test accounts are ready.");
    }

    private static void createAccount(UserRepository users, UserRoleRepository assignments,
            PasswordEncoder passwords, String email, Role... roles) {
        User user = new User();
        user.setEmail(email);
        user.setPasswordHash(passwords.encode("auth01-test-only"));
        users.save(user);
        for (Role role : roles) {
            UserRole assignment = new UserRole();
            assignment.setUser(user);
            assignment.setRole(role);
            assignments.save(assignment);
        }
    }
}
