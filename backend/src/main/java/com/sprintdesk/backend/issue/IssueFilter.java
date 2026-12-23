package com.sprintdesk.backend.issue;

import java.util.UUID;

public record IssueFilter(
        IssueStatus status,
        IssuePriority priority,
        IssueType type,
        UUID assigneeId,
        boolean unassigned,
        UUID labelId,
        String text
) {
}