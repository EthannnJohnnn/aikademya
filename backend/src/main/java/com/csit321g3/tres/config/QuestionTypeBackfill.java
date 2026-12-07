package com.csit321g3.tres.config;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class QuestionTypeBackfill implements ApplicationRunner {
    private final JdbcTemplate jdbc;

    public QuestionTypeBackfill(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        jdbc.update("UPDATE questions SET question_type = 'STANDARD' WHERE question_type IS NULL");
    }
}
