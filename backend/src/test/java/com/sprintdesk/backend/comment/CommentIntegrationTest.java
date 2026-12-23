package com.sprintdesk.backend.comment;

import static com.sprintdesk.backend.support.TestUsers.field;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import com.sprintdesk.backend.BackendApplication;
import com.sprintdesk.backend.support.TestApi;
import com.sprintdesk.backend.support.TestUsers.TestUser;
import com.sprintdesk.backend.workspace.WorkspaceRole;

@SpringBootTest(classes = BackendApplication.class)
@ActiveProfiles("test")
class CommentIntegrationTest {

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    private TestApi api;

    @BeforeEach
    void setUp() {
        api = new TestApi(MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build());
    }

    @Test
    void addAndList_returnsCommentsOldestFirst_withAuthors() throws Exception {
        TestUser owner = api.newUser();
        TestUser viewer = api.newUser();
        String ws = api.workspace(owner, "Comments One");
        api.join(ws, owner, viewer, WorkspaceRole.VIEWER);
        String project = api.project(owner, ws, "CMT");
        String path = comments(ws, project, api.issue(owner, ws, project, "Discuss me"));

        api.perform(post(path), owner, "{\"body\":\"  First comment  \"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.body").value("First comment"))
                .andExpect(jsonPath("$.author.email").value(owner.email()))
                .andExpect(jsonPath("$.edited").value(false));
        api.perform(post(path), owner, "{\"body\":\"Second comment\"}")
                .andExpect(status().isCreated());

        api.perform(get(path), viewer, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].body").value("First comment"))
                .andExpect(jsonPath("$.content[1].body").value("Second comment"));
    }

    @Test
    void add_requiresMemberRole() throws Exception {
        TestUser owner = api.newUser();
        TestUser member = api.newUser();
        TestUser viewer = api.newUser();
        TestUser outsider = api.newUser();
        String ws = api.workspace(owner, "Add Rules");
        api.join(ws, owner, member, WorkspaceRole.MEMBER);
        api.join(ws, owner, viewer, WorkspaceRole.VIEWER);
        String project = api.project(owner, ws, "ADD");
        String path = comments(ws, project, api.issue(owner, ws, project, "Rules"));

        assertThat(api.statusOf(post(path), member, "{\"body\":\"ok\"}")).isEqualTo(201);
        assertThat(api.statusOf(post(path), viewer, "{\"body\":\"nope\"}")).isEqualTo(403);
        assertThat(api.statusOf(post(path), outsider, "{\"body\":\"nope\"}")).isEqualTo(404);

        assertThat(api.statusOf(get(path), viewer, null)).isEqualTo(200);
        assertThat(api.statusOf(get(path), outsider, null)).isEqualTo(404);
    }

    @Test
    void add_rejectsInvalidInput() throws Exception {
        TestUser owner = api.newUser();
        String ws = api.workspace(owner, "Comment Validation");
        String project = api.project(owner, ws, "VAL");
        String path = comments(ws, project, api.issue(owner, ws, project, "Validate"));

        api.perform(post(path), owner, "{\"body\":\"   \"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.body").exists());
        assertThat(api.statusOf(post(path), owner, "{\"body\":\"" + "x".repeat(5001) + "\"}")).isEqualTo(400);
        assertThat(api.statusOf(post(path), owner, "{}")).isEqualTo(400);
        assertThat(api.statusOf(put(path + "/not-a-uuid"), owner, "{\"body\":\"x\"}")).isEqualTo(400);

        // an issue number that does not exist
        assertThat(api.statusOf(post(comments(ws, project, 999)), owner, "{\"body\":\"x\"}")).isEqualTo(404);
    }

    @Test
    void edit_isAuthorOnly() throws Exception {
        TestUser owner = api.newUser();
        TestUser admin = api.newUser();
        TestUser member = api.newUser();
        String ws = api.workspace(owner, "Edit Rules");
        api.join(ws, owner, admin, WorkspaceRole.ADMIN);
        api.join(ws, owner, member, WorkspaceRole.MEMBER);
        String project = api.project(owner, ws, "EDT");
        String path = comments(ws, project, api.issue(owner, ws, project, "Editing"));

        String commentPath = path + "/" + addComment(member, path, "Original");

        api.perform(put(commentPath), member, "{\"body\":\"Edited\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.body").value("Edited"))
                .andExpect(jsonPath("$.edited").value(true));

        // even admins and the owner cannot rewrite what somebody else said
        assertThat(api.statusOf(put(commentPath), admin, "{\"body\":\"Hijack\"}")).isEqualTo(403);
        assertThat(api.statusOf(put(commentPath), owner, "{\"body\":\"Hijack\"}")).isEqualTo(403);

        api.perform(get(path), owner, null)
                .andExpect(jsonPath("$.content[0].body").value("Edited"))
                .andExpect(jsonPath("$.content[0].edited").value(true));
    }

    @Test
    void delete_isAllowedForTheAuthorAndForAdmins() throws Exception {
        TestUser owner = api.newUser();
        TestUser admin = api.newUser();
        TestUser member1 = api.newUser();
        TestUser member2 = api.newUser();
        TestUser viewer = api.newUser();
        String ws = api.workspace(owner, "Delete Rules");
        api.join(ws, owner, admin, WorkspaceRole.ADMIN);
        api.join(ws, owner, member1, WorkspaceRole.MEMBER);
        api.join(ws, owner, member2, WorkspaceRole.MEMBER);
        api.join(ws, owner, viewer, WorkspaceRole.VIEWER);
        String project = api.project(owner, ws, "DLT");
        String path = comments(ws, project, api.issue(owner, ws, project, "Deleting"));

        String first = addComment(member1, path, "By member one");
        String second = addComment(member2, path, "By member two");
        addComment(member1, path, "Third");

        assertThat(api.statusOf(delete(path + "/" + first), member2, null)).isEqualTo(403);
        assertThat(api.statusOf(delete(path + "/" + first), viewer, null)).isEqualTo(403);
        assertThat(api.statusOf(delete(path + "/" + first), member1, null)).isEqualTo(204);   // the author
        assertThat(api.statusOf(delete(path + "/" + second), admin, null)).isEqualTo(204);    // moderation
        assertThat(api.statusOf(delete(path + "/" + first), member1, null)).isEqualTo(404);

        api.perform(get(path), owner, null)
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].body").value("Third"));
    }

    @Test
    void comments_areTenantAndIssueScoped() throws Exception {
        TestUser owner1 = api.newUser();
        TestUser owner2 = api.newUser();
        String ws1 = api.workspace(owner1, "Tenant One");
        String ws2 = api.workspace(owner2, "Tenant Two");
        String project1 = api.project(owner1, ws1, "SEC");
        long issue1 = api.issue(owner1, ws1, project1, "First");
        long issue2 = api.issue(owner1, ws1, project1, "Second");
        String commentId = addComment(owner1, comments(ws1, project1, issue1), "Secret");

        // another tenant, through the right workspace path and through its own
        for (String base : new String[] {comments(ws1, project1, issue1), comments(ws2, project1, issue1)}) {
            assertThat(api.statusOf(get(base), owner2, null)).isEqualTo(404);
            assertThat(api.statusOf(post(base), owner2, "{\"body\":\"Injected\"}")).isEqualTo(404);
            assertThat(api.statusOf(put(base + "/" + commentId), owner2, "{\"body\":\"Hacked\"}")).isEqualTo(404);
            assertThat(api.statusOf(delete(base + "/" + commentId), owner2, null)).isEqualTo(404);
        }

        // inside the same project, a comment is reachable only through its own issue
        String wrongIssue = comments(ws1, project1, issue2) + "/" + commentId;
        assertThat(api.statusOf(put(wrongIssue), owner1, "{\"body\":\"Moved\"}")).isEqualTo(404);
        assertThat(api.statusOf(delete(wrongIssue), owner1, null)).isEqualTo(404);

        api.perform(get(comments(ws1, project1, issue1)), owner1, null)
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].body").value("Secret"));
        api.perform(get(comments(ws1, project1, issue2)), owner1, null)
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void archivedProject_makesCommentsReadOnly() throws Exception {
        TestUser owner = api.newUser();
        String ws = api.workspace(owner, "Archived Comments");
        String project = api.project(owner, ws, "ARC");
        String path = comments(ws, project, api.issue(owner, ws, project, "Existing"));
        String commentPath = path + "/" + addComment(owner, path, "Before archiving");
        String projectPath = "/api/workspaces/" + ws + "/projects/" + project;

        assertThat(api.statusOf(post(projectPath + "/archive"), owner, null)).isEqualTo(200);

        assertThat(api.statusOf(post(path), owner, "{\"body\":\"Blocked\"}")).isEqualTo(409);
        assertThat(api.statusOf(put(commentPath), owner, "{\"body\":\"Blocked\"}")).isEqualTo(409);
        assertThat(api.statusOf(delete(commentPath), owner, null)).isEqualTo(409);
        api.perform(get(path), owner, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1));

        assertThat(api.statusOf(post(projectPath + "/unarchive"), owner, null)).isEqualTo(200);
        assertThat(api.statusOf(post(path), owner, "{\"body\":\"Allowed again\"}")).isEqualTo(201);
    }

    @Test
    void deletingAnIssue_removesItsComments() throws Exception {
        TestUser owner = api.newUser();
        String ws = api.workspace(owner, "Cascade");
        String project = api.project(owner, ws, "CAS");
        long number = api.issue(owner, ws, project, "Short lived");
        String path = comments(ws, project, number);
        addComment(owner, path, "One");
        addComment(owner, path, "Two");

        UUID issueId = UUID.fromString(api.issueId(owner, ws, project, number));
        String sql = "select count(*) from comments where issue_id = ?";
        assertThat(jdbcTemplate.queryForObject(sql, Integer.class, issueId)).isEqualTo(2);

        assertThat(api.statusOf(delete(TestApi.issuesPath(ws, project) + "/" + number), owner, null)).isEqualTo(204);

        assertThat(jdbcTemplate.queryForObject(sql, Integer.class, issueId)).isZero();
    }

    @Test
    void list_paginates_andRejectsBadParameters() throws Exception {
        TestUser owner = api.newUser();
        String ws = api.workspace(owner, "Comment Paging");
        String project = api.project(owner, ws, "PAG");
        String path = comments(ws, project, api.issue(owner, ws, project, "Many comments"));
        addComment(owner, path, "One");
        addComment(owner, path, "Two");
        addComment(owner, path, "Three");

        api.perform(get(path).param("size", "2").param("page", "1"), owner, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].body").value("Three"))
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2));

        api.perform(get(path).param("size", "0"), owner, null).andExpect(status().isBadRequest());
        api.perform(get(path).param("size", "101"), owner, null).andExpect(status().isBadRequest());
        api.perform(get(path).param("page", "-1"), owner, null).andExpect(status().isBadRequest());
    }

    // ---------- helpers ----------

    private static String comments(String workspaceId, String projectId, long number) {
        return TestApi.issuesPath(workspaceId, projectId) + "/" + number + "/comments";
    }

    private String addComment(TestUser actor, String path, String body) throws Exception {
        MvcResult result = api.perform(post(path), actor, "{\"body\":\"" + body + "\"}")
                .andExpect(status().isCreated())
                .andReturn();
        return field(result.getResponse().getContentAsString(), "id");
    }
}