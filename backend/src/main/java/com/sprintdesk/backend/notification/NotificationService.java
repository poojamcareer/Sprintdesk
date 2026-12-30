package com.sprintdesk.backend.notification;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sprintdesk.backend.issue.Issue;
import com.sprintdesk.backend.project.Project;
import com.sprintdesk.backend.workspace.WorkspaceMemberRepository;

/**
 * Decides who is notified about what. Every method runs inside the caller's transaction, so a
 * notification is saved if and only if the change that caused it is saved.
 */
@Service
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final WorkspaceMemberRepository memberRepository;
    private final ApplicationEventPublisher events;

    public NotificationService(NotificationRepository notificationRepository,
                               WorkspaceMemberRepository memberRepository,
                               ApplicationEventPublisher events) {
        this.notificationRepository = notificationRepository;
        this.memberRepository = memberRepository;
        this.events = events;
    }

    @Transactional
    public void issueAssigned(Issue issue, Project project, UUID actorId, UUID assigneeId) {
        create(NotificationType.ISSUE_ASSIGNED, null, issue, project, actorId, Set.of(assigneeId));
    }

    @Transactional
    public void statusChanged(Issue issue, Project project, UUID actorId) {
        create(NotificationType.STATUS_CHANGED, issue.getStatus().name(), issue, project, actorId, participants(issue));
    }

    @Transactional
    public void commentAdded(Issue issue, Project project, UUID actorId) {
        create(NotificationType.COMMENT_ADDED, null, issue, project, actorId, participants(issue));
    }

    /** The people who care about an issue: whoever reported it and whoever is working on it. */
    private Set<UUID> participants(Issue issue) {
        Set<UUID> people = new LinkedHashSet<>();
        people.add(issue.getReporterId());
        if (issue.getAssigneeId() != null) {
            people.add(issue.getAssigneeId());
        }
        return people;
    }

    private void create(NotificationType type, String detail, Issue issue, Project project,
                        UUID actorId, Set<UUID> candidates) {
        Set<UUID> recipients = new LinkedHashSet<>(candidates);
        recipients.remove(actorId); // you are never notified about your own actions
        recipients.retainAll(memberRepository.findUserIdsByWorkspaceId(project.getWorkspaceId())); // members only
        if (recipients.isEmpty()) {
            return;
        }

        String issueKey = project.getProjectKey() + "-" + issue.getIssueNumber();
        for (UUID recipientId : recipients) {
            notificationRepository.save(new Notification(recipientId, project.getWorkspaceId(), project.getId(),
                    issue.getId(), issue.getIssueNumber(), issueKey, issue.getTitle(), type, detail, actorId));
        }
        events.publishEvent(new NotificationsCreated(
                Set.copyOf(recipients), project.getWorkspaceId(), project.getId(), issue.getIssueNumber()));
    }
}