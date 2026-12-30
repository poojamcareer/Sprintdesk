package com.sprintdesk.backend.notification;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "notifications")
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "recipient_id", nullable = false, updatable = false)
    private UUID recipientId;

    @Column(name = "workspace_id", nullable = false, updatable = false)
    private UUID workspaceId;

    @Column(name = "project_id", nullable = false, updatable = false)
    private UUID projectId;

    @Column(name = "issue_id", nullable = false, updatable = false)
    private UUID issueId;

    @Column(name = "issue_number", nullable = false, updatable = false)
    private long issueNumber;

    @Column(name = "issue_key", nullable = false, updatable = false, length = 30)
    private String issueKey;

    @Column(name = "issue_title", nullable = false, updatable = false, length = 200)
    private String issueTitle;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 30)
    private NotificationType type;

    @Column(updatable = false, length = 30)
    private String detail;

    @Column(name = "actor_id", updatable = false)
    private UUID actorId;

    @Column(name = "read_at")
    private Instant readAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected Notification() {
        // required by JPA
    }

    public Notification(UUID recipientId, UUID workspaceId, UUID projectId, UUID issueId, long issueNumber,
                        String issueKey, String issueTitle, NotificationType type, String detail, UUID actorId) {
        this.recipientId = recipientId;
        this.workspaceId = workspaceId;
        this.projectId = projectId;
        this.issueId = issueId;
        this.issueNumber = issueNumber;
        this.issueKey = issueKey;
        this.issueTitle = issueTitle;
        this.type = type;
        this.detail = detail;
        this.actorId = actorId;
    }

    public void markRead() {
        if (readAt == null) {
            readAt = Instant.now();
        }
    }

    public boolean isRead() { return readAt != null; }

    public UUID getId() { return id; }
    public UUID getRecipientId() { return recipientId; }
    public UUID getWorkspaceId() { return workspaceId; }
    public UUID getProjectId() { return projectId; }
    public UUID getIssueId() { return issueId; }
    public long getIssueNumber() { return issueNumber; }
    public String getIssueKey() { return issueKey; }
    public String getIssueTitle() { return issueTitle; }
    public NotificationType getType() { return type; }
    public String getDetail() { return detail; }
    public UUID getActorId() { return actorId; }
    public Instant getReadAt() { return readAt; }
    public Instant getCreatedAt() { return createdAt; }
}