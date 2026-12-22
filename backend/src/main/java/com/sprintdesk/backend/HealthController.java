package com.sprintdesk.backend;

import java.time.Instant;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class HealthController {

    private final JdbcTemplate jdbcTemplate;

    public HealthController(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @GetMapping("/health")
    public Map<String, Object> health() {
        Map<String, Object> appInfo = jdbcTemplate.queryForMap(
                "SELECT app_name, app_version FROM app_info LIMIT 1");

        return Map.of(
                "status", "UP",
                "app", appInfo.get("app_name"),
                "version", appInfo.get("app_version"),
                "time", Instant.now().toString()
        );
    }
}