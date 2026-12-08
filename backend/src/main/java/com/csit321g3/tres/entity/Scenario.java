package com.csit321g3.tres.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "scenarios")
public class Scenario {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "scenario_id")
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "lesson_id", nullable = false)
    private Lesson lesson;

    @Column(name = "title", length = 255)
    private String title;

    @Column(nullable = false, length = 2000)
    private String situation;

    @Column(name = "prompt", length = 1000)
    private String prompt;

    @Column(name = "scenario_order")
    private Integer scenarioOrder;

    public Scenario() {}

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Lesson getLesson() { return lesson; }
    public void setLesson(Lesson lesson) { this.lesson = lesson; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getSituation() { return situation; }
    public void setSituation(String situation) { this.situation = situation; }
    public String getPrompt() { return prompt; }
    public void setPrompt(String prompt) { this.prompt = prompt; }
    public Integer getScenarioOrder() { return scenarioOrder; }
    public void setScenarioOrder(Integer scenarioOrder) { this.scenarioOrder = scenarioOrder; }
}