package com.sprintdesk.backend.project.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateProjectRequest(

        @NotBlank(message = "Project key is required")
        @Pattern(regexp = "^[A-Za-z][A-Za-z0-9]{1,9}$",
                 message = "Key must be 2 to 10 letters or digits and start with a letter")
        String key,

        @NotBlank(message = "Project name is required")
        @Size(max = 100, message = "Project name must be at most 100 characters")
        String name,

        @Size(max = 2000, message = "Description must be at most 2000 characters")
        String description
) {
}