package com.sprintdesk.backend.project.dto;

import java.time.Instant;
import java.util.UUID;

import com.sprintdesk.backend.project.Project;

public record ProjectResponse(
        UUID id,
        UUID workspaceId,
        String key,
        String name,
        String description,
        boolean archived,
        Instant createdAt,
        Instant updatedAt
) {
    public static ProjectResponse from(Project project) {
        return new ProjectResponse(
                project.getId(),
                project.getWorkspaceId(),
                project.getProjectKey(),
                project.getName(),
                project.getDescription(),
                project.isArchived(),
                project.getCreatedAt(),
                project.getUpdatedAt()
        );
    }
}