package com.csit321g3.tres.service;

import com.csit321g3.tres.dto.LoginRequest;
import com.csit321g3.tres.dto.SessionResponse;
import com.csit321g3.tres.entity.User;
import com.csit321g3.tres.repository.UserRepository;
import com.csit321g3.tres.repository.UserRoleRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional(readOnly = true)
public class AuthService {
    private final UserRepository users;
    private final UserRoleRepository roles;
    private final PasswordEncoder passwords;
    private final String dummyHash;

    public AuthService(UserRepository users, UserRoleRepository roles, PasswordEncoder passwords) {
        this.users = users;
        this.roles = roles;
        this.passwords = passwords;
        this.dummyHash = passwords.encode(java.util.UUID.randomUUID().toString());
    }

    public Integer verify(LoginRequest request) {
        if (request.password().getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid email or password");
        }
        var matches = users.findByEmailIgnoreCase(request.email().trim());
        // Ambiguous legacy email records must not authenticate an arbitrary user.
        User user = matches.size() == 1 ? matches.getFirst() : null;
        String hash = user == null ? null : user.getPasswordHash();
        boolean valid = passwords.matches(request.password(), hash == null ? dummyHash : hash);
        if (!valid || user == null || hash == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid email or password");
        }
        return user.getUserId();
    }

    public SessionResponse current(Integer id) {
        User user = users.findById(id).orElseThrow(() ->
            new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Session is no longer valid"));
        var school = user.getSchool();
        String schoolName = school == null ? null : school.getSchoolName();
        String divisionName = school == null || school.getDivision() == null ? null : school.getDivision().getName();
        return new SessionResponse(
            user.getUserId(),
            user.getEmail(),
            user.getFullName(),
            school == null ? null : school.getSchoolId(),
            schoolName,
            divisionName,
            roles.findByUserUserId(id).stream().map(link -> link.getRole().getRoleName()).toList());
    }
}
