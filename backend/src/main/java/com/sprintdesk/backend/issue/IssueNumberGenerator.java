package com.sprintdesk.backend.issue;

import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Hands out per-project issue numbers. The single UPDATE ... RETURNING is atomic and
 * locks the project row until the surrounding transaction ends, so concurrent creators
 * queue up and can never receive the same number.
 */
@Component
public class IssueNumberGenerator {

    private final JdbcTemplate jdbcTemplate;

    public IssueNumberGenerator(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public long next(UUID projectId) {
        Long number = jdbcTemplate.queryForObject(
                "update projects set issue_counter = issue_counter + 1 where id = ? returning issue_counter",
                Long.class,
                projectId);
        if (number == null) {
            throw new IllegalStateException("Could not allocate an issue number");
        }
        return number;
    }
}