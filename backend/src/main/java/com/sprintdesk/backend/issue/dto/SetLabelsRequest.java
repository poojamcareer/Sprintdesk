package com.sprintdesk.backend.issue.dto;

import java.util.Set;
import java.util.UUID;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record SetLabelsRequest(

        @NotNull(message = "labelIds is required")
        @Size(max = 20, message = "An issue can have at most 20 labels")
        Set<@NotNull UUID> labelIds
) {
}