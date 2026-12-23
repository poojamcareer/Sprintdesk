package com.sprintdesk.backend.issue.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.sprintdesk.backend.issue.Issue;
import com.sprintdesk.backend.issue.IssuePriority;
import com.sprintdesk.backend.issue.IssueStatus;
import com.sprintdesk.backend.issue.IssueType;
import com.sprintdesk.backend.label.dto.LabelResponse;
import com.sprintdesk.backend.user.dto.UserSummary;

public record IssueResponse(
        UUID id,
        String key,
        long number,
        UUID projectId,
        String title,
        String description,
        IssueType type,
        IssuePriority priority,
        IssueStatus status,
        UserSummary assignee,
        UserSummary reporter,
        List<LabelResponse> labels,
        LocalDate dueDate,
        Instant createdAt,
        Instant updatedAt
) {
    public static IssueResponse of(Issue issue, String projectKey, UserSummary reporter,
                                   UserSummary assignee, List<LabelResponse> labels) {
        return new IssueResponse(
                issue.getId(),
                projectKey + "-" + issue.getIssueNumber(),
                issue.getIssueNumber(),
                issue.getProjectId(),
                issue.getTitle(),
                issue.getDescription(),
                issue.getIssueType(),
                issue.getPriority(),
                issue.getStatus(),
                assignee,
                reporter,
                labels,
                issue.getDueDate(),
                issue.getCreatedAt(),
                issue.getUpdatedAt()
        );
    }
}