package com.sprintdesk.backend.issue;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

@Entity
@Table(name = "issues")
public class Issue {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "project_id", nullable = false, updatable = false)
    private UUID projectId;

    @Column(name = "issue_number", nullable = false, updatable = false)
    private long issueNumber;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(length = 10000)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "issue_type", nullable = false, length = 20)
    private IssueType issueType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private IssuePriority priority;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private IssueStatus status;

    @Column(name = "assignee_id")
    private UUID assigneeId;

    @Column(name = "reporter_id", nullable = false, updatable = false)
    private UUID reporterId;

    @Column(name = "due_date")
    private LocalDate dueDate;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Issue() {
        // required by JPA
    }

    public Issue(UUID projectId, long issueNumber, String title, String description,
                 IssueType issueType, IssuePriority priority, IssueStatus status,
                 UUID assigneeId, UUID reporterId, LocalDate dueDate) {
        this.projectId = projectId;
        this.issueNumber = issueNumber;
        this.title = title;
        this.description = description;
        this.issueType = issueType;
        this.priority = priority;
        this.status = status;
        this.assigneeId = assigneeId;
        this.reporterId = reporterId;
        this.dueDate = dueDate;
    }

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    public void updateDetails(String title, String description, IssueType issueType,
                              IssuePriority priority, LocalDate dueDate) {
        this.title = title;
        this.description = description;
        this.issueType = issueType;
        this.priority = priority;
        this.dueDate = dueDate;
        touch();
    }

    public void changeStatus(IssueStatus status) {
        this.status = status;
        touch();
    }

    public void assignTo(UUID assigneeId) {
        this.assigneeId = assigneeId;
        touch();
    }

    private void touch() {
        this.updatedAt = Instant.now();
    }

    public UUID getId() { return id; }
    public UUID getProjectId() { return projectId; }
    public long getIssueNumber() { return issueNumber; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public IssueType getIssueType() { return issueType; }
    public IssuePriority getPriority() { return priority; }
    public IssueStatus getStatus() { return status; }
    public UUID getAssigneeId() { return assigneeId; }
    public UUID getReporterId() { return reporterId; }
    public LocalDate getDueDate() { return dueDate; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}