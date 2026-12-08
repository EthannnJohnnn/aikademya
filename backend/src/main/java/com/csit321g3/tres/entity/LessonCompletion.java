package com.csit321g3.tres.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

@Entity
@Table(name = "lesson_completions", uniqueConstraints =
    @UniqueConstraint(name = "uk_lesson_completion_teacher_lesson", columnNames = {"user_id", "lesson_id"}))
public class LessonCompletion {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private User teacher;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "lesson_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Lesson lesson;

    protected LessonCompletion() {}

    public LessonCompletion(User teacher, Lesson lesson) {
        this.teacher = teacher;
        this.lesson = lesson;
    }
}
