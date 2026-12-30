package com.sprintdesk.backend.realtime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.fail;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import java.nio.charset.StandardCharsets;

import org.springframework.messaging.Message;
import org.springframework.messaging.MessageHeaders;
import org.springframework.messaging.converter.MessageConverter;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.messaging.simp.stomp.StompFrameHandler;
import org.springframework.messaging.simp.stomp.StompHeaders;
import org.springframework.messaging.simp.stomp.StompSession;
import org.springframework.messaging.simp.stomp.StompSessionHandlerAdapter;
import org.springframework.messaging.simp.user.SimpUser;
import org.springframework.messaging.simp.user.SimpUserRegistry;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;

import com.sprintdesk.backend.BackendApplication;
import com.sprintdesk.backend.support.TestApi;
import com.sprintdesk.backend.support.TestUsers.TestUser;
import com.sprintdesk.backend.workspace.WorkspaceRole;

@SpringBootTest(classes = BackendApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class RealtimeIntegrationTest {

    private record Listener(StompSession session, BlockingQueue<String> inbox) {
    }

    @Value("${local.server.port}")
    private int port;
    @Autowired
    private WebApplicationContext context;
    @Autowired
    private SimpUserRegistry userRegistry;

    private TestApi api;
    private WebSocketStompClient stompClient;
    private final List<StompSession> sessions = new ArrayList<>();

    @BeforeEach
    void setUp() {
        // REST calls go through MockMvc (the same interceptors run); sockets are real.
        api = new TestApi(MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build());
        stompClient = new WebSocketStompClient(new StandardWebSocketClient());
                stompClient.setMessageConverter(jsonAsText());
    }

    @AfterEach
    void tearDown() {
        for (StompSession session : sessions) {
            if (session.isConnected()) {
                session.disconnect();
            }
        }
        stompClient.stop();
    }

    // ---------- connecting ----------

    @Test
    void connect_withoutToken_isRejected() {
        assertThatThrownBy(() -> open(null).get(4, TimeUnit.SECONDS));
    }

    @Test
    void connect_withInvalidToken_isRejected() {
        assertThatThrownBy(() -> open("not-a-real-token").get(4, TimeUnit.SECONDS));
    }

    // ---------- delivery ----------

    @Test
    void teamMember_receivesWorkspaceEvents_withoutAnySensitiveContent() throws Exception {
        TestUser owner = api.newUser();
        String ws = api.workspace(owner, "Realtime One");
        Listener listener = connect(owner);

        String project = api.project(owner, ws, "RT");
        long number = api.issue(owner, ws, project, "Secret roadmap title");
        String issue = TestApi.issuesPath(ws, project) + "/" + number;
        api.perform(patch(issue + "/status"), owner, "{\"status\":\"DONE\"}").andExpect(status().isOk());
        api.perform(post(issue + "/comments"), owner, "{\"body\":\"Confidential comment text\"}")
                .andExpect(status().isCreated());

        List<String> events = receive(listener, 4);

                assertThat(events).anyMatch(e -> e.contains("\"type\":\"PROJECT_CHANGED\""));
        assertThat(events).anyMatch(e -> e.contains("\"type\":\"ISSUE_CREATED\""));
        assertThat(events).anyMatch(e -> e.contains("\"type\":\"ISSUE_STATUS_CHANGED\"")
                && e.contains("\"issueNumber\":" + number));
        assertThat(events).anyMatch(e -> e.contains("\"type\":\"COMMENT_ADDED\""));
        assertThat(events).allMatch(e -> e.contains("\"workspaceId\":\"" + ws + "\""));
        assertThat(events).noneMatch(e -> e.contains("Secret roadmap title") || e.contains("Confidential comment text"));
    }

    @Test
    void events_reachTeammates_butNeverOtherWorkspaces() throws Exception {
        TestUser owner = api.newUser();
        TestUser teammate = api.newUser();
        TestUser outsider = api.newUser();
        String ws = api.workspace(owner, "Team Space");
        api.workspace(outsider, "Other Space");
        api.join(ws, owner, teammate, WorkspaceRole.VIEWER);

        Listener teammateListener = connect(teammate);
        Listener outsiderListener = connect(outsider);

        api.project(owner, ws, "ISO");

        assertThat(receive(teammateListener, 1).get(0)).contains("\"type\":\"PROJECT_CHANGED\"");
        assertNothingArrives(outsiderListener);
    }

    @Test
    void acceptingAnInvitation_notifiesExistingMembers() throws Exception {
        TestUser owner = api.newUser();
        TestUser newcomer = api.newUser();
        String ws = api.workspace(owner, "Growing Team");
        Listener ownerListener = connect(owner);

        api.join(ws, owner, newcomer, WorkspaceRole.MEMBER); // an invitation, then its acceptance

        List<String> events = receive(ownerListener, 2);
        assertThat(events).allMatch(e -> e.contains("\"type\":\"MEMBERS_CHANGED\"")
                && e.contains("\"workspaceId\":\"" + ws + "\""));
    }

    @Test
    void removedMember_getsTheRemovalNotice_butNothingAfter() throws Exception {
        TestUser owner = api.newUser();
        TestUser member = api.newUser();
        String ws = api.workspace(owner, "Removal Space");
        api.join(ws, owner, member, WorkspaceRole.MEMBER);
        Listener memberListener = connect(member);

        api.perform(delete("/api/workspaces/" + ws + "/members/" + api.userId(member)), owner, null)
                .andExpect(status().isNoContent());
        assertThat(receive(memberListener, 1).get(0)).contains("\"type\":\"MEMBERS_CHANGED\"");

        api.project(owner, ws, "GONE");
        assertNothingArrives(memberListener);
    }

    @Test
    void failedWrites_publishNothing() throws Exception {
        TestUser owner = api.newUser();
        TestUser viewer = api.newUser();
        String ws = api.workspace(owner, "Failing Writes");
        api.join(ws, owner, viewer, WorkspaceRole.VIEWER);
        String project = api.project(owner, ws, "FAIL");
        Listener ownerListener = connect(owner);

        api.perform(post(TestApi.issuesPath(ws, project)), viewer, "{\"title\":\"Not allowed\"}")
                .andExpect(status().isForbidden());
        assertNothingArrives(ownerListener);

        // sanity check: a successful write does arrive, so the silence above means something
        api.issue(owner, ws, project, "Allowed");
        assertThat(receive(ownerListener, 1).get(0)).contains("\"type\":\"ISSUE_CREATED\"");
    }
        @Test
    void assignedPerson_getsALiveNotificationSignal_bystandersDoNot() throws Exception {
        TestUser owner = api.newUser();
        TestUser assignee = api.newUser();
        TestUser bystander = api.newUser();
        String ws = api.workspace(owner, "Live Notifications");
        api.join(ws, owner, assignee, WorkspaceRole.MEMBER);
        api.join(ws, owner, bystander, WorkspaceRole.MEMBER);
        String project = api.project(owner, ws, "LN");
        long number = api.issue(owner, ws, project, "Assign me");
        Listener assigneeListener = connect(assignee);
        Listener bystanderListener = connect(bystander);

        api.perform(put(TestApi.issuesPath(ws, project) + "/" + number + "/assignee"), owner,
                "{\"assigneeId\":\"" + api.userId(assignee) + "\"}").andExpect(status().isOk());

        List<String> assigneeEvents = receive(assigneeListener, 2);
        assertThat(assigneeEvents).anyMatch(e -> e.contains("\"type\":\"ISSUE_ASSIGNED\""));
        assertThat(assigneeEvents).anyMatch(e -> e.contains("\"type\":\"NOTIFICATION_CREATED\""));

        // the bystander hears that the issue changed (the 6.1 signal), but gets no notification signal
        assertThat(receive(bystanderListener, 1).get(0)).contains("\"type\":\"ISSUE_ASSIGNED\"");
        assertNothingArrives(bystanderListener);
    }

    // ---------- what clients may not do ----------

    @Test
    void clients_cannotInjectMessagesIntoAnotherUsersQueue() throws Exception {
        TestUser victim = api.newUser();
        TestUser attacker = api.newUser();
        Listener victimListener = connect(victim);
        Listener attackerListener = connect(attacker);

        String fake = "{\"type\":\"ISSUE_CREATED\",\"workspaceId\":\"" + UUID.randomUUID() + "\"}";
        attackerListener.session().send("/user/" + api.userId(victim) + "/queue/events", fake);

        assertNothingArrives(victimListener);
        awaitClosed(attackerListener.session());
    }

    @Test
    void clients_canSubscribeOnlyToTheirOwnQueue() throws Exception {
        TestUser user = api.newUser();
        StompSession session = open(user.accessToken()).get(5, TimeUnit.SECONDS);
        sessions.add(session);

        session.subscribe("/queue/events", collecting(new LinkedBlockingQueue<>())); // not the /user queue

        awaitClosed(session);
    }

    // ---------- helpers ----------
        /**
     * The server labels events "application/json", but the stock StringMessageConverter accepts only
     * "text/plain" and silently drops such frames. This converter hands the JSON text over untouched.
     */
    private static MessageConverter jsonAsText() {
        return new MessageConverter() {
            @Override
            public Object fromMessage(Message<?> message, Class<?> targetClass) {
                Object payload = message.getPayload();
                return payload instanceof byte[] bytes ? new String(bytes, StandardCharsets.UTF_8) : payload;
            }

            @Override
            public Message<?> toMessage(Object payload, MessageHeaders headers) {
                if (payload instanceof String text) {
                    return MessageBuilder.createMessage(text.getBytes(StandardCharsets.UTF_8), headers);
                }
                return null;
            }
        };
    }

    private CompletableFuture<StompSession> open(String accessToken) {
        StompHeaders connectHeaders = new StompHeaders();
        if (accessToken != null) {
            connectHeaders.add("Authorization", "Bearer " + accessToken);
        }
        return stompClient.connectAsync("ws://localhost:" + port + "/ws", new WebSocketHttpHeaders(),
                connectHeaders, new StompSessionHandlerAdapter() {
                });
    }

    private Listener connect(TestUser user) throws Exception {
        StompSession session = open(user.accessToken()).get(5, TimeUnit.SECONDS);
        sessions.add(session);
        BlockingQueue<String> inbox = new LinkedBlockingQueue<>();
        session.subscribe("/user/queue/events", collecting(inbox));
        awaitSubscribed(api.userId(user));
        return new Listener(session, inbox);
    }

    private static StompFrameHandler collecting(BlockingQueue<String> inbox) {
        return new StompFrameHandler() {
            @Override
            public Type getPayloadType(StompHeaders headers) {
                return String.class;
            }

            @Override
            public void handleFrame(StompHeaders headers, Object payload) {
                inbox.add(String.valueOf(payload));
            }
        };
    }

    private void awaitSubscribed(String userId) throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (System.nanoTime() < deadline) {
            SimpUser user = userRegistry.getUser(userId);
            if (user != null && user.getSessions().stream().anyMatch(s -> !s.getSubscriptions().isEmpty())) {
                Thread.sleep(200); // let the broker finish registering the subscription
                return;
            }
            Thread.sleep(50);
        }
        fail("The subscription was not registered in time");
    }

    private List<String> receive(Listener listener, int count) throws InterruptedException {
        List<String> received = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            String message = listener.inbox().poll(5, TimeUnit.SECONDS);
            if (message == null) {
                fail("Expected " + count + " events but received " + received.size() + ": " + received);
            }
            received.add(message);
        }
        return received;
    }

    private void assertNothingArrives(Listener listener) throws InterruptedException {
        assertThat(listener.inbox().poll(1500, TimeUnit.MILLISECONDS)).isNull();
    }

    private void awaitClosed(StompSession session) throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (session.isConnected() && System.nanoTime() < deadline) {
            Thread.sleep(50);
        }
        assertThat(session.isConnected()).as("the server should close the connection").isFalse();
    }
}