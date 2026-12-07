package com.csit321g3.tres.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "questions")
public class Question {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "question_id")
    private Integer questionId;

    @ManyToOne(optional = false)
    @JoinColumn(name = "assessment_id", nullable = false)
    private Assessment assessment;

    // Temporary scalar until Competency is implemented by its assigned developer.
    // ERD calls this competency_id a foreign key; a database FK is not enforced yet.
    @Column(name = "competency_id", nullable = false)
    private Integer competencyId;

    @Column(name = "prompt", length = 2000)
    private String prompt;

    @Enumerated(EnumType.STRING)
    @Column(name = "question_type")
    private QuestionType questionType = QuestionType.STANDARD;

    @OneToMany(mappedBy = "question", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position ASC")
    @JsonIgnore
    private List<QuestionChoice> choices = new ArrayList<>();

    public Question() {}

    public Integer getQuestionId() { return questionId; }
    public void setQuestionId(Integer value) { this.questionId = value; }
    public Assessment getAssessment() { return assessment; }
    public void setAssessment(Assessment value) { this.assessment = value; }
    public Integer getCompetencyId() { return competencyId; }
    public void setCompetencyId(Integer value) { this.competencyId = value; }
    public String getPrompt() { return prompt; }
    public void setPrompt(String value) { this.prompt = value; }
    public QuestionType getQuestionType() { return questionType == null ? QuestionType.STANDARD : questionType; }
    public void setQuestionType(QuestionType value) { this.questionType = value; }
    public List<QuestionChoice> getChoices() { return choices; }
    public void setChoices(List<QuestionChoice> values) {
        choices.clear();
        if (values != null) {
            values.forEach(choice -> {
                choice.setQuestion(this);
                choices.add(choice);
            });
        }
    }
}
