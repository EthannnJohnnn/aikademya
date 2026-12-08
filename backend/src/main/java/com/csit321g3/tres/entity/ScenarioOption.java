package com.csit321g3.tres.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

@Entity
@Table(name = "scenario_options")
public class ScenarioOption {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "option_id")
    private Long id;

    @JsonIgnore
    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "scenario_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Scenario scenario;

    @Column(name = "label", nullable = false, length = 500)
    private String label;

    @Column(name = "feedback", nullable = false, length = 2000)
    private String feedback;

    @Column(name = "is_recommended", nullable = false)
    private boolean recommended;

    @Column(name = "option_order", nullable = false)
    private Integer optionOrder;

    public ScenarioOption() {}

    public ScenarioOption(Scenario scenario, String label, String feedback, boolean recommended, Integer optionOrder) {
        this.scenario = scenario;
        this.label = label;
        this.feedback = feedback;
        this.recommended = recommended;
        this.optionOrder = optionOrder;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Scenario getScenario() { return scenario; }
    public void setScenario(Scenario scenario) { this.scenario = scenario; }
    public String getLabel() { return label; }
    public void setLabel(String label) { this.label = label; }
    public String getFeedback() { return feedback; }
    public void setFeedback(String feedback) { this.feedback = feedback; }
    public boolean isRecommended() { return recommended; }
    public void setRecommended(boolean recommended) { this.recommended = recommended; }
    public Integer getOptionOrder() { return optionOrder; }
    public void setOptionOrder(Integer optionOrder) { this.optionOrder = optionOrder; }
}
