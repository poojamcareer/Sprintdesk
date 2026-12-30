package com.sprintdesk.backend.realtime;

import java.time.Instant;
import java.util.UUID;

/**
 * A signal that something changed. It deliberately carries only ids: never titles, descriptions
 * or comment text. Clients react by re-reading the data through the REST API, which enforces
 * every permission rule.
 */
public record RealtimeEvent(
        RealtimeEventType type,
        UUID workspaceId,
        UUID projectId,
        Long issueNumber,
        String occurredAt
) {
    public static RealtimeEvent of(RealtimeEventType type, UUID workspaceId, UUID projectId, Long issueNumber) {
        return new RealtimeEvent(type, workspaceId, projectId, issueNumber, Instant.now().toString());
    }
}