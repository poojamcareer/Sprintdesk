package com.sprintdesk.backend.notification;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import com.sprintdesk.backend.realtime.RealtimeEvent;
import com.sprintdesk.backend.realtime.RealtimeEventType;
import com.sprintdesk.backend.realtime.RealtimePublisher;

@Component
public class NotificationPusher {

    private static final Logger log = LoggerFactory.getLogger(NotificationPusher.class);

    private final RealtimePublisher publisher;

    public NotificationPusher(RealtimePublisher publisher) {
        this.publisher = publisher;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onNotificationsCreated(NotificationsCreated created) {
        try {
            RealtimeEvent event = RealtimeEvent.of(RealtimeEventType.NOTIFICATION_CREATED,
                    created.workspaceId(), created.projectId(), created.issueNumber());
            publisher.publishTo(event, created.recipients());
        } catch (RuntimeException failure) {
            // A missed live signal must never undo or fail the change that caused it.
            log.warn("Could not push a notification signal", failure);
        }
    }
}