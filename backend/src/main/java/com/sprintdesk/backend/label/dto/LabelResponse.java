package com.sprintdesk.backend.label.dto;

import java.util.UUID;

import com.sprintdesk.backend.label.Label;

public record LabelResponse(UUID id, String name, String color) {

    public static LabelResponse from(Label label) {
        return new LabelResponse(label.getId(), label.getName(), label.getColor());
    }
}