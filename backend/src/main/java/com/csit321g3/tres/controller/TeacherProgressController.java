package com.csit321g3.tres.controller;

import com.csit321g3.tres.dto.TeacherProgressResponse;
import com.csit321g3.tres.service.TeacherProgressService;
import java.util.Map;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/module-progress/mine")
public class TeacherProgressController {
    private final TeacherProgressService service;

    public TeacherProgressController(TeacherProgressService service) { this.service = service; }

    @GetMapping
    public ResponseEntity<TeacherProgressResponse> get(Authentication authentication,
            @RequestParam Map<String, String> parameters) {
        if (!parameters.isEmpty()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(service.get(authentication));
    }
}
