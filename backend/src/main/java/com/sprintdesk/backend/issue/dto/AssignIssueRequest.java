package com.sprintdesk.backend.issue.dto;

import java.util.UUID;

/** A null assigneeId means "unassign". */
public record AssignIssueRequest(UUID assigneeId) {
}