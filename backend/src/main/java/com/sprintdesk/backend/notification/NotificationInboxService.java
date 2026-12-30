package com.sprintdesk.backend.notification;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sprintdesk.backend.common.BadRequestException;
import com.sprintdesk.backend.common.PageResponse;
import com.sprintdesk.backend.common.ResourceNotFoundException;
import com.sprintdesk.backend.notification.dto.NotificationResponse;
import com.sprintdesk.backend.user.User;
import com.sprintdesk.backend.user.UserRepository;
import com.sprintdesk.backend.user.dto.UserSummary;
import com.sprintdesk.backend.workspace.Workspace;
import com.sprintdesk.backend.workspace.WorkspaceRepository;

@Service
public class NotificationInboxService {

    private static final int MAX_PAGE_SIZE = 100;
    private static final int MAX_PAGE = 100_000;

    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;
    private final WorkspaceRepository workspaceRepository;

    public NotificationInboxService(NotificationRepository notificationRepository,
                                    UserRepository userRepository,
                                    WorkspaceRepository workspaceRepository) {
        this.notificationRepository = notificationRepository;
        this.userRepository = userRepository;
        this.workspaceRepository = workspaceRepository;
    }

    @Transactional(readOnly = true)
    public PageResponse<NotificationResponse> list(UUID userId, boolean unreadOnly, int page, int size) {
        if (page < 0 || page > MAX_PAGE || size < 1 || size > MAX_PAGE_SIZE) {
            throw new BadRequestException("page must be between 0 and " + MAX_PAGE
                    + " and size between 1 and " + MAX_PAGE_SIZE);
        }

        Page<Notification> result = notificationRepository.findVisible(userId, unreadOnly, PageRequest.of(page, size));
        List<Notification> items = result.getContent();

        // One query each for the actors and the workspace names of the whole page.
        Set<UUID> actorIds = items.stream().map(Notification::getActorId).filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Set<UUID> workspaceIds = items.stream().map(Notification::getWorkspaceId).collect(Collectors.toSet());
        Map<UUID, UserSummary> actors = userRepository.findAllById(actorIds).stream()
                .collect(Collectors.toMap(User::getId, UserSummary::from));
        Map<UUID, String> workspaceNames = workspaceRepository.findAllById(workspaceIds).stream()
                .collect(Collectors.toMap(Workspace::getId, Workspace::getName));

        List<NotificationResponse> content = items.stream()
                .map(notification -> NotificationResponse.of(
                        notification,
                        workspaceNames.getOrDefault(notification.getWorkspaceId(), ""),
                        notification.getActorId() == null ? null : actors.get(notification.getActorId())))
                .toList();

        return new PageResponse<>(content, page, size, result.getTotalElements(), result.getTotalPages());
    }

    @Transactional(readOnly = true)
    public long unreadCount(UUID userId) {
        return notificationRepository.countUnread(userId);
    }

    @Transactional
    public void markRead(UUID userId, UUID notificationId) {
        Notification notification = notificationRepository.findByIdAndRecipientId(notificationId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Notification not found"));
        notification.markRead();
    }

    @Transactional
    public void markAllRead(UUID userId) {
        notificationRepository.markAllRead(userId, Instant.now());
    }
}