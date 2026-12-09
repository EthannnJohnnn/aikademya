package com.csit321g3.tres.controller;

import com.csit321g3.tres.dto.AccountUpdateRequest;
import com.csit321g3.tres.dto.PasswordChangeRequest;
import com.csit321g3.tres.dto.SessionResponse;
import com.csit321g3.tres.service.AccountService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/account/me")
public class AccountController {
    private final AccountService service;

    public AccountController(AccountService service) {
        this.service = service;
    }

    // Do not log rejected personal information through the default validation handler.
    @ExceptionHandler(org.springframework.web.bind.MethodArgumentNotValidException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public void invalidAccountRequest() {}

    @GetMapping
    public SessionResponse get(Authentication authentication) {
        return service.current(authentication);
    }

    @PatchMapping
    public SessionResponse update(Authentication authentication, @Valid @RequestBody AccountUpdateRequest request) {
        return service.update(authentication, request);
    }

    @PatchMapping("/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePassword(Authentication authentication, @Valid @RequestBody PasswordChangeRequest request) {
        service.changePassword(authentication, request);
    }
}
