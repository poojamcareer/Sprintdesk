package com.sprintdesk.backend.realtime;

import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class RealtimeEventClassifier {

    private static final Pattern WORKSPACE_PATH =
            Pattern.compile("^/api/workspaces/([0-9a-fA-F-]{36})(?:/(.*))?$");
    private static final Set<String> WRITE_METHODS = Set.of("POST", "PUT", "PATCH", "DELETE");

    private RealtimeEventClassifier() {
    }

    public static Optional<RealtimeEvent> classify(String httpMethod, String path) {
        String method = httpMethod.toUpperCase(Locale.ROOT);
        if (!WRITE_METHODS.contains(method)) {
            return none();
        }

        Matcher matcher = WORKSPACE_PATH.matcher(stripTrailingSlash(path));
        if (!matcher.matches()) {
            return none();
        }
        UUID workspaceId = parseUuid(matcher.group(1));
        if (workspaceId == null) {
            return none();
        }

        String rest = matcher.group(2);
        String[] segments = (rest == null || rest.isEmpty()) ? new String[0] : rest.split("/");

        if (segments.length == 0) {
            return event(RealtimeEventType.WORKSPACE_CHANGED, workspaceId, null, null);
        }
        return switch (segments[0]) {
            case "members", "leave", "transfer-ownership", "invitations" ->
                    event(RealtimeEventType.MEMBERS_CHANGED, workspaceId, null, null);
            case "labels" -> event(RealtimeEventType.LABELS_CHANGED, workspaceId, null, null);
            case "projects" -> classifyProject(method, workspaceId, segments);
            default -> none();
        };
    }

    private static Optional<RealtimeEvent> classifyProject(String method, UUID workspaceId, String[] segments) {
        UUID projectId = segments.length > 1 ? parseUuid(segments[1]) : null;

        // projects, projects/{id}, projects/{id}/archive, projects/{id}/unarchive
        if (segments.length < 3 || !"issues".equals(segments[2])) {
            return event(RealtimeEventType.PROJECT_CHANGED, workspaceId, projectId, null);
        }
        if (projectId == null) {
            return none();
        }
        if (segments.length == 3) {
            return method.equals("POST")
                    ? event(RealtimeEventType.ISSUE_CREATED, workspaceId, projectId, null)
                    : none();
        }

        Long number = parseLong(segments[3]);
        if (number == null) {
            return none();
        }
        if (segments.length == 4) {
            return switch (method) {
                case "PUT" -> event(RealtimeEventType.ISSUE_UPDATED, workspaceId, projectId, number);
                case "DELETE" -> event(RealtimeEventType.ISSUE_DELETED, workspaceId, projectId, number);
                default -> none();
            };
        }
        return switch (segments[4]) {
            case "status" -> event(RealtimeEventType.ISSUE_STATUS_CHANGED, workspaceId, projectId, number);
            case "assignee" -> event(RealtimeEventType.ISSUE_ASSIGNED, workspaceId, projectId, number);
            case "labels" -> event(RealtimeEventType.ISSUE_LABELS_CHANGED, workspaceId, projectId, number);
            case "comments" -> switch (method) {
                case "POST" -> event(RealtimeEventType.COMMENT_ADDED, workspaceId, projectId, number);
                case "PUT" -> event(RealtimeEventType.COMMENT_UPDATED, workspaceId, projectId, number);
                case "DELETE" -> event(RealtimeEventType.COMMENT_DELETED, workspaceId, projectId, number);
                default -> none();
            };
            default -> none();
        };
    }

    private static Optional<RealtimeEvent> event(RealtimeEventType type, UUID workspaceId,
                                                 UUID projectId, Long issueNumber) {
        return Optional.of(RealtimeEvent.of(type, workspaceId, projectId, issueNumber));
    }

    private static Optional<RealtimeEvent> none() {
        return Optional.empty();
    }

    private static String stripTrailingSlash(String path) {
        return path.length() > 1 && path.endsWith("/") ? path.substring(0, path.length() - 1) : path;
    }

    private static UUID parseUuid(String value) {
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private static Long parseLong(String value) {
        try {
            return Long.valueOf(value);
        } catch (NumberFormatException ex) {
            return null;
        }
    }
}