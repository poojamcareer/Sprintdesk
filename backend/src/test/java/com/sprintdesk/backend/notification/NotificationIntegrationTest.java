package com.sprintdesk.backend.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import com.sprintdesk.backend.BackendApplication;
import com.sprintdesk.backend.support.TestApi;
import com.sprintdesk.backend.support.TestUsers.TestUser;
import com.sprintdesk.backend.workspace.WorkspaceRole;

@SpringBootTest(classes = BackendApplication.class)
@ActiveProfiles("test")
class NotificationIntegrationTest {

    /** The owner reported issue #1; the assignee and the bystander are plain members. */
    private record Scene(TestUser owner, TestUser assignee, TestUser bystander, String ws, String project, long number) {
    }

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    private TestApi api;

    @BeforeEach
    void setUp() {
        api = new TestApi(MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build());
    }

    // ---------- assignment ----------

    @Test
    void assigningAnIssue_notifiesOnlyTheNewAssignee() throws Exception {
        Scene s = scene();

        assertThat(assign(s.owner(), s, s.number(), api.userId(s.assignee()))).isEqualTo(200);

        assertThat(count(s.assignee(), "ISSUE_ASSIGNED")).isEqualTo(1);
        assertThat(total(s.owner())).isZero(); // the person who did it
        assertThat(total(s.bystander())).isZero();

        api.perform(get("/api/notifications"), s.assignee(), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].type").value("ISSUE_ASSIGNED"))
                .andExpect(jsonPath("$.content[0].issueKey").value("NTF-1"))
                .andExpect(jsonPath("$.content[0].issueTitle").value("Fix the login page"))
                .andExpect(jsonPath("$.content[0].actor.email").value(s.owner().email()))
                .andExpect(jsonPath("$.content[0].read").value(false))
                .andExpect(jsonPath("$.content[0].workspaceId").value(s.ws()));
        api.perform(get("/api/notifications/unread-count"), s.assignee(), null)
                .andExpect(jsonPath("$.count").value(1));
    }

    @Test
    void creatingAnIssueWithAnAssignee_notifiesThem() throws Exception {
        Scene s = scene();
        String path = TestApi.issuesPath(s.ws(), s.project());

        String forAssignee = "{\"title\":\"Assigned at birth\",\"assigneeId\":\"" + api.userId(s.assignee()) + "\"}";
        assertThat(api.statusOf(post(path), s.owner(), forAssignee)).isEqualTo(201);
        assertThat(count(s.assignee(), "ISSUE_ASSIGNED")).isEqualTo(1);

        String forSelf = "{\"title\":\"Mine\",\"assigneeId\":\"" + api.userId(s.owner()) + "\"}";
        assertThat(api.statusOf(post(path), s.owner(), forSelf)).isEqualTo(201);
        assertThat(total(s.owner())).isZero();
    }

    @Test
    void selfAssignmentRepeatsAndUnassigning_notifyNobodyNew() throws Exception {
        Scene s = scene();

        assertThat(assign(s.owner(), s, s.number(), api.userId(s.owner()))).isEqualTo(200); // to yourself
        assertThat(total(s.owner())).isZero();

        assertThat(assign(s.owner(), s, s.number(), api.userId(s.assignee()))).isEqualTo(200);
        assertThat(assign(s.owner(), s, s.number(), api.userId(s.assignee()))).isEqualTo(200); // same person again
        assertThat(assign(s.owner(), s, s.number(), null)).isEqualTo(200); // unassign

        assertThat(count(s.assignee(), "ISSUE_ASSIGNED")).isEqualTo(1);
    }

    // ---------- comments ----------

    @Test
    void comments_notifyReporterAndAssignee_exceptTheAuthor() throws Exception {
        Scene s = scene();
        assertThat(assign(s.owner(), s, s.number(), api.userId(s.assignee()))).isEqualTo(200);

        assertThat(comment(s.bystander(), s, s.number(), "Looks good to me")).isEqualTo(201);
        assertThat(count(s.owner(), "COMMENT_ADDED")).isEqualTo(1); // the reporter
        assertThat(count(s.assignee(), "COMMENT_ADDED")).isEqualTo(1);
        assertThat(count(s.bystander(), "COMMENT_ADDED")).isZero(); // the author

        assertThat(comment(s.owner(), s, s.number(), "Thanks")).isEqualTo(201);
        assertThat(count(s.owner(), "COMMENT_ADDED")).isEqualTo(1); // still only the earlier one
        assertThat(count(s.assignee(), "COMMENT_ADDED")).isEqualTo(2);
        assertThat(count(s.bystander(), "COMMENT_ADDED")).isZero();
    }

    @Test
    void aReporterWhoIsAlsoTheAssignee_getsOneNotificationPerComment() throws Exception {
        Scene s = scene();
        long mine = api.issue(s.assignee(), s.ws(), s.project(), "Reported and assigned to me");
        assertThat(assign(s.assignee(), s, mine, api.userId(s.assignee()))).isEqualTo(200);

        assertThat(comment(s.owner(), s, mine, "Question for you")).isEqualTo(201);

        assertThat(count(s.assignee(), "COMMENT_ADDED")).isEqualTo(1);
    }

    // ---------- status ----------

    @Test
    void statusChanges_notifyParticipants_butNotNoOpMoves() throws Exception {
        Scene s = scene();
        assertThat(assign(s.owner(), s, s.number(), api.userId(s.assignee()))).isEqualTo(200);

        assertThat(move(s.assignee(), s, s.number(), "IN_PROGRESS")).isEqualTo(200);
        assertThat(count(s.owner(), "STATUS_CHANGED")).isEqualTo(1); // the reporter
        assertThat(count(s.assignee(), "STATUS_CHANGED")).isZero(); // the person who moved it
        assertThat(count(s.bystander(), "STATUS_CHANGED")).isZero();

        String detail = jdbcTemplate.queryForObject(
                "select detail from notifications where recipient_id = ? and type = 'STATUS_CHANGED'",
                String.class, UUID.fromString(api.userId(s.owner())));
        assertThat(detail).isEqualTo("IN_PROGRESS");

        assertThat(move(s.assignee(), s, s.number(), "IN_PROGRESS")).isEqualTo(200); // already there
        assertThat(count(s.owner(), "STATUS_CHANGED")).isEqualTo(1);
    }

    // ---------- the inbox ----------

    @Test
    void inbox_marksNotificationsRead_andIsPrivate() throws Exception {
        Scene s = scene();
        assertThat(assign(s.owner(), s, s.number(), api.userId(s.assignee()))).isEqualTo(200);
        assertThat(comment(s.owner(), s, s.number(), "Ping")).isEqualTo(201);

        api.perform(get("/api/notifications/unread-count"), s.assignee(), null).andExpect(jsonPath("$.count").value(2));
        api.perform(get("/api/notifications").param("unreadOnly", "true"), s.assignee(), null)
                .andExpect(jsonPath("$.totalElements").value(2));

        UUID assignedId = idOf(s.assignee(), "ISSUE_ASSIGNED");
        String readUrl = "/api/notifications/" + assignedId + "/read";

        // somebody else cannot touch it, and cannot even tell that it exists
        assertThat(api.statusOf(post(readUrl), s.bystander(), null)).isEqualTo(404);
        api.perform(get("/api/notifications/unread-count"), s.assignee(), null).andExpect(jsonPath("$.count").value(2));

        // its owner can, and doing it twice is harmless
        assertThat(api.statusOf(post(readUrl), s.assignee(), null)).isEqualTo(204);
        assertThat(api.statusOf(post(readUrl), s.assignee(), null)).isEqualTo(204);
        api.perform(get("/api/notifications/unread-count"), s.assignee(), null).andExpect(jsonPath("$.count").value(1));
        api.perform(get("/api/notifications").param("unreadOnly", "true"), s.assignee(), null)
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].type").value("COMMENT_ADDED"));

        assertThat(api.statusOf(post("/api/notifications/read-all"), s.assignee(), null)).isEqualTo(204);
        api.perform(get("/api/notifications/unread-count"), s.assignee(), null).andExpect(jsonPath("$.count").value(0));
        api.perform(get("/api/notifications"), s.assignee(), null).andExpect(jsonPath("$.totalElements").value(2)); // history stays

        assertThat(api.statusOf(post("/api/notifications/" + UUID.randomUUID() + "/read"), s.assignee(), null))
                .isEqualTo(404);
    }

    @Test
    void inbox_hidesNotificationsOfWorkspacesYouLeft() throws Exception {
        Scene s = scene();
        assertThat(assign(s.owner(), s, s.number(), api.userId(s.assignee()))).isEqualTo(200);
        api.perform(get("/api/notifications/unread-count"), s.assignee(), null).andExpect(jsonPath("$.count").value(1));

        String removeUrl = "/api/workspaces/" + s.ws() + "/members/" + api.userId(s.assignee());
        assertThat(api.statusOf(delete(removeUrl), s.owner(), null)).isEqualTo(204);

        api.perform(get("/api/notifications"), s.assignee(), null).andExpect(jsonPath("$.totalElements").value(0));
        api.perform(get("/api/notifications/unread-count"), s.assignee(), null).andExpect(jsonPath("$.count").value(0));
        assertThat(total(s.assignee())).isEqualTo(1); // the row still exists; it is only hidden
    }

    @Test
    void deletingAnIssueOrAWorkspace_removesItsNotifications() throws Exception {
        Scene first = scene();
        assertThat(assign(first.owner(), first, first.number(), api.userId(first.assignee()))).isEqualTo(200);
        assertThat(total(first.assignee())).isEqualTo(1);
        assertThat(api.statusOf(delete(issuePath(first, first.number())), first.owner(), null)).isEqualTo(204);
        assertThat(total(first.assignee())).isZero();

        Scene second = scene();
        assertThat(assign(second.owner(), second, second.number(), api.userId(second.assignee()))).isEqualTo(200);
        assertThat(total(second.assignee())).isEqualTo(1);
        assertThat(api.statusOf(delete("/api/workspaces/" + second.ws()), second.owner(), null)).isEqualTo(204);
        assertThat(total(second.assignee())).isZero();
    }

    @Test
    void inbox_rejectsBadPaging() throws Exception {
        TestUser user = api.newUser();

        for (String[] bad : new String[][] {{"size", "0"}, {"size", "101"}, {"page", "-1"}, {"unreadOnly", "maybe"}}) {
            api.perform(get("/api/notifications").param(bad[0], bad[1]), user, null)
                    .andExpect(status().isBadRequest());
        }
        api.perform(get("/api/notifications"), user, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0))
                .andExpect(jsonPath("$.content.length()").value(0));
    }

    // ---------- helpers ----------

    private Scene scene() throws Exception {
        TestUser owner = api.newUser();
        TestUser assignee = api.newUser();
        TestUser bystander = api.newUser();
        String ws = api.workspace(owner, "Notify " + UUID.randomUUID().toString().substring(0, 6));
        api.join(ws, owner, assignee, WorkspaceRole.MEMBER);
        api.join(ws, owner, bystander, WorkspaceRole.MEMBER);
        String project = api.project(owner, ws, "NTF");
        long number = api.issue(owner, ws, project, "Fix the login page");
        return new Scene(owner, assignee, bystander, ws, project, number);
    }

    private static String issuePath(Scene s, long number) {
        return TestApi.issuesPath(s.ws(), s.project()) + "/" + number;
    }

    private int assign(TestUser actor, Scene s, long number, String assigneeId) throws Exception {
        String value = assigneeId == null ? "null" : "\"" + assigneeId + "\"";
        return api.statusOf(put(issuePath(s, number) + "/assignee"), actor, "{\"assigneeId\":" + value + "}");
    }

    private int comment(TestUser actor, Scene s, long number, String text) throws Exception {
        return api.statusOf(post(issuePath(s, number) + "/comments"), actor, "{\"body\":\"" + text + "\"}");
    }

    private int move(TestUser actor, Scene s, long number, String status) throws Exception {
        return api.statusOf(patch(issuePath(s, number) + "/status"), actor, "{\"status\":\"" + status + "\"}");
    }

    private int count(TestUser user, String type) throws Exception {
        Integer count = jdbcTemplate.queryForObject(
                "select count(*) from notifications where recipient_id = ? and type = ?",
                Integer.class, UUID.fromString(api.userId(user)), type);
        return count == null ? 0 : count;
    }

    private int total(TestUser user) throws Exception {
        Integer count = jdbcTemplate.queryForObject(
                "select count(*) from notifications where recipient_id = ?",
                Integer.class, UUID.fromString(api.userId(user)));
        return count == null ? 0 : count;
    }

    private UUID idOf(TestUser user, String type) throws Exception {
        return jdbcTemplate.queryForObject(
                "select id from notifications where recipient_id = ? and type = ?",
                UUID.class, UUID.fromString(api.userId(user)), type);
    }
}