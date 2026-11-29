package com.csit321g3.tres.service;

import com.csit321g3.tres.dto.ResponseRequest;
import com.csit321g3.tres.dto.QuestionnaireSubmissionRequest;
import com.csit321g3.tres.dto.QuestionnaireSubmissionResponse;
import com.csit321g3.tres.entity.*;
import com.csit321g3.tres.repository.ResponseRepository;
import com.csit321g3.tres.repository.QuestionRepository;
import com.csit321g3.tres.repository.AssessmentAttemptRepository;
import com.csit321g3.tres.repository.QuestionChoiceRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
public class ResponseService {
    private final ResponseRepository repository;
    private final AssessmentAttemptRepository attemptRepository;
    private final QuestionRepository questionRepository;
    private final QuestionChoiceRepository choiceRepository;

    public ResponseService(ResponseRepository repository, AssessmentAttemptRepository attemptRepository,
            QuestionRepository questionRepository, QuestionChoiceRepository choiceRepository) {
        this.repository = repository;
        this.attemptRepository = attemptRepository;
        this.questionRepository = questionRepository;
        this.choiceRepository = choiceRepository;
    }

    @Transactional
    public List<QuestionnaireSubmissionResponse> submit(Integer attemptId, QuestionnaireSubmissionRequest request) {
        AssessmentAttempt attempt = attemptRepository.findById(attemptId).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Assessment attempt not found"));
        List<Question> questions = questionRepository.findByAssessment_AssessmentIdOrderByQuestionIdAsc(
                attempt.getAssessment().getAssessmentId());
        if (questions.isEmpty() || questions.stream().anyMatch(question -> question.getPrompt() == null || question.getChoices().size() < 2)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Assessment questions are not ready for submission");
        }
        List<Response> existing = repository.findByAttempt_AttemptId(attemptId);
        Map<Integer, Question> questionsById = questions.stream()
                .collect(Collectors.toMap(question -> question.getQuestionId(), question -> question));
        if (request.responses().size() != questions.size()
                || request.responses().stream().map(answer -> answer.questionId()).distinct().count() != questions.size()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Select one answer for every question");
        }
        List<Response> responses = request.responses().stream().map(answer -> {
            Question question = questionsById.get(answer.questionId());
            if (question == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A response question does not belong to this assessment");
            }
            QuestionChoice choice = choiceRepository.findById(answer.choiceId()).orElseThrow(() ->
                    new ResponseStatusException(HttpStatus.NOT_FOUND, "Answer choice not found"));
            if (!choice.getQuestion().getQuestionId().equals(question.getQuestionId())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "An answer choice does not belong to its question");
            }
            Response response = new Response();
            response.setAttempt(attempt);
            response.setQuestion(question);
            response.setChoice(choice);
            return response;
        }).toList();
        if (!existing.isEmpty()) {
            Map<Integer, Integer> requestedChoices = responses.stream().collect(Collectors.toMap(
                    response -> response.getQuestion().getQuestionId(), response -> response.getChoice().getChoiceId()));
            boolean sameSubmission = existing.size() == responses.size() && existing.stream().allMatch(response ->
                    response.getChoice() != null && Objects.equals(
                            requestedChoices.get(response.getQuestion().getQuestionId()), response.getChoice().getChoiceId()));
            if (sameSubmission) {
                return existing.stream().map(response -> new QuestionnaireSubmissionResponse(
                        response.getResponseId(), response.getQuestion().getQuestionId(), response.getChoice().getChoiceId())).toList();
            }
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This assessment attempt already has a different submission");
        }
        return repository.saveAll(responses).stream().map(response -> new QuestionnaireSubmissionResponse(
                response.getResponseId(), response.getQuestion().getQuestionId(), response.getChoice().getChoiceId())).toList();
    }

    public List<Response> findAll() { return repository.findAll(); }

    public Response findById(Integer id) {
        return repository.findById(id).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Response not found"));
    }

    public Response create(ResponseRequest request) {
        Response entity = new Response();
        apply(entity, request);
        return repository.save(entity);
    }

    public Response update(Integer id, ResponseRequest request) {
        Response entity = findById(id);
        apply(entity, request);
        return repository.save(entity);
    }

    public void delete(Integer id) {
        Response entity = findById(id);

        repository.delete(entity);
    }

    private void apply(Response entity, ResponseRequest request) {
        AssessmentAttempt attempt = attemptRepository.findById(request.attemptId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Assessment attempt not found"));
        Question question = questionRepository.findById(request.questionId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Question not found"));
        if (!attempt.getAssessment().getAssessmentId().equals(question.getAssessment().getAssessmentId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Question is not in this attempt's assessment");
        }
        if (repository.existsByAttempt_AttemptIdAndQuestion_QuestionId(request.attemptId(), request.questionId())
                && (entity.getResponseId() == null
                    || !entity.getAttempt().getAttemptId().equals(request.attemptId())
                    || !entity.getQuestion().getQuestionId().equals(request.questionId()))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Response for this question already exists in this attempt");
        }
        entity.setAttempt(attempt);
        entity.setQuestion(question);
    }
}
