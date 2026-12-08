package com.csit321g3.tres.controller;

import com.csit321g3.tres.dto.ViewerLesson;
import com.csit321g3.tres.service.LessonViewerService;
import jakarta.validation.constraints.Positive;
import java.util.List;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/modules/{moduleId}/lessons")
public class LessonViewerController {
    private final LessonViewerService service;

    public LessonViewerController(LessonViewerService service) { this.service = service; }

    @GetMapping
    public ResponseEntity<List<ViewerLesson>> list(@PathVariable @Positive Long moduleId,
                                                  Authentication authentication) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(service.list(moduleId, authentication));
    }

    @PutMapping("/{lessonId}/completion")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void complete(@PathVariable @Positive Long moduleId, @PathVariable @Positive Long lessonId,
                         Authentication authentication) {
        service.complete(moduleId, lessonId, authentication);
    }
}
