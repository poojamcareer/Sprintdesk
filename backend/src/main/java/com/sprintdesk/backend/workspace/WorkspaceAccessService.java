package com.sprintdesk.backend.workspace;

import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sprintdesk.backend.common.ForbiddenException;
import com.sprintdesk.backend.common.ResourceNotFoundException;

/**
 * The single place that answers "may this user touch this workspace?".
 * Every workspace-scoped feature must call it before reading or writing data.
 */
@Service
public class WorkspaceAccessService {

    private final WorkspaceMemberRepository memberRepository;

    public WorkspaceAccessService(WorkspaceMemberRepository memberRepository) {
        this.memberRepository = memberRepository;
    }

    /** Non-members get 404, so we never reveal that a workspace exists. */
    @Transactional(readOnly = true)
    public WorkspaceMember requireMembership(UUID workspaceId, UUID userId) {
        return memberRepository.findMembership(workspaceId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Workspace not found"));
    }

    /** Members without enough rank get 403. */
    @Transactional(readOnly = true)
    public WorkspaceMember requireRole(UUID workspaceId, UUID userId, WorkspaceRole minimum) {
        WorkspaceMember member = requireMembership(workspaceId, userId);
        if (!member.getRole().isAtLeast(minimum)) {
            throw new ForbiddenException("You do not have permission to perform this action");
        }
        return member;
    }
}