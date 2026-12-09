package com.csit321g3.tres.config;

import com.csit321g3.tres.entity.*;
import com.csit321g3.tres.repository.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Idempotent demo data seeder activated only under the "demo" Spring profile.
 * Keeps persistent local H2 (./data/aikademya), in-memory browser runs, and live
 * demo environments in sync without duplicating rows or overwriting edits.
 */
@Component
@Profile("demo")
public class DemoDataSeeder implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);

    private final DivisionRepository divisions;
    private final SchoolRepository schools;
    private final RoleRepository roles;
    private final UserRepository users;
    private final UserRoleRepository assignments;
    private final PasswordEncoder passwords;
    private final CompetencyRepository competencies;
    private final LearningModuleRepository modules;
    private final LessonRepository lessons;
    private final ScenarioRepository scenarios;
    private final ScenarioOptionRepository options;
    private final CompetencyModuleRepository mappings;
    private final AssessmentRepository assessments;
    private final QuestionRepository questions;
    private final LessonCompletionRepository completions;
    private final ScenarioResponseRepository responses;
    private final ModuleProgressRepository progressRepo;

    public DemoDataSeeder(
            DivisionRepository divisions,
            SchoolRepository schools,
            RoleRepository roles,
            UserRepository users,
            UserRoleRepository assignments,
            PasswordEncoder passwords,
            CompetencyRepository competencies,
            LearningModuleRepository modules,
            LessonRepository lessons,
            ScenarioRepository scenarios,
            ScenarioOptionRepository options,
            CompetencyModuleRepository mappings,
            AssessmentRepository assessments,
            QuestionRepository questions,
            LessonCompletionRepository completions,
            ScenarioResponseRepository responses,
            ModuleProgressRepository progressRepo) {
        this.divisions = divisions;
        this.schools = schools;
        this.roles = roles;
        this.users = users;
        this.assignments = assignments;
        this.passwords = passwords;
        this.competencies = competencies;
        this.modules = modules;
        this.lessons = lessons;
        this.scenarios = scenarios;
        this.options = options;
        this.mappings = mappings;
        this.assessments = assessments;
        this.questions = questions;
        this.completions = completions;
        this.responses = responses;
        this.progressRepo = progressRepo;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        seed();
    }

    @Transactional
    public void seed() {
        Division division = findOrCreateDivision("Metro Cebu Schools Division");
        School school = findOrCreateSchool(division, "Cebu Innovation High School");

        Role teacherRole = findOrCreateRole(Role.TEACHER);
        Role adminRole = findOrCreateRole("Administrator");

        User teacher = findOrCreateAccount("teacher@example.com", school, teacherRole);
        findOrCreateAccount("administrator@example.com", school, adminRole);
        User both = findOrCreateAccount("both@example.com", school, teacherRole, adminRole);
        findOrCreateAccount("unassigned@example.com", null);

        // 1. Competencies
        Competency cPrompt = findOrCreateCompetency("Prompt Construction");
        Competency cVerify = findOrCreateCompetency("AI Output Verification");
        Competency cEthics = findOrCreateCompetency("Ethical Use and Academic Integrity");
        Competency cPrivacy = findOrCreateCompetency("Privacy Awareness");
        Competency cCurriculum = findOrCreateCompetency("Curriculum Alignment");

        // 2. Modules
        LearningModule mPrompt = findOrCreateModule(
            "Effective Prompt Engineering for Teachers",
            "Design clear, context-rich prompts to draft differentiated lesson plans, rubrics, and formative checks.");
        LearningModule mVerify = findOrCreateModule(
            "Evaluating and Verifying AI-Generated Content",
            "Spot hallucinated citations, check factual accuracy, and model critical verification routines in class.");
        LearningModule mEthics = findOrCreateModule(
            "Responsible and Ethical Use of AI",
            "Establish transparent expectations for classroom AI use, fairness, and academic integrity.");
        LearningModule mPrivacy = findOrCreateModule(
            "Data Privacy and Security in AI",
            "Protect student records and personally identifiable data when preparing materials with AI tools.");
        LearningModule mCurriculum = findOrCreateModule(
            "Integrating AI with Curriculum and Learning Objectives",
            "Align AI-supported classroom tasks with curriculum competencies and authentic student assessment.");

        // 3. Competency -> Module Mappings (PATH-01 / PATH-02)
        ensureMapping(cPrompt, mPrompt, 1);
        ensureMapping(cVerify, mVerify, 1);
        ensureMapping(cEthics, mEthics, 1);
        ensureMapping(cPrivacy, mPrivacy, 1);
        ensureMapping(cCurriculum, mCurriculum, 1);

        // 4. Lessons & Interactive Scenarios
        Lesson m1L1 = findOrCreateLesson(mPrompt, 1,
            "Anatomy of a Clear Classroom Prompt",
            """
            # Four Parts of an Effective Prompt
            Strong classroom prompts give AI tools enough pedagogical structure to produce usable drafts on the first try.

            Include these four elements:
            - **Role & context:** Specify grade level, subject, and local classroom setting.
            - **Learning objective:** Anchor the output to a concrete skill or standard.
            - **Constraints:** Define reading level, length, tone, and format (e.g., `3-column rubric`).
            - **Review criteria:** Ask the model to highlight assumptions you should double-check.
            """);
        Lesson m1L2 = findOrCreateLesson(mPrompt, 2,
            "Iterating and Differentiating Materials",
            """
            # Refining Drafts for Diverse Learners
            Treat your first AI response as a **starting draft**, not a finished handout.

            1. Ask for scaffolded vocabulary versions for emerging readers.
            2. Request local real-world examples familiar to your students.
            3. Trim overly complex jargon before printing or sharing.
            """);
        Scenario m1S1 = findOrCreateScenario(m1L1, 1,
            "Drafting a Grade 7 Science Activity",
            "You need a 20-minute inquiry activity on ecosystems for a mixed-readiness Grade 7 class.",
            "Which prompt will give you the most classroom-ready draft?");
        List<ScenarioOption> m1S1Options = ensureScenarioOptions(m1S1, List.of(
            new OptionSeed(1,
                "Specify Grade 7 ecosystems objective, 20-minute timing, local Philippine examples, and two reading levels.",
                "Providing grade level, objective, timing, and differentiation produces focused, usable drafts.",
                true),
            new OptionSeed(2,
                "Type 'Make a science lesson about ecosystems' and use the first result.",
                "Vague prompts produce generic activities that rarely fit your learners' readiness or class time.",
                false)
        ));

        Lesson m2L1 = findOrCreateLesson(mVerify, 1,
            "Why AI Tools Fabricate Citations",
            """
            # Understanding Plausible-Sounding Errors
            Generative AI predicts likely word patterns rather than looking up verified library catalogs.

            - Always verify **author names, dates, and study titles** independently.
            - Watch for subtle **statistical inaccuracies** or outdated curriculum references.
            - Never cite a source you have not opened and checked yourself.
            """);
        Lesson m2L2 = findOrCreateLesson(mVerify, 2,
            "The 3-Step Classroom Fact-Check",
            """
            # Quick Verification Routine
            Before distributing any AI-assisted reading guide or quiz:

            1. **Check primary sources** against official curriculum guides and textbooks.
            2. **Test worked examples** (especially math, science formulas, and grammar keys).
            3. **Annotate edits** so you know which claims have been verified.
            """);
        findOrCreateLesson(mVerify, 3,
            "Teaching Students to Critique AI Outputs",
            """
            # Modeling Critical Reading
            Turn AI mistakes into teachable moments by asking students to spot unsupported claims in a sample passage.
            """);
        Scenario m2S1 = findOrCreateScenario(m2L2, 1,
            "Unverified Handout References",
            "An AI tool drafted a Grade 9 reading guide containing three textbook citations you do not recognize.",
            "What should you do before printing the handout?");
        ensureScenarioOptions(m2S1, List.of(
            new OptionSeed(1,
                "Verify each citation against actual textbooks or remove unverified references.",
                "Checking every citation protects academic accuracy and models responsible research habits.",
                true),
            new OptionSeed(2,
                "Distribute the guide as-is because the bibliography format looks formal.",
                "Formal formatting does not guarantee a source exists; always verify references first.",
                false)
        ));

        findOrCreateLesson(mEthics, 1,
            "Setting Transparent Classroom AI Guidelines",
            """
            # Clear Expectations Reduce Misuse
            Students make better decisions when teachers clearly explain **when AI is allowed, how it should be disclosed, and where independent work is required**.
            """);
        Lesson m3L2 = findOrCreateLesson(mEthics, 2,
            "Addressing Suspected Uncited AI Work Fairly",
            """
            # Dialogue Before Punishment
            Automated AI detectors frequently produce false positives. Pair concerns with a constructive student conference focused on learning evidence.
            """);
        Scenario m3S1 = findOrCreateScenario(m3L2, 1,
            "Responding to a Flagged Essay",
            "An online detector flags a multilingual student's essay as AI-generated, though their outline matches their usual ideas.",
            "What is the fairest next step?");
        ensureScenarioOptions(m3S1, List.of(
            new OptionSeed(1,
                "Meet with the student to review their drafting process and clarify citation expectations.",
                "A supportive conversation checks real understanding without relying blindly on unreliable detectors.",
                true),
            new OptionSeed(2,
                "Assign an automatic zero based solely on the detector score.",
                "AI detectors have high false-positive rates, especially for multilingual writers.",
                false)
        ));

        Lesson m4L1 = findOrCreateLesson(mPrivacy, 1,
            "What Never Goes Into a Public AI Prompt",
            """
            # Protecting Student Personal Data
            Remove all personally identifiable information (PII) before using external AI tools:
            - Full student names, LRN numbers, and home addresses
            - Individual grades, medical notes, or behavioral incident logs
            - Use placeholders like `Student A` instead.
            """);
        findOrCreateLesson(mPrivacy, 2,
            "Anonymizing Classroom Feedback Workflows",
            """
            # Safe Drafting Habits
            Paste only **anonymized rubric criteria** and generic skill areas when generating feedback stems, then personalize offline.
            """);
        Scenario m4S1 = findOrCreateScenario(m4L1, 1,
            "Drafting Parent Progress Notes",
            "You want help polishing constructive wording for quarterly parent notes about five struggling learners.",
            "How should you prepare your prompt safely?");
        ensureScenarioOptions(m4S1, List.of(
            new OptionSeed(1,
                "Replace student names and exact scores with generic placeholders before drafting wording.",
                "Anonymizing inputs protects student privacy while still letting you draft clear communication templates.",
                true),
            new OptionSeed(2,
                "Paste the class grade spreadsheet directly so the tool writes every email at once.",
                "Uploading identifiable student records to public AI services risks violating data privacy policies.",
                false)
        ));

        findOrCreateLesson(mCurriculum, 1,
            "Starting With Learning Standards, Not Tools",
            """
            # Pedagogy First
            Begin with the target competency and observable evidence of learning, then decide whether AI adds genuine instructional value.
            """);
        findOrCreateLesson(mCurriculum, 2,
            "Designing AI-Resilient Authentic Assessments",
            """
            # Emphasizing Process and Local Context
            Combine in-class reflections, oral explanations, and community-based examples so assessment captures authentic student thinking.
            """);

        // 5. Diagnostic Assessment (DIAG-01, DIAG-02, DIAG-03, PATH-01, PATH-02)
        Assessment baseline = findOrCreateAssessment("AI Literacy Baseline Diagnostic");
        if (questions.findByAssessment_AssessmentIdOrderByQuestionIdAsc(baseline.getAssessmentId()).isEmpty()) {
            saveDiagnosticQuestion(baseline, cPrompt.getCompetencyId(), QuestionType.STANDARD,
                "Which detail makes a teacher's AI lesson-planning prompt most effective?",
                List.of(
                    new ChoiceSeed("Specifying grade level, learning objective, time limit, and differentiation needs", "3.00"),
                    new ChoiceSeed("Writing a single broad sentence so the AI decides the grade level", "1.00"),
                    new ChoiceSeed("Using technical computer-science jargon only", "2.00")
                ));
            saveDiagnosticQuestion(baseline, cVerify.getCompetencyId(), QuestionType.STANDARD,
                "Before using AI-generated facts or citations in a student handout, what should a teacher do?",
                List.of(
                    new ChoiceSeed("Verify every claim and reference against trusted primary sources", "3.00"),
                    new ChoiceSeed("Assume references are accurate if formatted in APA style", "1.00"),
                    new ChoiceSeed("Check only the title of the first source", "2.00")
                ));
            saveDiagnosticQuestion(baseline, cEthics.getCompetencyId(), QuestionType.STANDARD,
                "What is the best classroom policy for student AI use?",
                List.of(
                    new ChoiceSeed("Share clear guidelines on permitted uses, disclosure, and independent work", "3.00"),
                    new ChoiceSeed("Rely solely on automated AI detector percentages for grading", "1.00"),
                    new ChoiceSeed("Avoid discussing AI tools with students altogether", "2.00")
                ));
            saveDiagnosticQuestion(baseline, cPrivacy.getCompetencyId(), QuestionType.STANDARD,
                "When drafting parent communication templates with an AI assistant, how should student data be handled?",
                List.of(
                    new ChoiceSeed("Remove names, IDs, and private records; use generic placeholders", "3.00"),
                    new ChoiceSeed("Include full names and grades so outputs need no editing", "1.00"),
                    new ChoiceSeed("Include first names and section numbers only", "2.00")
                ));
            saveDiagnosticQuestion(baseline, cCurriculum.getCompetencyId(), QuestionType.STANDARD,
                "How should AI tools be integrated into weekly lesson design?",
                List.of(
                    new ChoiceSeed("Start from curriculum learning objectives and select AI only where it supports them", "3.00"),
                    new ChoiceSeed("Add an AI tool to every activity regardless of the learning goal", "1.00"),
                    new ChoiceSeed("Let students freely substitute AI outputs for final assessments", "1.00")
                ));
            saveDiagnosticQuestion(baseline, cEthics.getCompetencyId(), QuestionType.SCENARIO,
                "A student submits a reflection essay that reads differently from their previous work, and an AI checker flags it at 75%. How would you respond?",
                List.of(
                    new ChoiceSeed("Hold a short conference with the student to discuss their writing process and drafts", "3.00"),
                    new ChoiceSeed("Mark the essay zero immediately based on the checker score", "1.00"),
                    new ChoiceSeed("Ignore the concern without reviewing expectations", "2.00")
                ));
        }

        // 6. Initial demo progress (only seeded when a user has no existing record for that module)
        Instant now = Instant.now();
        ScenarioOption m1S1Good = m1S1Options.stream().filter(ScenarioOption::isRecommended).findFirst().orElse(null);

        if (progressRepo.findByUserUserIdAndModuleIdOrderByProgressIdAsc(both.getUserId(), mPrompt.getId()).isEmpty()) {
            ensureCompletion(both, m1L1);
            ensureCompletion(both, m1L2);
            if (m1S1Good != null) ensureScenarioResponse(both, m1S1, m1S1Good, now);
            saveProgress(both, mPrompt, ProgressStatus.COMPLETED, now);
        }
        if (progressRepo.findByUserUserIdAndModuleIdOrderByProgressIdAsc(both.getUserId(), mVerify.getId()).isEmpty()) {
            ensureCompletion(both, m2L1);
            saveProgress(both, mVerify, ProgressStatus.IN_PROGRESS, now);
        }
        if (progressRepo.findByUserUserIdAndModuleIdOrderByProgressIdAsc(both.getUserId(), mEthics.getId()).isEmpty()) {
            saveProgress(both, mEthics, ProgressStatus.NOT_STARTED, now);
        }

        if (progressRepo.findByUserUserIdAndModuleIdOrderByProgressIdAsc(teacher.getUserId(), mPrompt.getId()).isEmpty()) {
            ensureCompletion(teacher, m1L1);
            saveProgress(teacher, mPrompt, ProgressStatus.IN_PROGRESS, now);
        }
        if (progressRepo.findByUserUserIdAndModuleIdOrderByProgressIdAsc(teacher.getUserId(), mVerify.getId()).isEmpty()) {
            saveProgress(teacher, mVerify, ProgressStatus.NOT_STARTED, now);
        }

        log.info("AIKademya demo seed synced (profile=demo).");
    }

    private record ChoiceSeed(String label, String points) {}
    private record OptionSeed(int order, String label, String feedback, boolean recommended) {}

    private Division findOrCreateDivision(String name) {
        return divisions.findAll().stream()
            .filter(d -> d.getName() != null && d.getName().equalsIgnoreCase(name))
            .findFirst()
            .orElseGet(() -> {
                Division d = new Division();
                d.setName(name);
                return divisions.save(d);
            });
    }

    private School findOrCreateSchool(Division division, String schoolName) {
        return schools.findAll().stream()
            .filter(s -> s.getSchoolName() != null && s.getSchoolName().equalsIgnoreCase(schoolName))
            .findFirst()
            .orElseGet(() -> {
                School s = new School();
                s.setDivision(division);
                s.setSchoolName(schoolName);
                return schools.save(s);
            });
    }

    private Role findOrCreateRole(String roleName) {
        return roles.findFirstByRoleNameIgnoreCaseOrderByRoleIdAsc(roleName)
            .orElseGet(() -> {
                Role r = new Role();
                r.setRoleName(roleName);
                return roles.save(r);
            });
    }

    private User findOrCreateAccount(String email, School school, Role... assignedRoles) {
        User user = users.findByEmailIgnoreCase(email).stream().findFirst().orElseGet(() -> {
            User created = new User();
            created.setEmail(email);
            created.setPasswordHash(passwords.encode("auth01-test-only"));
            if (school != null) created.setSchool(school);
            return users.save(created);
        });
        for (Role role : assignedRoles) {
            if (!assignments.existsByUserAndRole(user, role)) {
                UserRole assignment = new UserRole();
                assignment.setUser(user);
                assignment.setRole(role);
                assignments.save(assignment);
            }
        }
        return user;
    }

    private Competency findOrCreateCompetency(String name) {
        return competencies.findAll().stream()
            .filter(c -> c.getName() != null && c.getName().equalsIgnoreCase(name))
            .findFirst()
            .orElseGet(() -> {
                Competency c = new Competency();
                c.setName(name);
                return competencies.save(c);
            });
    }

    private LearningModule findOrCreateModule(String title, String description) {
        return modules.findAll().stream()
            .filter(m -> m.getTitle() != null && m.getTitle().equalsIgnoreCase(title))
            .findFirst()
            .orElseGet(() -> {
                LearningModule m = new LearningModule();
                m.setTitle(title);
                m.setDescription(description);
                return modules.save(m);
            });
    }

    private void ensureMapping(Competency competency, LearningModule module, int displayOrder) {
        if (mappings.findByCompetencyCompetencyIdAndModuleId(competency.getCompetencyId(), module.getId()).isEmpty()) {
            mappings.save(new CompetencyModule(competency, module, displayOrder));
        }
    }

    private Lesson findOrCreateLesson(LearningModule module, int order, String title, String content) {
        return lessons.findOrderedByModuleId(module.getId()).stream()
            .filter(l -> l.getTitle() != null && l.getTitle().equalsIgnoreCase(title))
            .findFirst()
            .orElseGet(() -> {
                Lesson l = new Lesson();
                l.setModule(module);
                l.setLessonOrder(order);
                l.setTitle(title);
                l.setContentText(content.trim());
                return lessons.save(l);
            });
    }

    private Scenario findOrCreateScenario(Lesson lesson, int order, String title, String situation, String prompt) {
        return scenarios.findOrderedByLessonId(lesson.getId()).stream()
            .filter(s -> s.getTitle() != null && s.getTitle().equalsIgnoreCase(title))
            .findFirst()
            .orElseGet(() -> {
                Scenario s = new Scenario();
                s.setLesson(lesson);
                s.setScenarioOrder(order);
                s.setTitle(title);
                s.setSituation(situation);
                s.setPrompt(prompt);
                return scenarios.save(s);
            });
    }

    private List<ScenarioOption> ensureScenarioOptions(Scenario scenario, List<OptionSeed> seeds) {
        List<ScenarioOption> existing = options.findByScenarioIdInOrderByOptionOrderAscIdAsc(List.of(scenario.getId()));
        if (!existing.isEmpty()) return existing;
        List<ScenarioOption> saved = new ArrayList<>();
        for (OptionSeed seed : seeds) {
            saved.add(options.save(new ScenarioOption(scenario, seed.label(), seed.feedback(), seed.recommended(), seed.order())));
        }
        return saved;
    }

    private Assessment findOrCreateAssessment(String title) {
        return assessments.findAll().stream()
            .filter(a -> a.getTitle() != null && a.getTitle().equalsIgnoreCase(title))
            .findFirst()
            .orElseGet(() -> {
                Assessment a = new Assessment();
                a.setTitle(title);
                return assessments.save(a);
            });
    }

    private void saveDiagnosticQuestion(Assessment assessment, Integer competencyId,
            QuestionType type, String prompt, List<ChoiceSeed> seeds) {
        Question q = new Question();
        q.setAssessment(assessment);
        q.setCompetencyId(competencyId);
        q.setQuestionType(type);
        q.setPrompt(prompt);
        List<QuestionChoice> list = new ArrayList<>();
        for (int i = 0; i < seeds.size(); i++) {
            QuestionChoice c = new QuestionChoice();
            c.setLabel(seeds.get(i).label());
            c.setPosition(i + 1);
            c.setRubricPoints(new BigDecimal(seeds.get(i).points()));
            list.add(c);
        }
        q.setChoices(list);
        questions.save(q);
    }

    private void ensureCompletion(User user, Lesson lesson) {
        if (!completions.existsByTeacherUserIdAndLessonId(user.getUserId(), lesson.getId())) {
            completions.save(new LessonCompletion(user, lesson));
        }
    }

    private void ensureScenarioResponse(User user, Scenario scenario, ScenarioOption option, Instant when) {
        if (responses.findByTeacherUserIdAndScenarioId(user.getUserId(), scenario.getId()).isEmpty()) {
            responses.save(new ScenarioResponse(user, scenario, option, when));
        }
    }

    private void saveProgress(User user, LearningModule module, ProgressStatus status, Instant when) {
        ModuleProgress mp = new ModuleProgress();
        mp.setUser(user);
        mp.setModule(module);
        mp.setStatus(status);
        mp.setUpdatedAt(when);
        progressRepo.save(mp);
    }
}
