package com.csit321g3.tres.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

@Entity
@Table(name = "competency_modules", uniqueConstraints =
    @UniqueConstraint(name = "uk_competency_module", columnNames = {"competency_id", "module_id"}))
public class CompetencyModule {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "competency_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Competency competency;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "module_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private LearningModule module;

    @Column(name = "display_order", nullable = false)
    private Integer displayOrder;

    protected CompetencyModule() {}

    public CompetencyModule(Competency competency, LearningModule module, Integer displayOrder) {
        this.competency = competency;
        this.module = module;
        this.displayOrder = displayOrder;
    }

    public Long getId() { return id; }
    public Competency getCompetency() { return competency; }
    public LearningModule getModule() { return module; }
    public Integer getDisplayOrder() { return displayOrder; }
    public void setDisplayOrder(Integer displayOrder) { this.displayOrder = displayOrder; }
}
