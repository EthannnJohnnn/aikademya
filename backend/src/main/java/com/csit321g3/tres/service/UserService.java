package com.csit321g3.tres.service;

import com.csit321g3.tres.dto.UserRequest;
import com.csit321g3.tres.dto.UserResponse;
import com.csit321g3.tres.entity.School;
import com.csit321g3.tres.entity.User;
import com.csit321g3.tres.repository.UserRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class UserService {

    private final UserRepository repository;
    private final SchoolService schoolService;

    public UserService(
            UserRepository repository,
            SchoolService schoolService) {

        this.repository = repository;
        this.schoolService = schoolService;
    }

    private UserResponse toResponse(User user) {
        Integer schoolId = user.getSchool() == null
            ? null
            : user.getSchool().getSchoolId();

        return new UserResponse(
            user.getUserId(),
            user.getEmail(),
            schoolId
        );
    }

    public List<UserResponse> findAll() {
        return repository.findAll()
            .stream()
            .map(this::toResponse)
            .toList();
    }

    public User findEntityById(Integer id) {
        return repository.findById(id)
            .orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "User not found"
            ));
    }

    public UserResponse findById(Integer id) {
        return toResponse(findEntityById(id));
    }

    private void apply(User user, UserRequest request) {
        user.setEmail(request.email().trim());

        if (request.schoolId() == null) {
            user.setSchool(null);
        } else {
            School school =
                schoolService.findEntityById(request.schoolId());

            user.setSchool(school);
        }
    }

    User saveWithUniqueEmail(User user) {
        if (repository.countOtherUsersWithEmail(user.getEmail(), user.getUserId()) > 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email is already in use");
        }
        try {
            return repository.saveAndFlush(user);
        } catch (org.springframework.dao.DataIntegrityViolationException ex) {
            // Another request may have committed the same email after the check.
            if (ex.getCause() instanceof org.hibernate.exception.ConstraintViolationException violation
                    && violation.getConstraintName() != null
                    && violation.getConstraintName().toLowerCase(java.util.Locale.ROOT).contains("uk_users_normalized_email")) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Email is already in use");
            }
            throw ex;
        }
    }

    public UserResponse create(UserRequest request) {
        User user = new User();
        apply(user, request);

        return toResponse(saveWithUniqueEmail(user));
    }

    public UserResponse update(
            Integer id, UserRequest request) {

        User user = findEntityById(id);
        apply(user, request);

        return toResponse(saveWithUniqueEmail(user));
    }

    public void delete(Integer id) {
        User user = findEntityById(id);
        repository.delete(user);
    }
}
