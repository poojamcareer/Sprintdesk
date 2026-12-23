package com.sprintdesk.backend.comment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CommentRequest(

        @NotBlank(message = "Comment text is required")
        @Size(max = 5000, message = "Comment must be at most 5000 characters")
        String body
) {
}