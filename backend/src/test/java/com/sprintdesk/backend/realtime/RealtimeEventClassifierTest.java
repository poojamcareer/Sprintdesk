package com.sprintdesk.backend.realtime;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import org.junit.jupiter.api.Test;

class RealtimeEventClassifierTest {

    private static final UUID WORKSPACE = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID PROJECT = UUID.fromString("22222222-2222-2222-2222-222222222222");
    private static final String WS = "/api/workspaces/" + WORKSPACE;
    private static final String PRJ = WS + "/projects/" + PROJECT;

    private static void assertEvent(String method, String path, RealtimeEventType type, UUID project, Long number) {
        RealtimeEvent event = RealtimeEventClassifier.classify(method, path)
                .orElseThrow(() -> new AssertionError("No event for " + method + " " + path));
        assertThat(event.type()).as(method + " " + path).isEqualTo(type);
        assertThat(event.workspaceId()).isEqualTo(WORKSPACE);
        assertThat(event.projectId()).isEqualTo(project);
        assertThat(event.issueNumber()).isEqualTo(number);
    }

    private static void assertIgnored(String method, String path) {
        assertThat(RealtimeEventClassifier.classify(method, path)).as(method + " " + path).isEmpty();
    }

    @Test
    void issueWrites_mapToIssueEvents() {
        assertEvent("POST", PRJ + "/issues", RealtimeEventType.ISSUE_CREATED, PROJECT, null);
        assertEvent("PUT", PRJ + "/issues/7", RealtimeEventType.ISSUE_UPDATED, PROJECT, 7L);
        assertEvent("DELETE", PRJ + "/issues/7", RealtimeEventType.ISSUE_DELETED, PROJECT, 7L);
        assertEvent("PATCH", PRJ + "/issues/7/status", RealtimeEventType.ISSUE_STATUS_CHANGED, PROJECT, 7L);
        assertEvent("PUT", PRJ + "/issues/7/assignee", RealtimeEventType.ISSUE_ASSIGNED, PROJECT, 7L);
        assertEvent("PUT", PRJ + "/issues/7/labels", RealtimeEventType.ISSUE_LABELS_CHANGED, PROJECT, 7L);
    }

    @Test
    void commentWrites_mapToCommentEvents() {
        assertEvent("POST", PRJ + "/issues/7/comments", RealtimeEventType.COMMENT_ADDED, PROJECT, 7L);
        assertEvent("PUT", PRJ + "/issues/7/comments/" + UUID.randomUUID(), RealtimeEventType.COMMENT_UPDATED, PROJECT, 7L);
        assertEvent("DELETE", PRJ + "/issues/7/comments/" + UUID.randomUUID(), RealtimeEventType.COMMENT_DELETED, PROJECT, 7L);
    }

    @Test
    void projectWrites_mapToProjectChanged() {
        assertEvent("POST", WS + "/projects", RealtimeEventType.PROJECT_CHANGED, null, null);
        assertEvent("PUT", PRJ, RealtimeEventType.PROJECT_CHANGED, PROJECT, null);
        assertEvent("POST", PRJ + "/archive", RealtimeEventType.PROJECT_CHANGED, PROJECT, null);
        assertEvent("POST", PRJ + "/unarchive", RealtimeEventType.PROJECT_CHANGED, PROJECT, null);
        assertEvent("DELETE", PRJ, RealtimeEventType.PROJECT_CHANGED, PROJECT, null);
    }

    @Test
    void workspaceMembersAndLabelWrites_mapToTheirEvents() {
        assertEvent("PATCH", WS, RealtimeEventType.WORKSPACE_CHANGED, null, null);
        assertEvent("DELETE", WS, RealtimeEventType.WORKSPACE_CHANGED, null, null);
        assertEvent("PATCH", WS + "/members/" + UUID.randomUUID(), RealtimeEventType.MEMBERS_CHANGED, null, null);
        assertEvent("DELETE", WS + "/members/" + UUID.randomUUID(), RealtimeEventType.MEMBERS_CHANGED, null, null);
        assertEvent("POST", WS + "/leave", RealtimeEventType.MEMBERS_CHANGED, null, null);
        assertEvent("POST", WS + "/transfer-ownership", RealtimeEventType.MEMBERS_CHANGED, null, null);
        assertEvent("POST", WS + "/invitations", RealtimeEventType.MEMBERS_CHANGED, null, null);
        assertEvent("POST", WS + "/labels", RealtimeEventType.LABELS_CHANGED, null, null);
        assertEvent("DELETE", WS + "/labels/" + UUID.randomUUID(), RealtimeEventType.LABELS_CHANGED, null, null);
    }

    @Test
    void readsAndUnrelatedPaths_areIgnored() {
        assertIgnored("GET", PRJ + "/issues");
        assertIgnored("GET", WS);
        assertIgnored("POST", "/api/auth/login");
        assertIgnored("POST", "/api/workspaces");
        assertIgnored("POST", "/api/invitations/accept");
        assertIgnored("PATCH", "/api/users/me");
        assertIgnored("POST", "/api/workspaces/not-a-uuid/projects");
        assertIgnored("POST", WS + "/something-else");
    }

    @Test
    void malformedIssueNumbersAndTrailingSlashes_areHandled() {
        assertIgnored("PUT", PRJ + "/issues/abc");
        assertIgnored("DELETE", PRJ + "/issues/abc/comments");
        assertEvent("POST", PRJ + "/issues/", RealtimeEventType.ISSUE_CREATED, PROJECT, null);
    }
}