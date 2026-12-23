package com.sprintdesk.backend.comment.dto;

import java.time.Instant;
import java.util.UUID;

import com.sprintdesk.backend.comment.Comment;
import com.sprintdesk.backend.user.dto.UserSummary;

public record CommentResponse(
        UUID id,
        String body,
        UserSummary author,
        boolean edited,
        Instant createdAt,
        Instant updatedAt
) {
    public static CommentResponse of(Comment comment, UserSummary author) {
        return new CommentResponse(
                comment.getId(),
                comment.getBody(),
                author,
                comment.isEdited(),
                comment.getCreatedAt(),
                comment.getUpdatedAt()
        );
    }
}