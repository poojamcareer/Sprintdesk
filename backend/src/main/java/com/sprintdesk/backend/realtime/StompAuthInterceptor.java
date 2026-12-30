package com.sprintdesk.backend.realtime;

import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessageDeliveryException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.stereotype.Component;

import com.sprintdesk.backend.security.AuthenticatedUser;
import com.sprintdesk.backend.security.JwtService;

@Component
public class StompAuthInterceptor implements ChannelInterceptor {

    private static final String BEARER = "Bearer ";
    private static final String OWN_QUEUE = "/user/queue/events";

    private final JwtService jwtService;

    public StompAuthInterceptor(JwtService jwtService) {
        this.jwtService = jwtService;
    }

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        StompCommand command = accessor == null ? null : accessor.getCommand();
        if (command == null) {
            return message;
        }

        switch (command) {
            case CONNECT, STOMP -> authenticate(accessor);
            case SUBSCRIBE -> requireOwnQueue(accessor);
            case SEND -> throw new MessageDeliveryException("Clients may not send messages");
            default -> {
                // UNSUBSCRIBE, DISCONNECT and acknowledgements need no extra checks
            }
        }
        return message;
    }

    private void authenticate(StompHeaderAccessor accessor) {
        String header = accessor.getFirstNativeHeader("Authorization");
        if (header == null || !header.startsWith(BEARER)) {
            throw new MessageDeliveryException("Missing bearer token");
        }
        AuthenticatedUser user = jwtService.parse(header.substring(BEARER.length()).trim())
                .orElseThrow(() -> new MessageDeliveryException("Invalid or expired token"));
        accessor.setUser(new StompUser(user.id().toString()));
    }

    private void requireOwnQueue(StompHeaderAccessor accessor) {
        if (accessor.getUser() == null) {
            throw new MessageDeliveryException("Not authenticated");
        }
        if (!OWN_QUEUE.equals(accessor.getDestination())) {
            throw new MessageDeliveryException("Subscription not allowed");
        }
    }
}