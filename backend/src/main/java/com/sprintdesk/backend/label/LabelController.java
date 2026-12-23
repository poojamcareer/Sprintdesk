package com.sprintdesk.backend.label;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.sprintdesk.backend.label.dto.LabelRequest;
import com.sprintdesk.backend.label.dto.LabelResponse;
import com.sprintdesk.backend.security.AuthenticatedUser;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/workspaces/{workspaceId}/labels")
public class LabelController {

    private final LabelService labelService;

    public LabelController(LabelService labelService) {
        this.labelService = labelService;
    }

    @PostMapping
    public ResponseEntity<LabelResponse> create(@AuthenticationPrincipal AuthenticatedUser principal,
                                                @PathVariable UUID workspaceId,
                                                @Valid @RequestBody LabelRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(labelService.create(principal.id(), workspaceId, request));
    }

    @GetMapping
    public List<LabelResponse> list(@AuthenticationPrincipal AuthenticatedUser principal,
                                    @PathVariable UUID workspaceId) {
        return labelService.list(principal.id(), workspaceId);
    }

    @PutMapping("/{labelId}")
    public LabelResponse update(@AuthenticationPrincipal AuthenticatedUser principal,
                                @PathVariable UUID workspaceId,
                                @PathVariable UUID labelId,
                                @Valid @RequestBody LabelRequest request) {
        return labelService.update(principal.id(), workspaceId, labelId, request);
    }

    @DeleteMapping("/{labelId}")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal AuthenticatedUser principal,
                                       @PathVariable UUID workspaceId,
                                       @PathVariable UUID labelId) {
        labelService.delete(principal.id(), workspaceId, labelId);
        return ResponseEntity.noContent().build();
    }
}