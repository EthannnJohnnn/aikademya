package com.csit321g3.tres.config;

import com.csit321g3.tres.repository.LessonCompletionRepository;
import com.csit321g3.tres.repository.ScenarioResponseRepository;
import com.csit321g3.tres.service.LessonProgressService;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

/** Reconcile existing lesson marks and scenario answers without repeating activities. */
@Component
public class LessonProgressReconciliation implements ApplicationRunner {
    private final LessonCompletionRepository completions;
    private final LessonProgressService progress;
    private final ScenarioResponseRepository responses;

    public LessonProgressReconciliation(LessonCompletionRepository completions, LessonProgressService progress,
                                        ScenarioResponseRepository responses) {
        this.completions = completions;
        this.progress = progress;
        this.responses = responses;
    }

    @Override
    public void run(ApplicationArguments args) {
        var page = PageRequest.of(0, 100);
        while (true) {
            var pairs = completions.findCompletedModules(page);
            for (var pair : pairs) progress.reconcile(pair.getTeacherId(), pair.getModuleId());
            if (!pairs.hasNext()) break;
            page = page.next();
        }
        page = PageRequest.of(0, 100);
        while (true) {
            var pairs = responses.findRespondedModules(page);
            for (var pair : pairs) progress.reconcile(pair.getTeacherId(), pair.getModuleId());
            if (!pairs.hasNext()) return;
            page = page.next();
        }
    }
}
