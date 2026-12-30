package com.sprintdesk.backend.notification.dto;

import java.time.Instant;
import java.util.UUID;

import com.sprintdesk.backend.notification.Notification;
import com.sprintdesk.backend.notification.NotificationType;
import com.sprintdesk.backend.user.dto.UserSummary;

public record NotificationResponse(
        UUID id,
        NotificationType type,
        String detail,
        UUID workspaceId,
        String workspaceName,
        UUID projectId,
        long issueNumber,
        String issueKey,
        String issueTitle,
        UserSummary actor,
        boolean read,
        Instant createdAt
) {
    public static NotificationResponse of(Notification notification, String workspaceName, UserSummary actor) {
        return new NotificationResponse(
                notification.getId(),
                notification.getType(),
                notification.getDetail(),
                notification.getWorkspaceId(),
                workspaceName,
                notification.getProjectId(),
                notification.getIssueNumber(),
                notification.getIssueKey(),
                notification.getIssueTitle(),
                actor,
                notification.isRead(),
                notification.getCreatedAt()
        );
    }
}