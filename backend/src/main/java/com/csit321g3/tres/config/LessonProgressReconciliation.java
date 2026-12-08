package com.csit321g3.tres.config;

import com.csit321g3.tres.repository.LessonCompletionRepository;
import com.csit321g3.tres.service.LessonProgressService;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

/** Upgrade existing MOD-02 marks without requiring teachers to complete them again. */
@Component
public class LessonProgressReconciliation implements ApplicationRunner {
    private final LessonCompletionRepository completions;
    private final LessonProgressService progress;

    public LessonProgressReconciliation(LessonCompletionRepository completions, LessonProgressService progress) {
        this.completions = completions;
        this.progress = progress;
    }

    @Override
    public void run(ApplicationArguments args) {
        var page = PageRequest.of(0, 100);
        while (true) {
            var pairs = completions.findCompletedModules(page);
            for (var pair : pairs) progress.reconcile(pair.getTeacherId(), pair.getModuleId());
            if (!pairs.hasNext()) return;
            page = page.next();
        }
    }
}
