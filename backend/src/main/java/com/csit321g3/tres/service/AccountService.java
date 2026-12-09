package com.csit321g3.tres.service;

import com.csit321g3.tres.dto.AccountUpdateRequest;
import com.csit321g3.tres.dto.PasswordChangeRequest;
import com.csit321g3.tres.dto.SessionResponse;
import com.csit321g3.tres.entity.User;
import com.csit321g3.tres.repository.UserRepository;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional(readOnly = true)
public class AccountService {
    private final SchoolAccessService access;
    private final AuthService auth;
    private final UserRepository users;
    private final PasswordEncoder passwords;

    public AccountService(SchoolAccessService access, AuthService auth, UserRepository users, PasswordEncoder passwords) {
        this.access = access;
        this.auth = auth;
        this.users = users;
        this.passwords = passwords;
    }

    private User currentUser(Authentication authentication) {
        User user = access.currentUser(authentication);
        if (!access.hasRole(user, "Teacher") && !access.hasRole(user, "Administrator")) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        return user;
    }

    public SessionResponse current(Authentication authentication) {
        return auth.current(currentUser(authentication).getUserId());
    }

    @Transactional
    public SessionResponse update(Authentication authentication, AccountUpdateRequest request) {
        User user = currentUser(authentication);
        // Check legacy addresses before changing the managed entity (and before auto-flush).
        if (users.countOtherUsersWithEmail(request.email(), user.getUserId()) > 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email is already in use");
        }
        user.setEmail(request.email());
        if (request.fullName() != null) {
            user.setFullName(request.fullName().isEmpty() ? null : request.fullName());
        }
        try {
            users.saveAndFlush(user);
        } catch (DataIntegrityViolationException ex) {
            // The normalized-email constraint also arbitrates concurrent email changes.
            if (ex.getCause() instanceof org.hibernate.exception.ConstraintViolationException violation
                    && violation.getConstraintName() != null
                    && violation.getConstraintName().toLowerCase(Locale.ROOT).contains("uk_users_normalized_email")) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Email is already in use");
            }
            throw ex;
        }
        return auth.current(user.getUserId());
    }

    @Transactional
    public void changePassword(Authentication authentication, PasswordChangeRequest request) {
        User user = currentUser(authentication);
        String newPassword = request.newPassword();
        if (newPassword == null || newPassword.trim().isEmpty()
                || newPassword.length() < 8
                || newPassword.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid new password");
        }
        String current = request.currentPassword();
        String existingHash = user.getPasswordHash();
        if (existingHash == null || current == null
                || current.getBytes(StandardCharsets.UTF_8).length > 72
                || !passwords.matches(current, existingHash)) {
            throw new ResponseStatusException(HttpStatusCode.valueOf(422), "Current password is incorrect");
        }
        if (passwords.matches(newPassword, existingHash)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "New password must differ from current password");
        }
        user.setPasswordHash(passwords.encode(newPassword));
        users.saveAndFlush(user);
    }
}
