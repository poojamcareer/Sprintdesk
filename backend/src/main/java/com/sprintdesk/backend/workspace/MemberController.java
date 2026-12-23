package com.sprintdesk.backend.workspace;

import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.sprintdesk.backend.security.AuthenticatedUser;
import com.sprintdesk.backend.workspace.dto.ChangeRoleRequest;
import com.sprintdesk.backend.workspace.dto.MemberResponse;
import com.sprintdesk.backend.workspace.dto.TransferOwnershipRequest;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/workspaces/{workspaceId}")
public class MemberController {

    private final MemberService memberService;

    public MemberController(MemberService memberService) {
        this.memberService = memberService;
    }

    @PatchMapping("/members/{userId}")
    public MemberResponse changeRole(@AuthenticationPrincipal AuthenticatedUser principal,
                                     @PathVariable UUID workspaceId,
                                     @PathVariable UUID userId,
                                     @Valid @RequestBody ChangeRoleRequest request) {
        return memberService.changeRole(principal.id(), workspaceId, userId, request.role());
    }

    @DeleteMapping("/members/{userId}")
    public ResponseEntity<Void> remove(@AuthenticationPrincipal AuthenticatedUser principal,
                                       @PathVariable UUID workspaceId,
                                       @PathVariable UUID userId) {
        memberService.remove(principal.id(), workspaceId, userId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/leave")
    public ResponseEntity<Void> leave(@AuthenticationPrincipal AuthenticatedUser principal,
                                      @PathVariable UUID workspaceId) {
        memberService.leave(principal.id(), workspaceId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/transfer-ownership")
    public ResponseEntity<Void> transferOwnership(@AuthenticationPrincipal AuthenticatedUser principal,
                                                  @PathVariable UUID workspaceId,
                                                  @Valid @RequestBody TransferOwnershipRequest request) {
        memberService.transferOwnership(principal.id(), workspaceId, request.newOwnerId());
        return ResponseEntity.noContent().build();
    }
}