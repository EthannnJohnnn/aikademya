package com.csit321g3.tres.service;

import com.csit321g3.tres.dto.QuestionRequest;
import com.csit321g3.tres.entity.*;
import com.csit321g3.tres.repository.QuestionRepository;
import com.csit321g3.tres.repository.AssessmentRepository;
import com.csit321g3.tres.repository.ResponseRepository;
import com.csit321g3.tres.dto.QuestionnaireQuestionResponse;
import com.csit321g3.tres.dto.QuestionChoiceResponse;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;
import java.util.Locale;
import org.springframework.transaction.annotation.Transactional;

@Service
public class QuestionService {
    private final QuestionRepository repository;
    private final AssessmentRepository assessmentRepository;
    private final ResponseRepository responseRepository;

    public QuestionService(QuestionRepository repository, AssessmentRepository assessmentRepository, ResponseRepository responseRepository) {
        this.repository = repository;
        this.assessmentRepository = assessmentRepository;
        this.responseRepository = responseRepository;
    }

    public List<Question> findAll() { return repository.findAll(); }

    @Transactional(readOnly = true)
    public List<QuestionnaireQuestionResponse> findForAssessment(Integer assessmentId) {
        if (!assessmentRepository.existsById(assessmentId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Assessment not found");
        }
        List<Question> questions = repository.findByAssessment_AssessmentIdOrderByQuestionIdAsc(assessmentId);
        if (questions.stream().anyMatch(question -> question.getPrompt() == null || question.getChoices().size() < 2)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Assessment has questions without prompts or answer choices");
        }
        return questions.stream().map(question -> new QuestionnaireQuestionResponse(
                question.getQuestionId(), assessmentId, question.getCompetencyId(), question.getQuestionType(), question.getPrompt(),
                question.getChoices().stream().map(choice -> new QuestionChoiceResponse(
                        choice.getChoiceId(), choice.getLabel(), choice.getPosition())).toList())).toList();
    }

    public Question findById(Integer id) {
        return repository.findById(id).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Question not found"));
    }

    public Question create(QuestionRequest request) {
        Question entity = new Question();
        apply(entity, request);
        return repository.save(entity);
    }

    public Question update(Integer id, QuestionRequest request) {
        Question entity = findById(id);
        apply(entity, request);
        return repository.save(entity);
    }

    public void delete(Integer id) {
        Question entity = findById(id);
        if (responseRepository.existsByQuestion_QuestionId(id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Question has responses");
        }
        repository.delete(entity);
    }

    private void apply(Question entity, QuestionRequest request) {
        if ((request.prompt() == null) != (request.choices() == null)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Prompt and choices must be provided together");
        }
        if (request.choicePoints() != null && (request.choices() == null
                || request.choicePoints().size() != request.choices().size()
                || request.choicePoints().stream().anyMatch(java.util.Objects::isNull))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Choice points must provide one non-negative rubric value per choice");
        }
        Assessment assessment = assessmentRepository.findById(request.assessmentId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Assessment not found"));
        entity.setAssessment(assessment);
        entity.setCompetencyId(request.competencyId());
        if (request.questionType() != null) {
            entity.setQuestionType(request.questionType());
        } else if (entity.getQuestionType() == null) {
            entity.setQuestionType(QuestionType.STANDARD);
        }
        if (request.prompt() != null) {
            String prompt = request.prompt().trim();
            List<String> labels = request.choices().stream().map(label -> label.trim()).toList();
            if (prompt.isEmpty() || labels.stream().anyMatch(label -> label.isEmpty())
                    || labels.stream().map(label -> label.toLowerCase(Locale.ROOT)).distinct().count() != labels.size()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Prompt and choice labels must be non-empty and choices must be unique");
            }
            entity.setPrompt(prompt);
            entity.setChoices(java.util.stream.IntStream.range(0, labels.size()).mapToObj(position -> {
                QuestionChoice choice = new QuestionChoice();
                choice.setLabel(labels.get(position));
                choice.setPosition(position);
                if (request.choicePoints() != null) {
                    choice.setRubricPoints(request.choicePoints().get(position));
                }
                return choice;
            }).toList());
        }
    }
}
