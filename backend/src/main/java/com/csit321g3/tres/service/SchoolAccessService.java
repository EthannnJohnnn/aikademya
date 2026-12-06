package com.csit321g3.tres.service;

import com.csit321g3.tres.entity.User;
import com.csit321g3.tres.repository.UserRepository;
import com.csit321g3.tres.repository.UserRoleRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional(readOnly = true)
public class SchoolAccessService {
    private final UserRepository users;
    private final UserRoleRepository roles;

    public SchoolAccessService(UserRepository users, UserRoleRepository roles) {
        this.users = users;
        this.roles = roles;
    }

    public User currentUser(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof Integer id)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
        return users.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
    }

    public boolean hasRole(User user, String role) {
        return roles.findByUserUserId(user.getUserId()).stream()
            .anyMatch(link -> role.equals(link.getRole().getRoleName()));
    }

    // Read current assignments from the database on every request, not stale session roles.
    public User administrator(Authentication authentication) {
        User user = currentUser(authentication);
        if (!hasRole(user, "Administrator") || user.getSchool() == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "A school administrator assignment is required");
        }
        return user;
    }
}
