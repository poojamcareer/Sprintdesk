package com.sprintdesk.backend.issue.dto;

import com.sprintdesk.backend.issue.IssueStatus;

import jakarta.validation.constraints.NotNull;

public record ChangeStatusRequest(

        @NotNull(message = "Status is required")
        IssueStatus status
) {
}