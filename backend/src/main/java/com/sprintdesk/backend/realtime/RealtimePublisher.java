package com.sprintdesk.backend.realtime;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

import com.sprintdesk.backend.workspace.WorkspaceMemberRepository;

/** Sends an event to each person who is a member of the workspace at this moment. */
@Service
public class RealtimePublisher {

    private static final String USER_QUEUE = "/queue/events";

    private final SimpMessagingTemplate messagingTemplate;
    private final WorkspaceMemberRepository memberRepository;

    public RealtimePublisher(SimpMessagingTemplate messagingTemplate, WorkspaceMemberRepository memberRepository) {
        this.messagingTemplate = messagingTemplate;
        this.memberRepository = memberRepository;
    }

    public Set<UUID> membersOf(UUID workspaceId) {
        return new LinkedHashSet<>(memberRepository.findUserIdsByWorkspaceId(workspaceId));
    }

    /** extraRecipients are people who just stopped being members but must still hear about it. */
    public void publish(RealtimeEvent event, Collection<UUID> extraRecipients) {
        Set<UUID> recipients = membersOf(event.workspaceId());
        recipients.addAll(extraRecipients);
        for (UUID userId : recipients) {
            messagingTemplate.convertAndSendToUser(userId.toString(), USER_QUEUE, event);
        }
    }
}