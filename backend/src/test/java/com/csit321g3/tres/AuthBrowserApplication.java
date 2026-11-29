package com.csit321g3.tres;

import com.csit321g3.tres.entity.User;
import com.csit321g3.tres.repository.UserRepository;
import org.springframework.boot.SpringApplication;
import org.springframework.security.crypto.password.PasswordEncoder;

/** Test-classpath-only server: real authentication against a disposable H2 account. */
public class AuthBrowserApplication {
    public static void main(String[] args) {
        var context = SpringApplication.run(AikademyaApplication.class,
            "--spring.datasource.url=jdbc:h2:mem:auth-browser;DB_CLOSE_DELAY=-1",
            "--spring.jpa.hibernate.ddl-auto=create-drop", "--spring.jpa.show-sql=false",
            "--server.address=127.0.0.1", "--server.port=8080", "--spring.h2.console.enabled=false");
        User user = new User();
        user.setEmail("teacher@example.com");
        user.setPasswordHash(context.getBean(PasswordEncoder.class).encode("auth01-test-only"));
        context.getBean(UserRepository.class).save(user);
        System.out.println("AUTH-01 disposable browser test account is ready.");
    }
}
