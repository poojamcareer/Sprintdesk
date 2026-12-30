package com.sprintdesk.backend.notification;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NotificationRepository extends JpaRepository<Notification, UUID> {

    /** Your notifications, but only from workspaces you are a member of right now. */
    String VISIBLE = """
            n.recipientId = :userId
            and exists (select 1 from WorkspaceMember m
                        where m.workspace.id = n.workspaceId and m.user.id = :userId)
            """;

    @Query(value = "select n from Notification n where " + VISIBLE
            + " and (:unreadOnly = false or n.readAt is null) order by n.createdAt desc, n.id desc",
            countQuery = "select count(n) from Notification n where " + VISIBLE
                    + " and (:unreadOnly = false or n.readAt is null)")
    Page<Notification> findVisible(@Param("userId") UUID userId,
                                   @Param("unreadOnly") boolean unreadOnly,
                                   Pageable pageable);

    @Query("select count(n) from Notification n where " + VISIBLE + " and n.readAt is null")
    long countUnread(@Param("userId") UUID userId);

    /** Filtering by recipient means somebody else's id is simply "not found". */
    Optional<Notification> findByIdAndRecipientId(UUID id, UUID recipientId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Notification n set n.readAt = :now where n.recipientId = :userId and n.readAt is null")
    int markAllRead(@Param("userId") UUID userId, @Param("now") Instant now);
}