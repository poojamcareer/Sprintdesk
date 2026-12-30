package com.sprintdesk.backend.notification;

import java.util.Set;
import java.util.UUID;

public record NotificationsCreated(Set<UUID> recipients, UUID workspaceId, UUID projectId, long issueNumber) {
}