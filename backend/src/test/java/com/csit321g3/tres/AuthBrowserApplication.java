package com.csit321g3.tres;

import org.springframework.boot.SpringApplication;

/**
 * Test-classpath launcher that boots the shared "demo" profile against a disposable
 * in-memory H2 database. Uses the exact same DemoDataSeeder as persistent H2 and live demos.
 */
public class AuthBrowserApplication {
    public static void main(String[] args) {
        SpringApplication.run(AikademyaApplication.class,
            "--spring.profiles.active=demo",
            "--spring.datasource.url=jdbc:h2:mem:auth-browser;DB_CLOSE_DELAY=-1",
            "--spring.jpa.hibernate.ddl-auto=create-drop",
            "--spring.jpa.show-sql=false",
            "--server.address=127.0.0.1",
            "--server.port=8080",
            "--spring.h2.console.enabled=false");
        System.out.println("Disposable AUTH-03 + full curriculum browser test environment is ready.");
    }
}
