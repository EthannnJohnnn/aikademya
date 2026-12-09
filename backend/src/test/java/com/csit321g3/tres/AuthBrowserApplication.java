package com.csit321g3.tres;

import com.csit321g3.tres.entity.*;
import com.csit321g3.tres.repository.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.springframework.boot.SpringApplication;
import org.springframework.security.crypto.password.PasswordEncoder;

/** Test-classpath-only server: real authentication and sample curriculum on disposable H2. */
public class AuthBrowserApplication {
    public static void main(String[] args) {
        var context = SpringApplication.run(AikademyaApplication.class,
            "--spring.datasource.url=jdbc:h2:mem:auth-browser;DB_CLOSE_DELAY=-1",
            "--spring.jpa.hibernate.ddl-auto=create-drop", "--spring.jpa.show-sql=false",
            "--server.address=127.0.0.1", "--server.port=8080", "--spring.h2.console.enabled=false");

        var divisions = context.getBean(DivisionRepository.class);
        var schools = context.getBean(SchoolRepository.class);
        var roles = context.getBean(RoleRepository.class);
        var users = context.getBean(UserRepository.class);
        var assignments = context.getBean(UserRoleRepository.class);
        var passwords = context.getBean(PasswordEncoder.class);

        Division division = new Division();
        division.setName("Metro Cebu Schools Division");
        divisions.save(division);

        School school = new School();
        school.setDivision(division);
        school.setSchoolName("Cebu Innovation High School");
        schools.save(school);

        // Registration initializes the Teacher role before this test launcher returns.
        Role teacherRole = roles.findFirstByRoleNameIgnoreCaseOrderByRoleIdAsc(Role.TEACHER).orElseThrow();
        Role adminRole = new Role();
        adminRole.setRoleName("Administrator");
        roles.save(adminRole);

        User teacher = createAccount(users, assignments, passwords, "teacher@example.com", school, teacherRole);
        createAccount(users, assignments, passwords, "administrator@example.com", school, adminRole);
        User both = createAccount(users, assignments, passwords, "both@example.com", school, teacherRole, adminRole);
        createAccount(users, assignments, passwords, "unassigned@example.com", null);

        seedCurriculumAndProgress(context, teacher, both);

        System.out.println("Disposable AUTH-03 + full curriculum browser test environment is ready.");
    }

    private static User createAccount(UserRepository users, UserRoleRepository assignments,
            PasswordEncoder passwords, String email, School school, Role... roles) {
        User user = new User();
        user.setEmail(email);
        user.setPasswordHash(passwords.encode("auth01-test-only"));
        if (school != null) user.setSchool(school);
        users.save(user);
        for (Role role : roles) {
            UserRole assignment = new UserRole();
            assignment.setUser(user);
            assignment.setRole(role);
            assignments.save(assignment);
        }
        return user;
    }

    private static void seedCurriculumAndProgress(
            org.springframework.context.ConfigurableApplicationContext context,
            User teacher, User both) {
        var competencies = context.getBean(CompetencyRepository.class);
        var modules = context.getBean(LearningModuleRepository.class);
        var lessons = context.getBean(LessonRepository.class);
        var scenarios = context.getBean(ScenarioRepository.class);
        var options = context.getBean(ScenarioOptionRepository.class);
        var mappings = context.getBean(CompetencyModuleRepository.class);
        var assessments = context.getBean(AssessmentRepository.class);
        var questions = context.getBean(QuestionRepository.class);
        var completions = context.getBean(LessonCompletionRepository.class);
        var responses = context.getBean(ScenarioResponseRepository.class);
        var progressRepo = context.getBean(ModuleProgressRepository.class);

        // 1. Competencies
        Competency cPrompt = saveCompetency(competencies, "Prompt Construction");
        Competency cVerify = saveCompetency(competencies, "AI Output Verification");
        Competency cEthics = saveCompetency(competencies, "Ethical Use and Academic Integrity");
        Competency cPrivacy = saveCompetency(competencies, "Privacy Awareness");
        Competency cCurriculum = saveCompetency(competencies, "Curriculum Alignment");

        // 2. Modules
        LearningModule mPrompt = saveModule(modules,
            "Effective Prompt Engineering for Teachers",
            "Design clear, context-rich prompts to draft differentiated lesson plans, rubrics, and formative checks.");
        LearningModule mVerify = saveModule(modules,
            "Evaluating and Verifying AI-Generated Content",
            "Spot hallucinated citations, check factual accuracy, and model critical verification routines in class.");
        LearningModule mEthics = saveModule(modules,
            "Responsible and Ethical Use of AI",
            "Establish transparent expectations for classroom AI use, fairness, and academic integrity.");
        LearningModule mPrivacy = saveModule(modules,
            "Data Privacy and Security in AI",
            "Protect student records and personally identifiable data when preparing materials with AI tools.");
        LearningModule mCurriculum = saveModule(modules,
            "Integrating AI with Curriculum and Learning Objectives",
            "Align AI-supported classroom tasks with curriculum competencies and authentic student assessment.");

        // 3. Competency -> Module Mappings (PATH-01 / PATH-02)
        mappings.save(new CompetencyModule(cPrompt, mPrompt, 1));
        mappings.save(new CompetencyModule(cVerify, mVerify, 1));
        mappings.save(new CompetencyModule(cEthics, mEthics, 1));
        mappings.save(new CompetencyModule(cPrivacy, mPrivacy, 1));
        mappings.save(new CompetencyModule(cCurriculum, mCurriculum, 1));

        // 4. Lessons & Interactive Scenarios
        Lesson m1L1 = saveLesson(lessons, mPrompt, 1,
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
        Lesson m1L2 = saveLesson(lessons, mPrompt, 2,
            "Iterating and Differentiating Materials",
            """
            # Refining Drafts for Diverse Learners
            Treat your first AI response as a **starting draft**, not a finished handout.

            1. Ask for scaffolded vocabulary versions for emerging readers.
            2. Request local real-world examples familiar to your students.
            3. Trim overly complex jargon before printing or sharing.
            """);
        Scenario m1S1 = saveScenario(scenarios, m1L1, 1,
            "Drafting a Grade 7 Science Activity",
            "You need a 20-minute inquiry activity on ecosystems for a mixed-readiness Grade 7 class.",
            "Which prompt will give you the most classroom-ready draft?");
        ScenarioOption m1S1Good = saveOption(options, m1S1, 1,
            "Specify Grade 7 ecosystems objective, 20-minute timing, local Philippine examples, and two reading levels.",
            "Providing grade level, objective, timing, and differentiation produces focused, usable drafts.", true);
        saveOption(options, m1S1, 2,
            "Type 'Make a science lesson about ecosystems' and use the first result.",
            "Vague prompts produce generic activities that rarely fit your learners' readiness or class time.", false);

        Lesson m2L1 = saveLesson(lessons, mVerify, 1,
            "Why AI Tools Fabricate Citations",
            """
            # Understanding Plausible-Sounding Errors
            Generative AI predicts likely word patterns rather than looking up verified library catalogs.

            - Always verify **author names, dates, and study titles** independently.
            - Watch for subtle **statistical inaccuracies** or outdated curriculum references.
            - Never cite a source you have not opened and checked yourself.
            """);
        Lesson m2L2 = saveLesson(lessons, mVerify, 2,
            "The 3-Step Classroom Fact-Check",
            """
            # Quick Verification Routine
            Before distributing any AI-assisted reading guide or quiz:

            1. **Check primary sources** against official curriculum guides and textbooks.
            2. **Test worked examples** (especially math, science formulas, and grammar keys).
            3. **Annotate edits** so you know which claims have been verified.
            """);
        Lesson m2L3 = saveLesson(lessons, mVerify, 3,
            "Teaching Students to Critique AI Outputs",
            """
            # Modeling Critical Reading
            Turn AI mistakes into teachable moments by asking students to spot unsupported claims in a sample passage.
            """);
        Scenario m2S1 = saveScenario(scenarios, m2L2, 1,
            "Unverified Handout References",
            "An AI tool drafted a Grade 9 reading guide containing three textbook citations you do not recognize.",
            "What should you do before printing the handout?");
        saveOption(options, m2S1, 1,
            "Verify each citation against actual textbooks or remove unverified references.",
            "Checking every citation protects academic accuracy and models responsible research habits.", true);
        saveOption(options, m2S1, 2,
            "Distribute the guide as-is because the bibliography format looks formal.",
            "Formal formatting does not guarantee a source exists; always verify references first.", false);

        Lesson m3L1 = saveLesson(lessons, mEthics, 1,
            "Setting Transparent Classroom AI Guidelines",
            """
            # Clear Expectations Reduce Misuse
            Students make better decisions when teachers clearly explain **when AI is allowed, how it should be disclosed, and where independent work is required**.
            """);
        Lesson m3L2 = saveLesson(lessons, mEthics, 2,
            "Addressing Suspected Uncited AI Work Fairly",
            """
            # Dialogue Before Punishment
            Automated AI detectors frequently produce false positives. Pair concerns with a constructive student conference focused on learning evidence.
            """);
        Scenario m3S1 = saveScenario(scenarios, m3L2, 1,
            "Responding to a Flagged Essay",
            "An online detector flags a multilingual student's essay as AI-generated, though their outline matches their usual ideas.",
            "What is the fairest next step?");
        saveOption(options, m3S1, 1,
            "Meet with the student to review their drafting process and clarify citation expectations.",
            "A supportive conversation checks real understanding without relying blindly on unreliable detectors.", true);
        saveOption(options, m3S1, 2,
            "Assign an automatic zero based solely on the detector score.",
            "AI detectors have high false-positive rates, especially for multilingual writers.", false);

        Lesson m4L1 = saveLesson(lessons, mPrivacy, 1,
            "What Never Goes Into a Public AI Prompt",
            """
            # Protecting Student Personal Data
            Remove all personally identifiable information (PII) before using external AI tools:
            - Full student names, LRN numbers, and home addresses
            - Individual grades, medical notes, or behavioral incident logs
            - Use placeholders like `Student A` instead.
            """);
        saveLesson(lessons, mPrivacy, 2,
            "Anonymizing Classroom Feedback Workflows",
            """
            # Safe Drafting Habits
            Paste only **anonymized rubric criteria** and generic skill areas when generating feedback stems, then personalize offline.
            """);
        Scenario m4S1 = saveScenario(scenarios, m4L1, 1,
            "Drafting Parent Progress Notes",
            "You want help polishing constructive wording for quarterly parent notes about five struggling learners.",
            "How should you prepare your prompt safely?");
        saveOption(options, m4S1, 1,
            "Replace student names and exact scores with generic placeholders before drafting wording.",
            "Anonymizing inputs protects student privacy while still letting you draft clear communication templates.", true);
        saveOption(options, m4S1, 2,
            "Paste the class grade spreadsheet directly so the tool writes every email at once.",
            "Uploading identifiable student records to public AI services risks violating data privacy policies.", false);

        Lesson m5L1 = saveLesson(lessons, mCurriculum, 1,
            "Starting With Learning Standards, Not Tools",
            """
            # Pedagogy First
            Begin with the target competency and observable evidence of learning, then decide whether AI adds genuine instructional value.
            """);
        saveLesson(lessons, mCurriculum, 2,
            "Designing AI-Resilient Authentic Assessments",
            """
            # Emphasizing Process and Local Context
            Combine in-class reflections, oral explanations, and community-based examples so assessment captures authentic student thinking.
            """);

        // 5. Diagnostic Assessment (DIAG-01, DIAG-02, DIAG-03, PATH-01, PATH-02)
        Assessment baseline = new Assessment();
        baseline.setTitle("AI Literacy Baseline Diagnostic");
        assessments.save(baseline);

        saveDiagnosticQuestion(questions, baseline, cPrompt.getCompetencyId(), QuestionType.STANDARD,
            "Which detail makes a teacher's AI lesson-planning prompt most effective?",
            List.of(
                new ChoiceSeed("Specifying grade level, learning objective, time limit, and differentiation needs", "3.00"),
                new ChoiceSeed("Writing a single broad sentence so the AI decides the grade level", "1.00"),
                new ChoiceSeed("Using technical computer-science jargon only", "2.00")
            ));
        saveDiagnosticQuestion(questions, baseline, cVerify.getCompetencyId(), QuestionType.STANDARD,
            "Before using AI-generated facts or citations in a student handout, what should a teacher do?",
            List.of(
                new ChoiceSeed("Verify every claim and reference against trusted primary sources", "3.00"),
                new ChoiceSeed("Assume references are accurate if formatted in APA style", "1.00"),
                new ChoiceSeed("Check only the title of the first source", "2.00")
            ));
        saveDiagnosticQuestion(questions, baseline, cEthics.getCompetencyId(), QuestionType.STANDARD,
            "What is the best classroom policy for student AI use?",
            List.of(
                new ChoiceSeed("Share clear guidelines on permitted uses, disclosure, and independent work", "3.00"),
                new ChoiceSeed("Rely solely on automated AI detector percentages for grading", "1.00"),
                new ChoiceSeed("Avoid discussing AI tools with students altogether", "2.00")
            ));
        saveDiagnosticQuestion(questions, baseline, cPrivacy.getCompetencyId(), QuestionType.STANDARD,
            "When drafting parent communication templates with an AI assistant, how should student data be handled?",
            List.of(
                new ChoiceSeed("Remove names, IDs, and private records; use generic placeholders", "3.00"),
                new ChoiceSeed("Include full names and grades so outputs need no editing", "1.00"),
                new ChoiceSeed("Include first names and section numbers only", "2.00")
            ));
        saveDiagnosticQuestion(questions, baseline, cCurriculum.getCompetencyId(), QuestionType.STANDARD,
            "How should AI tools be integrated into weekly lesson design?",
            List.of(
                new ChoiceSeed("Start from curriculum learning objectives and select AI only where it supports them", "3.00"),
                new ChoiceSeed("Add an AI tool to every activity regardless of the learning goal", "1.00"),
                new ChoiceSeed("Let students freely substitute AI outputs for final assessments", "1.00")
            ));
        saveDiagnosticQuestion(questions, baseline, cEthics.getCompetencyId(), QuestionType.SCENARIO,
            "A student submits a reflection essay that reads differently from their previous work, and an AI checker flags it at 75%. How would you respond?",
            List.of(
                new ChoiceSeed("Hold a short conference with the student to discuss their writing process and drafts", "3.00"),
                new ChoiceSeed("Mark the essay zero immediately based on the checker score", "1.00"),
                new ChoiceSeed("Ignore the concern without reviewing expectations", "2.00")
            ));

        // 6. Seed realistic initial progress so Dashboard, Certificates & School Dashboard shine immediately
        Instant now = Instant.now();
        // both@example.com: Module 1 COMPLETED (eligible for Certificate!), Module 2 IN_PROGRESS, Module 3 NOT_STARTED
        completions.save(new LessonCompletion(both, m1L1));
        completions.save(new LessonCompletion(both, m1L2));
        responses.save(new ScenarioResponse(both, m1S1, m1S1Good, now));
        saveProgress(progressRepo, both, mPrompt, ProgressStatus.COMPLETED, now);

        completions.save(new LessonCompletion(both, m2L1));
        saveProgress(progressRepo, both, mVerify, ProgressStatus.IN_PROGRESS, now);
        saveProgress(progressRepo, both, mEthics, ProgressStatus.NOT_STARTED, now);

        // teacher@example.com: Module 1 IN_PROGRESS, Module 2 NOT_STARTED
        completions.save(new LessonCompletion(teacher, m1L1));
        saveProgress(progressRepo, teacher, mPrompt, ProgressStatus.IN_PROGRESS, now);
        saveProgress(progressRepo, teacher, mVerify, ProgressStatus.NOT_STARTED, now);
    }

    private record ChoiceSeed(String label, String points) {}

    private static Competency saveCompetency(CompetencyRepository repo, String name) {
        Competency c = new Competency();
        c.setName(name);
        return repo.save(c);
    }

    private static LearningModule saveModule(LearningModuleRepository repo, String title, String description) {
        LearningModule m = new LearningModule();
        m.setTitle(title);
        m.setDescription(description);
        return repo.save(m);
    }

    private static Lesson saveLesson(LessonRepository repo, LearningModule module, int order, String title, String content) {
        Lesson l = new Lesson();
        l.setModule(module);
        l.setLessonOrder(order);
        l.setTitle(title);
        l.setContentText(content.trim());
        return repo.save(l);
    }

    private static Scenario saveScenario(ScenarioRepository repo, Lesson lesson, int order, String title, String situation, String prompt) {
        Scenario s = new Scenario();
        s.setLesson(lesson);
        s.setScenarioOrder(order);
        s.setTitle(title);
        s.setSituation(situation);
        s.setPrompt(prompt);
        return repo.save(s);
    }

    private static ScenarioOption saveOption(ScenarioOptionRepository repo, Scenario scenario, int order,
            String label, String feedback, boolean recommended) {
        return repo.save(new ScenarioOption(scenario, label, feedback, recommended, order));
    }

    private static void saveDiagnosticQuestion(QuestionRepository repo, Assessment assessment, Integer competencyId,
            QuestionType type, String prompt, List<ChoiceSeed> seeds) {
        Question q = new Question();
        q.setAssessment(assessment);
        q.setCompetencyId(competencyId);
        q.setQuestionType(type);
        q.setPrompt(prompt);
        var list = new java.util.ArrayList<QuestionChoice>();
        for (int i = 0; i < seeds.size(); i++) {
            QuestionChoice c = new QuestionChoice();
            c.setLabel(seeds.get(i).label());
            c.setPosition(i + 1);
            c.setRubricPoints(new BigDecimal(seeds.get(i).points()));
            list.add(c);
        }
        q.setChoices(list);
        repo.save(q);
    }

    private static void saveProgress(ModuleProgressRepository repo, User user, LearningModule module,
            ProgressStatus status, Instant when) {
        ModuleProgress mp = new ModuleProgress();
        mp.setUser(user);
        mp.setModule(module);
        mp.setStatus(status);
        mp.setUpdatedAt(when);
        repo.save(mp);
    }
}
