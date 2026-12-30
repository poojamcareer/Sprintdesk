package com.sprintdesk.backend.realtime;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Component
public class RealtimeEventInterceptor implements HandlerInterceptor {

    /** A controller whose URL has no workspace id can set this request attribute (a UUID). */
    public static final String WORKSPACE_ATTRIBUTE = "realtime.workspaceId";

    private static final String RECIPIENTS_BEFORE_ATTRIBUTE = "realtime.recipientsBefore";
    private static final Logger log = LoggerFactory.getLogger(RealtimeEventInterceptor.class);

    private final RealtimePublisher publisher;

    public RealtimeEventInterceptor(@Lazy RealtimePublisher publisher) {
        this.publisher = publisher;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        try {
            Optional<RealtimeEvent> event =
                    RealtimeEventClassifier.classify(request.getMethod(), request.getRequestURI());
            if (event.isPresent() && changesMembership(event.get().type())) {
                UUID[] before = publisher.membersOf(event.get().workspaceId()).toArray(new UUID[0]);
                request.setAttribute(RECIPIENTS_BEFORE_ATTRIBUTE, before);
            }
        } catch (RuntimeException failure) {
            log.warn("Could not capture the recipients of a realtime event", failure);
        }
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                Object handler, Exception ex) {
        int status = response.getStatus();
        if (ex != null || status < 200 || status >= 300) {
            return; // failed requests change nothing, so they announce nothing
        }
        try {
            Optional<RealtimeEvent> event =
                    RealtimeEventClassifier.classify(request.getMethod(), request.getRequestURI());
            if (event.isEmpty() && request.getAttribute(WORKSPACE_ATTRIBUTE) instanceof UUID workspaceId) {
                event = Optional.of(RealtimeEvent.of(RealtimeEventType.MEMBERS_CHANGED, workspaceId, null, null));
            }
            if (event.isEmpty()) {
                return;
            }
            List<UUID> before = request.getAttribute(RECIPIENTS_BEFORE_ATTRIBUTE) instanceof UUID[] ids
                    ? List.of(ids)
                    : List.of();
            publisher.publish(event.get(), before);
        } catch (RuntimeException failure) {
            log.warn("Could not publish a realtime event", failure);
        }
    }

    /** Removing a member or deleting a workspace changes who is a member; those people must still hear about it. */
    private static boolean changesMembership(RealtimeEventType type) {
        return type == RealtimeEventType.MEMBERS_CHANGED || type == RealtimeEventType.WORKSPACE_CHANGED;
    }
}