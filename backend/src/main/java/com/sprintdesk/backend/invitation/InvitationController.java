package com.sprintdesk.backend.invitation;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.sprintdesk.backend.invitation.dto.AcceptInvitationRequest;
import com.sprintdesk.backend.invitation.dto.InvitationCreatedResponse;
import com.sprintdesk.backend.invitation.dto.InvitationResponse;
import com.sprintdesk.backend.invitation.dto.InviteRequest;
import com.sprintdesk.backend.security.AuthenticatedUser;
import com.sprintdesk.backend.workspace.dto.WorkspaceResponse;

import jakarta.validation.Valid;
import com.sprintdesk.backend.realtime.RealtimeEventInterceptor;

import jakarta.servlet.http.HttpServletRequest;

@RestController
@RequestMapping("/api")
public class InvitationController {

    private final InvitationService invitationService;

    public InvitationController(InvitationService invitationService) {
        this.invitationService = invitationService;
    }

    @PostMapping("/workspaces/{workspaceId}/invitations")
    public ResponseEntity<InvitationCreatedResponse> invite(@AuthenticationPrincipal AuthenticatedUser principal,
                                                            @PathVariable UUID workspaceId,
                                                            @Valid @RequestBody InviteRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(invitationService.invite(principal.id(), workspaceId, request));
    }

    @GetMapping("/workspaces/{workspaceId}/invitations")
    public List<InvitationResponse> listPending(@AuthenticationPrincipal AuthenticatedUser principal,
                                                @PathVariable UUID workspaceId) {
        return invitationService.listPending(principal.id(), workspaceId);
    }

    @DeleteMapping("/workspaces/{workspaceId}/invitations/{invitationId}")
    public ResponseEntity<Void> revoke(@AuthenticationPrincipal AuthenticatedUser principal,
                                       @PathVariable UUID workspaceId,
                                       @PathVariable UUID invitationId) {
        invitationService.revoke(principal.id(), workspaceId, invitationId);
        return ResponseEntity.noContent().build();
    }

        @PostMapping("/invitations/accept")
    public WorkspaceResponse accept(@AuthenticationPrincipal AuthenticatedUser principal,
                                    @Valid @RequestBody AcceptInvitationRequest request,
                                    HttpServletRequest httpRequest) {
        WorkspaceResponse workspace = invitationService.accept(principal.id(), request);
        httpRequest.setAttribute(RealtimeEventInterceptor.WORKSPACE_ATTRIBUTE, workspace.id());
        return workspace;
    }
}