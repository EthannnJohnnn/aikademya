package com.csit321g3.tres.controller;

import com.csit321g3.tres.dto.ScenarioResponseRequest;
import com.csit321g3.tres.dto.ViewerScenario;
import com.csit321g3.tres.dto.ViewerScenarioAttempt;
import com.csit321g3.tres.service.ScenarioActivityService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import java.util.List;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/modules/{moduleId}/lessons/{lessonId}/scenarios")
public class ScenarioActivityController {
    private final ScenarioActivityService service;

    public ScenarioActivityController(ScenarioActivityService service) {
        this.service = service;
    }

    @GetMapping
    public ResponseEntity<List<ViewerScenario>> list(@PathVariable @Positive Long moduleId,
                                                     @PathVariable @Positive Long lessonId,
                                                     Authentication authentication) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(service.list(moduleId, lessonId, authentication));
    }

    @PutMapping("/{scenarioId}/response")
    public ResponseEntity<ViewerScenarioAttempt> respond(@PathVariable @Positive Long moduleId,
                                                         @PathVariable @Positive Long lessonId,
                                                         @PathVariable @Positive Long scenarioId,
                                                         @Valid @RequestBody ScenarioResponseRequest request,
                                                         Authentication authentication) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(service.respond(moduleId, lessonId, scenarioId, request.optionId(), authentication));
    }
}
