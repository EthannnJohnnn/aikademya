package com.csit321g3.tres.config;

import com.csit321g3.tres.entity.Role;
import com.csit321g3.tres.repository.RoleRepository;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class TeacherRoleConfig {
    @Bean
    ApplicationRunner initializeTeacherRole(RoleRepository roles) {
        return args -> {
            if (roles.findFirstByRoleNameIgnoreCaseOrderByRoleIdAsc(Role.TEACHER).isEmpty()) {
                Role teacher = new Role();
                teacher.setRoleName(Role.TEACHER);
                roles.save(teacher);
            }
        };
    }
}
