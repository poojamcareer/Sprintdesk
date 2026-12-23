package com.sprintdesk.backend.issue;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.sprintdesk.backend.common.PageResponse;
import com.sprintdesk.backend.issue.dto.AssignIssueRequest;
import com.sprintdesk.backend.issue.dto.ChangeStatusRequest;
import com.sprintdesk.backend.issue.dto.CreateIssueRequest;
import com.sprintdesk.backend.issue.dto.IssueResponse;
import com.sprintdesk.backend.issue.dto.SetLabelsRequest;
import com.sprintdesk.backend.issue.dto.UpdateIssueRequest;
import com.sprintdesk.backend.security.AuthenticatedUser;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/workspaces/{workspaceId}/projects/{projectId}/issues")
public class IssueController {

    private final IssueService issueService;

    public IssueController(IssueService issueService) {
        this.issueService = issueService;
    }

    @PostMapping
    public ResponseEntity<IssueResponse> create(@AuthenticationPrincipal AuthenticatedUser principal,
                                                @PathVariable UUID workspaceId,
                                                @PathVariable UUID projectId,
                                                @Valid @RequestBody CreateIssueRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(issueService.create(principal.id(), workspaceId, projectId, request));
    }

    @GetMapping
    public PageResponse<IssueResponse> list(@AuthenticationPrincipal AuthenticatedUser principal,
                                            @PathVariable UUID workspaceId,
                                            @PathVariable UUID projectId,
                                            @RequestParam(required = false) IssueStatus status,
                                            @RequestParam(required = false) IssuePriority priority,
                                            @RequestParam(required = false) IssueType type,
                                            @RequestParam(required = false) UUID assigneeId,
                                            @RequestParam(defaultValue = "false") boolean unassigned,
                                            @RequestParam(required = false) UUID labelId,
                                            @RequestParam(required = false) String q,
                                            @RequestParam(defaultValue = "0") int page,
                                            @RequestParam(defaultValue = "20") int size,
                                            @RequestParam(defaultValue = "number") String sort,
                                            @RequestParam(defaultValue = "desc") String direction) {
        IssueFilter filter = new IssueFilter(status, priority, type, assigneeId, unassigned, labelId, q);
        return issueService.list(principal.id(), workspaceId, projectId, filter, page, size, sort, direction);
    }

    @GetMapping("/{number}")
    public IssueResponse get(@AuthenticationPrincipal AuthenticatedUser principal,
                             @PathVariable UUID workspaceId,
                             @PathVariable UUID projectId,
                             @PathVariable long number) {
        return issueService.get(principal.id(), workspaceId, projectId, number);
    }

    @PutMapping("/{number}")
    public IssueResponse update(@AuthenticationPrincipal AuthenticatedUser principal,
                                @PathVariable UUID workspaceId,
                                @PathVariable UUID projectId,
                                @PathVariable long number,
                                @Valid @RequestBody UpdateIssueRequest request) {
        return issueService.update(principal.id(), workspaceId, projectId, number, request);
    }

    @PatchMapping("/{number}/status")
    public IssueResponse changeStatus(@AuthenticationPrincipal AuthenticatedUser principal,
                                      @PathVariable UUID workspaceId,
                                      @PathVariable UUID projectId,
                                      @PathVariable long number,
                                      @Valid @RequestBody ChangeStatusRequest request) {
        return issueService.changeStatus(principal.id(), workspaceId, projectId, number, request);
    }

    @PutMapping("/{number}/assignee")
    public IssueResponse assign(@AuthenticationPrincipal AuthenticatedUser principal,
                                @PathVariable UUID workspaceId,
                                @PathVariable UUID projectId,
                                @PathVariable long number,
                                @RequestBody AssignIssueRequest request) {
        return issueService.assign(principal.id(), workspaceId, projectId, number, request);
    }

    @PutMapping("/{number}/labels")
    public IssueResponse setLabels(@AuthenticationPrincipal AuthenticatedUser principal,
                                   @PathVariable UUID workspaceId,
                                   @PathVariable UUID projectId,
                                   @PathVariable long number,
                                   @Valid @RequestBody SetLabelsRequest request) {
        return issueService.setLabels(principal.id(), workspaceId, projectId, number, request);
    }

    @DeleteMapping("/{number}")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal AuthenticatedUser principal,
                                       @PathVariable UUID workspaceId,
                                       @PathVariable UUID projectId,
                                       @PathVariable long number) {
        issueService.delete(principal.id(), workspaceId, projectId, number);
        return ResponseEntity.noContent().build();
    }
}