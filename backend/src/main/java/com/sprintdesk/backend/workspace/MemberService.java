package com.sprintdesk.backend.workspace;

import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sprintdesk.backend.common.BadRequestException;
import com.sprintdesk.backend.common.ForbiddenException;
import com.sprintdesk.backend.common.ResourceNotFoundException;
import com.sprintdesk.backend.issue.IssueRepository;
import com.sprintdesk.backend.workspace.dto.MemberResponse;

@Service
public class MemberService {

    private final WorkspaceMemberRepository memberRepository;
    private final WorkspaceAccessService access;
    private final IssueRepository issueRepository;

    public MemberService(WorkspaceMemberRepository memberRepository,
                         WorkspaceAccessService access,
                         IssueRepository issueRepository) {
        this.memberRepository = memberRepository;
        this.access = access;
        this.issueRepository = issueRepository;
    }

    @Transactional
    public MemberResponse changeRole(UUID actorId, UUID workspaceId, UUID targetUserId, WorkspaceRole newRole) {
        WorkspaceMember actor = access.requireRole(workspaceId, actorId, WorkspaceRole.ADMIN);
        WorkspaceMember target = findMember(workspaceId, targetUserId);

        if (newRole == WorkspaceRole.OWNER) {
            throw new BadRequestException("Use the transfer-ownership endpoint to make someone the owner");
        }
        if (target.getRole() == WorkspaceRole.OWNER) {
            throw new BadRequestException("The owner's role cannot be changed; transfer ownership instead");
        }
        if (!actor.getRole().outranks(target.getRole()) || !actor.getRole().outranks(newRole)) {
            throw new ForbiddenException("You can only manage members ranked below you, and only grant roles below your own");
        }

        target.changeRole(newRole);
        return MemberResponse.from(target);
    }

    @Transactional
    public void remove(UUID actorId, UUID workspaceId, UUID targetUserId) {
        WorkspaceMember actor = access.requireRole(workspaceId, actorId, WorkspaceRole.ADMIN);
        WorkspaceMember target = findMember(workspaceId, targetUserId);

        if (!actor.getRole().outranks(target.getRole())) {
            throw new ForbiddenException("You can only remove members ranked below you");
        }
        memberRepository.delete(target);
        issueRepository.unassignUserInWorkspace(targetUserId, workspaceId);
    }

    @Transactional
    public void leave(UUID userId, UUID workspaceId) {
        WorkspaceMember member = access.requireMembership(workspaceId, userId);

        if (member.getRole() == WorkspaceRole.OWNER) {
            throw new BadRequestException("Owners must transfer ownership (or delete the workspace) before leaving");
        }
        memberRepository.delete(member);
        issueRepository.unassignUserInWorkspace(userId, workspaceId);
    }

    @Transactional
    public void transferOwnership(UUID actorId, UUID workspaceId, UUID newOwnerId) {
        WorkspaceMember current = access.requireRole(workspaceId, actorId, WorkspaceRole.OWNER);

        if (newOwnerId.equals(actorId)) {
            throw new BadRequestException("You are already the owner");
        }
        WorkspaceMember next = findMember(workspaceId, newOwnerId);

        // The database allows only one OWNER per workspace, and checks the rule after each
        // statement. So demote the old owner and flush BEFORE promoting the new one.
        current.changeRole(WorkspaceRole.ADMIN);
        memberRepository.saveAndFlush(current);

        next.changeRole(WorkspaceRole.OWNER);
        memberRepository.saveAndFlush(next);
    }

    private WorkspaceMember findMember(UUID workspaceId, UUID userId) {
        return memberRepository.findMembership(workspaceId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Member not found"));
    }
}