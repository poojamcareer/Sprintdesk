package com.sprintdesk.backend.issue.dto;

import java.time.LocalDate;
import java.util.UUID;

import com.sprintdesk.backend.issue.IssuePriority;
import com.sprintdesk.backend.issue.IssueStatus;
import com.sprintdesk.backend.issue.IssueType;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateIssueRequest(

        @NotBlank(message = "Title is required")
        @Size(max = 200, message = "Title must be at most 200 characters")
        String title,

        @Size(max = 10000, message = "Description must be at most 10000 characters")
        String description,

        IssueType type,
        IssuePriority priority,
        IssueStatus status,
        UUID assigneeId,
        LocalDate dueDate
) {
}