package com.sprintdesk.backend.invitation;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sprintdesk.backend.common.BadRequestException;
import com.sprintdesk.backend.common.ConflictException;
import com.sprintdesk.backend.common.ForbiddenException;
import com.sprintdesk.backend.common.ResourceNotFoundException;
import com.sprintdesk.backend.invitation.dto.AcceptInvitationRequest;
import com.sprintdesk.backend.invitation.dto.InvitationCreatedResponse;
import com.sprintdesk.backend.invitation.dto.InvitationResponse;
import com.sprintdesk.backend.invitation.dto.InviteRequest;
import com.sprintdesk.backend.security.TokenUtils;
import com.sprintdesk.backend.user.User;
import com.sprintdesk.backend.user.UserRepository;
import com.sprintdesk.backend.workspace.WorkspaceAccessService;
import com.sprintdesk.backend.workspace.WorkspaceMember;
import com.sprintdesk.backend.workspace.WorkspaceMemberRepository;
import com.sprintdesk.backend.workspace.WorkspaceRole;
import com.sprintdesk.backend.workspace.dto.WorkspaceResponse;

@Service
public class InvitationService {

    private final InvitationRepository invitationRepository;
    private final WorkspaceMemberRepository memberRepository;
    private final UserRepository userRepository;
    private final WorkspaceAccessService access;
    private final long expiryDays;

    public InvitationService(InvitationRepository invitationRepository,
                             WorkspaceMemberRepository memberRepository,
                             UserRepository userRepository,
                             WorkspaceAccessService access,
                             @Value("${app.invitations.expiry-days:7}") long expiryDays) {
        this.invitationRepository = invitationRepository;
        this.memberRepository = memberRepository;
        this.userRepository = userRepository;
        this.access = access;
        this.expiryDays = expiryDays;
    }

    @Transactional
    public InvitationCreatedResponse invite(UUID actorId, UUID workspaceId, InviteRequest request) {
        WorkspaceMember actor = access.requireRole(workspaceId, actorId, WorkspaceRole.ADMIN);
        WorkspaceRole role = request.role();

        if (role == WorkspaceRole.OWNER) {
            throw new BadRequestException("Invitations cannot grant the OWNER role");
        }
        if (!actor.getRole().outranks(role)) {
            throw new ForbiddenException("You cannot grant a role equal to or higher than your own");
        }

        String email = normalize(request.email());

        if (memberRepository.existsByWorkspaceIdAndEmail(workspaceId, email)) {
            throw new ConflictException("This person is already a member of the workspace");
        }

        invitationRepository.findByEmailAndStatus(workspaceId, email, InvitationStatus.PENDING)
                .ifPresent(existing -> {
                    if (!existing.isExpired()) {
                        throw new ConflictException("An invitation for this email is already pending");
                    }
                    existing.expire();
                    // Flush NOW: Hibernate runs INSERTs before UPDATEs, and the new row would
                    // otherwise hit the "one pending invitation per email" unique index.
                    invitationRepository.saveAndFlush(existing);
                });

        String rawToken = TokenUtils.generateToken();
        Invitation invitation = invitationRepository.save(new Invitation(
                actor.getWorkspace(),
                email,
                role,
                TokenUtils.sha256(rawToken),
                actorId,
                Instant.now().plus(expiryDays, ChronoUnit.DAYS)));

        return new InvitationCreatedResponse(InvitationResponse.from(invitation), rawToken);
    }

    @Transactional(readOnly = true)
    public List<InvitationResponse> listPending(UUID actorId, UUID workspaceId) {
        access.requireRole(workspaceId, actorId, WorkspaceRole.ADMIN);
        return invitationRepository.findAllByStatus(workspaceId, InvitationStatus.PENDING).stream()
                .map(InvitationResponse::from)
                .toList();
    }

    @Transactional
    public void revoke(UUID actorId, UUID workspaceId, UUID invitationId) {
        WorkspaceMember actor = access.requireRole(workspaceId, actorId, WorkspaceRole.ADMIN);

        Invitation invitation = invitationRepository.findInWorkspace(invitationId, workspaceId)
                .orElseThrow(() -> new ResourceNotFoundException("Invitation not found"));

        if (!actor.getRole().outranks(invitation.getRole())) {
            throw new ForbiddenException("You cannot revoke an invitation for a role equal to or higher than your own");
        }
        if (invitation.getStatus() != InvitationStatus.PENDING) {
            throw new ConflictException("This invitation is no longer pending");
        }
        invitation.revoke();
    }

    @Transactional
    public WorkspaceResponse accept(UUID userId, AcceptInvitationRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        // One generic message for every failure, so a caller learns nothing about why.
        Invitation invitation = invitationRepository
                .findByTokenHashWithWorkspace(TokenUtils.sha256(request.token().trim()))
                .filter(candidate -> candidate.getStatus() == InvitationStatus.PENDING)
                .filter(candidate -> !candidate.isExpired())
                .filter(candidate -> candidate.getEmail().equals(user.getEmail()))
                .orElseThrow(() -> new BadRequestException("Invalid or expired invitation"));

        if (memberRepository.findMembership(invitation.getWorkspace().getId(), userId).isPresent()) {
            throw new ConflictException("You are already a member of this workspace");
        }

        invitation.accept();
        WorkspaceMember member = memberRepository.save(
                new WorkspaceMember(invitation.getWorkspace(), user, invitation.getRole()));

        return WorkspaceResponse.of(invitation.getWorkspace(), member.getRole());
    }

    private String normalize(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}