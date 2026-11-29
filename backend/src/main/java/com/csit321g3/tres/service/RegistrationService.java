package com.csit321g3.tres.service;

import com.csit321g3.tres.dto.RegistrationRequest;
import com.csit321g3.tres.entity.Role;
import com.csit321g3.tres.entity.User;
import com.csit321g3.tres.entity.UserRole;
import com.csit321g3.tres.repository.RoleRepository;
import com.csit321g3.tres.repository.UserRoleRepository;
import java.nio.charset.StandardCharsets;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class RegistrationService {
    private final UserService users;
    private final RoleRepository roles;
    private final UserRoleRepository assignments;
    private final PasswordEncoder passwords;

    public RegistrationService(UserService users, RoleRepository roles,
            UserRoleRepository assignments, PasswordEncoder passwords) {
        this.users = users;
        this.roles = roles;
        this.assignments = assignments;
        this.passwords = passwords;
    }

    @Transactional
    public void register(RegistrationRequest request) {
        if (request.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Password exceeds BCrypt limit");
        }
        Role teacher = roles.findFirstByRoleNameIgnoreCaseOrderByRoleIdAsc(Role.TEACHER)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Teacher role unavailable"));
        User user = new User();
        user.setEmail(request.email());
        user.setPasswordHash(passwords.encode(request.password()));

        UserRole assignment = new UserRole();
        assignment.setUser(users.saveWithUniqueEmail(user));
        assignment.setRole(teacher);
        assignments.save(assignment);
    }
}
