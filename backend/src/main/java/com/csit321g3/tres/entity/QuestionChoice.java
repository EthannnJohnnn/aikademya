package com.csit321g3.tres.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "question_choices")
public class QuestionChoice {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "choice_id")
    private Integer choiceId;

    @JsonIgnore
    @ManyToOne(optional = false)
    @JoinColumn(name = "question_id", nullable = false)
    private Question question;

    @Column(name = "label", nullable = false, length = 300)
    private String label;

    @Column(name = "position", nullable = false)
    private Integer position;

    @JsonIgnore
    @Column(name = "rubric_points", precision = 8, scale = 2)
    private BigDecimal rubricPoints;

    public Integer getChoiceId() { return choiceId; }
    public void setChoiceId(Integer value) { this.choiceId = value; }
    public Question getQuestion() { return question; }
    public void setQuestion(Question value) { this.question = value; }
    public String getLabel() { return label; }
    public void setLabel(String value) { this.label = value; }
    public Integer getPosition() { return position; }
    public void setPosition(Integer value) { this.position = value; }
    public BigDecimal getRubricPoints() { return rubricPoints; }
    public void setRubricPoints(BigDecimal value) { this.rubricPoints = value; }
}
