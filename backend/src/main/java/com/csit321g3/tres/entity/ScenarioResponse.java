package com.csit321g3.tres.entity;

import jakarta.persistence.*;
import java.time.Instant;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

@Entity
@Table(name = "scenario_responses", uniqueConstraints =
    @UniqueConstraint(name = "uk_scenario_response_teacher_scenario", columnNames = {"user_id", "scenario_id"}))
public class ScenarioResponse {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private User teacher;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "scenario_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Scenario scenario;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "option_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private ScenarioOption selectedOption;

    @Column(name = "responded_at", nullable = false)
    private Instant respondedAt;

    protected ScenarioResponse() {}

    public ScenarioResponse(User teacher, Scenario scenario, ScenarioOption selectedOption, Instant respondedAt) {
        this.teacher = teacher;
        this.scenario = scenario;
        this.selectedOption = selectedOption;
        this.respondedAt = respondedAt;
    }

    public Long getId() { return id; }
    public User getTeacher() { return teacher; }
    public Scenario getScenario() { return scenario; }
    public ScenarioOption getSelectedOption() { return selectedOption; }
    public void setSelectedOption(ScenarioOption selectedOption) { this.selectedOption = selectedOption; }
    public Instant getRespondedAt() { return respondedAt; }
    public void setRespondedAt(Instant respondedAt) { this.respondedAt = respondedAt; }
}
