package com.sprintdesk.backend.comment;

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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.sprintdesk.backend.comment.dto.CommentRequest;
import com.sprintdesk.backend.comment.dto.CommentResponse;
import com.sprintdesk.backend.common.PageResponse;
import com.sprintdesk.backend.security.AuthenticatedUser;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/workspaces/{workspaceId}/projects/{projectId}/issues/{number}/comments")
public class CommentController {

    private final CommentService commentService;

    public CommentController(CommentService commentService) {
        this.commentService = commentService;
    }

    @PostMapping
    public ResponseEntity<CommentResponse> add(@AuthenticationPrincipal AuthenticatedUser principal,
                                               @PathVariable UUID workspaceId,
                                               @PathVariable UUID projectId,
                                               @PathVariable long number,
                                               @Valid @RequestBody CommentRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(commentService.add(principal.id(), workspaceId, projectId, number, request));
    }

    @GetMapping
    public PageResponse<CommentResponse> list(@AuthenticationPrincipal AuthenticatedUser principal,
                                              @PathVariable UUID workspaceId,
                                              @PathVariable UUID projectId,
                                              @PathVariable long number,
                                              @RequestParam(defaultValue = "0") int page,
                                              @RequestParam(defaultValue = "50") int size) {
        return commentService.list(principal.id(), workspaceId, projectId, number, page, size);
    }

    @PutMapping("/{commentId}")
    public CommentResponse edit(@AuthenticationPrincipal AuthenticatedUser principal,
                                @PathVariable UUID workspaceId,
                                @PathVariable UUID projectId,
                                @PathVariable long number,
                                @PathVariable UUID commentId,
                                @Valid @RequestBody CommentRequest request) {
        return commentService.edit(principal.id(), workspaceId, projectId, number, commentId, request);
    }

    @DeleteMapping("/{commentId}")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal AuthenticatedUser principal,
                                       @PathVariable UUID workspaceId,
                                       @PathVariable UUID projectId,
                                       @PathVariable long number,
                                       @PathVariable UUID commentId) {
        commentService.delete(principal.id(), workspaceId, projectId, number, commentId);
        return ResponseEntity.noContent().build();
    }
}