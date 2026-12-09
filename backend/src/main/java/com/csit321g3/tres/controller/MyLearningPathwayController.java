package com.csit321g3.tres.controller;

import com.csit321g3.tres.dto.PersonalizedPathwayResponse;
import com.csit321g3.tres.service.PersonalizedPathwayService;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/my-learning-pathways")
public class MyLearningPathwayController {
    private final PersonalizedPathwayService service;

    public MyLearningPathwayController(PersonalizedPathwayService service) {
        this.service = service;
    }

    @GetMapping("/latest")
    public ResponseEntity<PersonalizedPathwayResponse> getLatest(Authentication authentication) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(service.getLatestForTeacher(authentication));
    }

    @GetMapping("/{resultId}")
    public ResponseEntity<PersonalizedPathwayResponse> getForResult(
            @PathVariable Integer resultId, Authentication authentication) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(service.getForTeacher(resultId, authentication));
    }
}
