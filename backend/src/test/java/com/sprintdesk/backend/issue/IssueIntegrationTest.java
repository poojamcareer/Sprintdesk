package com.sprintdesk.backend.issue;

import static com.sprintdesk.backend.support.TestUsers.field;
import static com.sprintdesk.backend.support.TestUsers.registerAndLogin;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.IntStream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import com.sprintdesk.backend.BackendApplication;
import com.sprintdesk.backend.support.TestUsers.TestUser;
import com.sprintdesk.backend.user.UserRepository;
import com.sprintdesk.backend.workspace.Workspace;
import com.sprintdesk.backend.workspace.WorkspaceMember;
import com.sprintdesk.backend.workspace.WorkspaceMemberRepository;
import com.sprintdesk.backend.workspace.WorkspaceRepository;
import com.sprintdesk.backend.workspace.WorkspaceRole;

@SpringBootTest(classes = BackendApplication.class)
@ActiveProfiles("test")
class IssueIntegrationTest {

    private static final Pattern NUMBER = Pattern.compile("\"number\":(\\d+)");
    private static final String UPDATE_JSON = "{\"title\":\"X\",\"type\":\"TASK\",\"priority\":\"LOW\"}";

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private WorkspaceRepository workspaceRepository;
    @Autowired
    private WorkspaceMemberRepository memberRepository;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    // ---------- create ----------

    @Test
    void create_assignsSequentialKeys_andAppliesDefaults() throws Exception {
        TestUser owner = registerAndLogin(mockMvc);
        String ws = createWorkspace(owner, "Issues One");
        String project = createProject(owner, ws, "DEV", "Development");

        mockMvc.perform(post(issues(ws, project))
                        .header(AUTHORIZATION, bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"  First issue  \",\"description\":\"Details\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.key").value("DEV-1"))
                .andExpect(jsonPath("$.number").value(1))
                .andExpect(jsonPath("$.title").value("First issue"))
                .andExpect(jsonPath("$.description").value("Details"))
                .andExpect(jsonPath("$.type").value("TASK"))
                .andExpect(jsonPath("$.priority").value("MEDIUM"))
                .andExpect(jsonPath("$.status").value("BACKLOG"))
                .andExpect(jsonPath("$.reporter.email").value(owner.email()))
                .andExpect(jsonPath("$.assignee").doesNotExist())
                .andExpect(jsonPath("$.projectId").value(project));

        mockMvc.perform(post(issues(ws, project))
                        .header(AUTHORIZATION, bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Second\",\"type\":\"BUG\",\"priority\":\"CRITICAL\","
                                + "\"status\":\"TODO\",\"dueDate\":\"2027-03-01\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.key").value("DEV-2"))
                .andExpect(jsonPath("$.type").value("BUG"))
                .andExpect(jsonPath("$.priority").value("CRITICAL"))
                .andExpect(jsonPath("$.status").value("TODO"))
                .andExpect(jsonPath("$.dueDate").value("2027-03-01"));
    }

    @Test
    void create_requiresMemberRole() throws Exception {
        TestUser owner = registerAndLogin(mockMvc);
        TestUser member = registerAndLogin(mockMvc);
        TestUser viewer = registerAndLogin(mockMvc);
        TestUser outsider = registerAndLogin(mockMvc);
        String ws = createWorkspace(owner, "Create Rules");
        String project = createProject(owner, ws, "DEV", "Development");
        addMember(ws, member, WorkspaceRole.MEMBER);
        addMember(ws, viewer, WorkspaceRole.VIEWER);

        assertThat(createStatus(owner, ws, project, "By owner")).isEqualTo(201);
        assertThat(createStatus(member, ws, project, "By member")).isEqualTo(201);
        assertThat(createStatus(viewer, ws, project, "By viewer")).isEqualTo(403);
        assertThat(createStatus(outsider, ws, project, "By outsider")).isEqualTo(404);
    }

    @Test
    void create_withInvalidInput_returns400() throws Exception {
        TestUser owner = registerAndLogin(mockMvc);
        String ws = createWorkspace(owner, "Validation");
        String project = createProject(owner, ws, "VAL", "Validation");

        mockMvc.perform(post(issues(ws, project))
                        .header(AUTHORIZATION, bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"   \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.title").exists());

        assertThat(call(post(issues(ws, project)), owner,
                "{\"title\":\"" + "x".repeat(201) + "\"}")).isEqualTo(400);
        assertThat(call(post(issues(ws, project)), owner,
                "{\"title\":\"T\",\"type\":\"HUGE\"}")).isEqualTo(400);
        assertThat(call(post(issues(ws, project)), owner,
                "{\"title\":\"T\",\"dueDate\":\"tomorrow\"}")).isEqualTo(400);
    }

    // ---------- assignee ----------

    @Test
    void assignee_mustBelongToTheSameWorkspace() throws Exception {
        TestUser ownerA = registerAndLogin(mockMvc);
        TestUser memberA = registerAndLogin(mockMvc);
        TestUser ownerB = registerAndLogin(mockMvc);
        String wsA = createWorkspace(ownerA, "Company A");
        createWorkspace(ownerB, "Company B");
        addMember(wsA, memberA, WorkspaceRole.MEMBER);
        String projectA = createProject(ownerA, wsA, "ASG", "Assignments");
        String memberId = userId(memberA);

        // a colleague can be assigned at creation
        mockMvc.perform(post(issues(wsA, projectA))
                        .header(AUTHORIZATION, bearer(ownerA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(issueJson("Assigned", null, null, null, memberId, null)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.assignee.email").value(memberA.email()));

        // a user from another tenant, or one that does not exist, gets the same answer
        String foreign = issueJson("Foreign", null, null, null, userId(ownerB), null);
        String ghost = issueJson("Ghost", null, null, null, UUID.randomUUID().toString(), null);
        for (String body : new String[] {foreign, ghost}) {
            mockMvc.perform(post(issues(wsA, projectA))
                            .header(AUTHORIZATION, bearer(ownerA))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.message").value("Assignee must be a member of this workspace"));
        }

        // the assign endpoint applies the same rule, and null clears the assignee
        String base = issues(wsA, projectA) + "/1";
        assertThat(call(put(base + "/assignee"), ownerA, "{\"assigneeId\":\"" + userId(ownerB) + "\"}")).isEqualTo(400);
        assertThat(call(put(base + "/assignee"), ownerA, "{\"assigneeId\":\"" + userId(ownerA) + "\"}")).isEqualTo(200);

        mockMvc.perform(put(base + "/assignee")
                        .header(AUTHORIZATION, bearer(ownerA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"assigneeId\":null}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignee").doesNotExist());
    }

    // ---------- tenant isolation ----------

    @Test
    void issues_areTenantScoped() throws Exception {
        TestUser owner1 = registerAndLogin(mockMvc);
        TestUser owner2 = registerAndLogin(mockMvc);
        String ws1 = createWorkspace(owner1, "Tenant One");
        String ws2 = createWorkspace(owner2, "Tenant Two");
        String project1 = createProject(owner1, ws1, "SEC", "Secret");
        createIssue(owner1, ws1, project1, issueJson("Secret issue", null, null, null, null, null));

        String inOwnWorkspace = issues(ws2, project1);   // owner2's workspace, owner1's project id
        String inOtherWorkspace = issues(ws1, project1); // owner1's workspace

        for (String base : new String[] {inOwnWorkspace, inOtherWorkspace}) {
            assertThat(call(get(base + "/1"), owner2, null)).isEqualTo(404);
            assertThat(call(get(base), owner2, null)).isEqualTo(404);
            assertThat(call(post(base), owner2, "{\"title\":\"Injected\"}")).isEqualTo(404);
            assertThat(call(put(base + "/1"), owner2, UPDATE_JSON)).isEqualTo(404);
            assertThat(call(patch(base + "/1/status"), owner2, "{\"status\":\"DONE\"}")).isEqualTo(404);
            assertThat(call(put(base + "/1/assignee"), owner2, "{\"assigneeId\":null}")).isEqualTo(404);
            assertThat(call(delete(base + "/1"), owner2, null)).isEqualTo(404);
        }

        mockMvc.perform(get(inOtherWorkspace + "/1").header(AUTHORIZATION, bearer(owner1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Secret issue"))
                .andExpect(jsonPath("$.status").value("BACKLOG"));
        mockMvc.perform(get(inOtherWorkspace).header(AUTHORIZATION, bearer(owner1)))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    // ---------- update, status ----------

    @Test
    void update_changesFields() throws Exception {
        TestUser owner = registerAndLogin(mockMvc);
        String ws = createWorkspace(owner, "Updates");
        String project = createProject(owner, ws, "UPD", "Updates");
        createIssue(owner, ws, project, issueJson("Original", null, null, null, null, null));
        String path = issues(ws, project) + "/1";

        mockMvc.perform(put(path)
                        .header(AUTHORIZATION, bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Changed\",\"description\":\"New description\","
                                + "\"type\":\"STORY\",\"priority\":\"HIGH\",\"dueDate\":\"2027-05-05\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Changed"));

        mockMvc.perform(get(path).header(AUTHORIZATION, bearer(owner)))
                .andExpect(jsonPath("$.title").value("Changed"))
                .andExpect(jsonPath("$.description").value("New description"))
                .andExpect(jsonPath("$.type").value("STORY"))
                .andExpect(jsonPath("$.priority").value("HIGH"))
                .andExpect(jsonPath("$.dueDate").value("2027-05-05"))
                .andExpect(jsonPath("$.status").value("BACKLOG"))
                .andExpect(jsonPath("$.key").value("UPD-1"));

        mockMvc.perform(put(path)
                        .header(AUTHORIZATION, bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\" \",\"priority\":\"HIGH\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.title").exists())
                .andExpect(jsonPath("$.fieldErrors.type").exists());

        // null clears the optional fields
        mockMvc.perform(put(path)
                        .header(AUTHORIZATION, bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Changed\",\"type\":\"STORY\",\"priority\":\"HIGH\","
                                + "\"description\":null,\"dueDate\":null}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.description").doesNotExist())
                .andExpect(jsonPath("$.dueDate").doesNotExist());
    }

    @Test
    void changeStatus_persists_andWritesRequireMemberRole() throws Exception {
        TestUser owner = registerAndLogin(mockMvc);
        TestUser member = registerAndLogin(mockMvc);
        TestUser viewer = registerAndLogin(mockMvc);
        String ws = createWorkspace(owner, "Status Rules");
        String project = createProject(owner, ws, "STA", "Status");
        addMember(ws, member, WorkspaceRole.MEMBER);
        addMember(ws, viewer, WorkspaceRole.VIEWER);
        createIssue(owner, ws, project, issueJson("Move me", null, null, null, null, null));
        String path = issues(ws, project) + "/1";

        mockMvc.perform(patch(path + "/status")
                        .header(AUTHORIZATION, bearer(member))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"IN_PROGRESS\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));

        // any status can move to any other, as on a Kanban board
        assertThat(call(patch(path + "/status"), member, "{\"status\":\"BACKLOG\"}")).isEqualTo(200);
        assertThat(call(patch(path + "/status"), member, "{\"status\":\"DONE\"}")).isEqualTo(200);
        mockMvc.perform(get(path).header(AUTHORIZATION, bearer(viewer)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DONE"));

        // viewers can read, but not write
        assertThat(call(patch(path + "/status"), viewer, "{\"status\":\"TODO\"}")).isEqualTo(403);
        assertThat(call(put(path + "/assignee"), viewer, "{\"assigneeId\":null}")).isEqualTo(403);
        assertThat(call(put(path), viewer, UPDATE_JSON)).isEqualTo(403);

        assertThat(call(patch(path + "/status"), member, "{\"status\":\"NOPE\"}")).isEqualTo(400);
        mockMvc.perform(patch(path + "/status")
                        .header(AUTHORIZATION, bearer(member))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.status").exists());
    }

    // ---------- archived project, delete, numbering ----------

    @Test
    void archivedProject_makesIssuesReadOnly() throws Exception {
        TestUser owner = registerAndLogin(mockMvc);
        String ws = createWorkspace(owner, "Archived");
        String project = createProject(owner, ws, "ARC", "Archive");
        createIssue(owner, ws, project, issueJson("Existing", null, null, null, null, null));
        String projectPath = "/api/workspaces/" + ws + "/projects/" + project;
        String base = issues(ws, project);

        assertThat(call(post(projectPath + "/archive"), owner, null)).isEqualTo(200);

        assertThat(createStatus(owner, ws, project, "Blocked")).isEqualTo(409);
        assertThat(call(put(base + "/1"), owner, UPDATE_JSON)).isEqualTo(409);
        assertThat(call(patch(base + "/1/status"), owner, "{\"status\":\"DONE\"}")).isEqualTo(409);
        assertThat(call(put(base + "/1/assignee"), owner, "{\"assigneeId\":null}")).isEqualTo(409);
        assertThat(call(delete(base + "/1"), owner, null)).isEqualTo(409);

        assertThat(call(get(base + "/1"), owner, null)).isEqualTo(200);
        mockMvc.perform(get(base).header(AUTHORIZATION, bearer(owner)))
                .andExpect(jsonPath("$.totalElements").value(1));

        assertThat(call(post(projectPath + "/unarchive"), owner, null)).isEqualTo(200);
        assertThat(createStatus(owner, ws, project, "Allowed again")).isEqualTo(201);
    }

    @Test
    void delete_requiresAdmin_andNumbersAreNeverReused() throws Exception {
        TestUser owner = registerAndLogin(mockMvc);
        TestUser admin = registerAndLogin(mockMvc);
        TestUser member = registerAndLogin(mockMvc);
        String ws = createWorkspace(owner, "Deleting");
        String project = createProject(owner, ws, "DEL", "Delete");
        addMember(ws, admin, WorkspaceRole.ADMIN);
        addMember(ws, member, WorkspaceRole.MEMBER);
        createIssue(owner, ws, project, issueJson("One", null, null, null, null, null));
        createIssue(owner, ws, project, issueJson("Two", null, null, null, null, null));
        String base = issues(ws, project);

        assertThat(call(delete(base + "/2"), member, null)).isEqualTo(403);
        assertThat(call(delete(base + "/2"), admin, null)).isEqualTo(204);
        assertThat(call(get(base + "/2"), owner, null)).isEqualTo(404);
        assertThat(call(delete(base + "/2"), owner, null)).isEqualTo(404);

        // the freed number is not handed out again
        mockMvc.perform(post(base)
                        .header(AUTHORIZATION, bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Three\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.key").value("DEL-3"));
    }

    @Test
    void numbering_isPerProject() throws Exception {
        TestUser owner = registerAndLogin(mockMvc);
        String ws = createWorkspace(owner, "Two Projects");
        String dev = createProject(owner, ws, "DEV", "Development");
        String web = createProject(owner, ws, "WEB", "Website");

        assertThat(createIssue(owner, ws, dev, issueJson("Dev one", null, null, null, null, null))).isEqualTo(1);
        assertThat(createIssue(owner, ws, web, issueJson("Web one", null, null, null, null, null))).isEqualTo(1);
        assertThat(createIssue(owner, ws, dev, issueJson("Dev two", null, null, null, null, null))).isEqualTo(2);

        mockMvc.perform(get(issues(ws, web) + "/1").header(AUTHORIZATION, bearer(owner)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.key").value("WEB-1"));
        assertThat(call(get(issues(ws, web) + "/2"), owner, null)).isEqualTo(404);
    }

    // ---------- listing ----------

    @Test
    void list_filtersAndSearches() throws Exception {
        Fixture fx = seedListFixture();

        list(fx).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(5))
                .andExpect(jsonPath("$.content[0].key").value("LST-5"));   // newest first by default
        list(fx, "status", "IN_PROGRESS").andExpect(jsonPath("$.totalElements").value(2));
        list(fx, "priority", "LOW").andExpect(jsonPath("$.totalElements").value(2));
        list(fx, "type", "BUG").andExpect(jsonPath("$.totalElements").value(2));
        list(fx, "assigneeId", fx.memberId()).andExpect(jsonPath("$.totalElements").value(2));
        list(fx, "unassigned", "true").andExpect(jsonPath("$.totalElements").value(3));
        list(fx, "status", "IN_PROGRESS", "type", "BUG")
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].key").value("LST-4"));
        list(fx, "status", "DONE", "q", "docs").andExpect(jsonPath("$.totalElements").value(1));

        // text search is case-insensitive
        list(fx, "q", "AUTH")
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].key").value("LST-3"));
        // a literal % matches only the issue that contains one, not everything
        list(fx, "q", "%")
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].key").value("LST-4"));
        list(fx, "q", "no such text")
                .andExpect(jsonPath("$.totalElements").value(0))
                .andExpect(jsonPath("$.content.length()").value(0));
    }

    @Test
    void list_sortsAndPaginates() throws Exception {
        Fixture fx = seedListFixture();

        list(fx, "size", "2", "page", "1", "sort", "number", "direction", "asc")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.content[0].key").value("LST-3"))
                .andExpect(jsonPath("$.content[1].key").value("LST-4"))
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.totalElements").value(5))
                .andExpect(jsonPath("$.totalPages").value(3));

        list(fx, "size", "2", "page", "2", "sort", "number", "direction", "asc")
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].key").value("LST-5"));
        list(fx, "size", "2", "page", "9")
                .andExpect(jsonPath("$.content.length()").value(0))
                .andExpect(jsonPath("$.totalElements").value(5));

        // issues without a due date come last, in either direction
        list(fx, "sort", "dueDate", "direction", "asc")
                .andExpect(jsonPath("$.content[0].key").value("LST-3"))
                .andExpect(jsonPath("$.content[1].key").value("LST-1"))
                .andExpect(jsonPath("$.content[2].key").value("LST-4"))
                .andExpect(jsonPath("$.content[3].key").value("LST-2"))
                .andExpect(jsonPath("$.content[4].key").value("LST-5"));
        list(fx, "sort", "dueDate", "direction", "desc")
                .andExpect(jsonPath("$.content[0].key").value("LST-4"))
                .andExpect(jsonPath("$.content[1].key").value("LST-1"))
                .andExpect(jsonPath("$.content[2].key").value("LST-3"))
                .andExpect(jsonPath("$.content[3].key").value("LST-5"))
                .andExpect(jsonPath("$.content[4].key").value("LST-2"));

        list(fx, "sort", "createdAt", "direction", "asc")
                .andExpect(jsonPath("$.content[0].key").value("LST-1"))
                .andExpect(jsonPath("$.content[4].key").value("LST-5"));
    }

    @Test
    void list_rejectsInvalidParameters() throws Exception {
        Fixture fx = seedListFixture();

        list(fx, "sort", "title").andExpect(status().isBadRequest());
        list(fx, "direction", "sideways").andExpect(status().isBadRequest());
        list(fx, "size", "0").andExpect(status().isBadRequest());
        list(fx, "size", "101").andExpect(status().isBadRequest());
        list(fx, "page", "-1").andExpect(status().isBadRequest());
        list(fx, "status", "NOPE").andExpect(status().isBadRequest());
        list(fx, "assigneeId", "not-a-uuid").andExpect(status().isBadRequest());
        list(fx, "assigneeId", fx.memberId(), "unassigned", "true").andExpect(status().isBadRequest());

        // a non-numeric issue number is a client error, not a server error
        assertThat(call(get(issues(fx.workspaceId(), fx.projectId()) + "/abc"), fx.owner(), null)).isEqualTo(400);
    }

    // ---------- concurrency ----------

    @Test
    void concurrentCreates_neverProduceDuplicateNumbers() throws Exception {
        TestUser owner = registerAndLogin(mockMvc);
        String ws = createWorkspace(owner, "Concurrency");
        String project = createProject(owner, ws, "CON", "Concurrent");

        int total = 24;
        ExecutorService pool = Executors.newFixedThreadPool(8);
        try {
            List<Future<Integer>> futures = new ArrayList<>();
            for (int i = 0; i < total; i++) {
                final int n = i;
                futures.add(pool.submit(() -> {
                    MvcResult result = mockMvc.perform(post(issues(ws, project))
                                    .header(AUTHORIZATION, bearer(owner))
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content("{\"title\":\"Parallel " + n + "\"}"))
                            .andReturn();
                    assertThat(result.getResponse().getStatus()).isEqualTo(201);
                    return numberOf(result.getResponse().getContentAsString());
                }));
            }

            Set<Integer> numbers = new HashSet<>();
            for (Future<Integer> future : futures) {
                numbers.add(future.get(60, TimeUnit.SECONDS));
            }

            assertThat(numbers).hasSize(total);
            assertThat(numbers).containsExactlyInAnyOrderElementsOf(
                    IntStream.rangeClosed(1, total).boxed().toList());
        } finally {
            pool.shutdown();
        }
    }

    // ---------- members leaving ----------

    @Test
    void removingOrLeaving_unassignsTheMembersIssues() throws Exception {
        TestUser owner = registerAndLogin(mockMvc);
        TestUser member1 = registerAndLogin(mockMvc);
        TestUser member2 = registerAndLogin(mockMvc);
        String ws = createWorkspace(owner, "Offboarding");
        addMember(ws, member1, WorkspaceRole.MEMBER);
        addMember(ws, member2, WorkspaceRole.MEMBER);
        String project = createProject(owner, ws, "OFF", "Offboarding");
        createIssue(owner, ws, project, issueJson("For member one", null, null, null, userId(member1), null));
        createIssue(owner, ws, project, issueJson("For member two", null, null, null, userId(member2), null));
        String base = issues(ws, project);

        assertThat(call(delete("/api/workspaces/" + ws + "/members/" + userId(member1)), owner, null)).isEqualTo(204);

        mockMvc.perform(get(base + "/1").header(AUTHORIZATION, bearer(owner)))
                .andExpect(jsonPath("$.assignee").doesNotExist());
        mockMvc.perform(get(base + "/2").header(AUTHORIZATION, bearer(owner)))
                .andExpect(jsonPath("$.assignee.email").value(member2.email()));

        assertThat(call(post("/api/workspaces/" + ws + "/leave"), member2, null)).isEqualTo(204);

        mockMvc.perform(get(base + "/2").header(AUTHORIZATION, bearer(owner)))
                .andExpect(jsonPath("$.assignee").doesNotExist());
    }

    // ---------- helpers ----------

    private record Fixture(TestUser owner, String workspaceId, String projectId, String memberId) {
    }

    /** Five issues with varied status, priority, type, assignee and due date. */
    private Fixture seedListFixture() throws Exception {
        TestUser owner = registerAndLogin(mockMvc);
        TestUser member = registerAndLogin(mockMvc);
        String ws = createWorkspace(owner, "Listing " + UUID.randomUUID().toString().substring(0, 8));
        addMember(ws, member, WorkspaceRole.MEMBER);
        String project = createProject(owner, ws, "LST", "Listing");
        String memberId = userId(member);

        createIssue(owner, ws, project, issueJson("Login page crashes", "BUG", "CRITICAL", "TODO", memberId, "2027-01-10"));
        createIssue(owner, ws, project, issueJson("Add dark mode", "FEATURE", "LOW", "BACKLOG", null, null));
        createIssue(owner, ws, project, issueJson("Refactor auth service", "TASK", "MEDIUM", "IN_PROGRESS", memberId, "2027-01-05"));
        createIssue(owner, ws, project, issueJson("Fix 100% CPU bug", "BUG", "HIGH", "IN_PROGRESS", null, "2027-02-01"));
        createIssue(owner, ws, project, issueJson("Write docs", "STORY", "LOW", "DONE", null, null));
        return new Fixture(owner, ws, project, memberId);
    }

    private ResultActions list(Fixture fx, String... params) throws Exception {
        MockHttpServletRequestBuilder request = get(issues(fx.workspaceId(), fx.projectId()))
                .header(AUTHORIZATION, bearer(fx.owner()));
        for (int i = 0; i < params.length; i += 2) {
            request.param(params[i], params[i + 1]);
        }
        return mockMvc.perform(request);
    }

    private static String bearer(TestUser user) {
        return "Bearer " + user.accessToken();
    }

    private static String issues(String workspaceId, String projectId) {
        return "/api/workspaces/" + workspaceId + "/projects/" + projectId + "/issues";
    }

    private static String issueJson(String title, String type, String priority, String status,
                                    String assigneeId, String dueDate) {
        StringBuilder json = new StringBuilder("{\"title\":\"" + title + "\"");
        if (type != null) {
            json.append(",\"type\":\"").append(type).append("\"");
        }
        if (priority != null) {
            json.append(",\"priority\":\"").append(priority).append("\"");
        }
        if (status != null) {
            json.append(",\"status\":\"").append(status).append("\"");
        }
        if (assigneeId != null) {
            json.append(",\"assigneeId\":\"").append(assigneeId).append("\"");
        }
        if (dueDate != null) {
            json.append(",\"dueDate\":\"").append(dueDate).append("\"");
        }
        return json.append("}").toString();
    }

    private static int numberOf(String json) {
        Matcher matcher = NUMBER.matcher(json);
        assertThat(matcher.find()).as("response contains a number").isTrue();
        return Integer.parseInt(matcher.group(1));
    }

    private String createWorkspace(TestUser user, String name) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/workspaces")
                        .header(AUTHORIZATION, bearer(user))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"" + name + "\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        return field(result.getResponse().getContentAsString(), "id");
    }

    private String createProject(TestUser user, String workspaceId, String key, String name) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/workspaces/" + workspaceId + "/projects")
                        .header(AUTHORIZATION, bearer(user))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"key\":\"" + key + "\",\"name\":\"" + name + "\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        return field(result.getResponse().getContentAsString(), "id");
    }

    /** Tests add members straight through the repositories; the invitation flow has its own tests. */
    private void addMember(String workspaceId, TestUser user, WorkspaceRole role) {
        Workspace workspace = workspaceRepository.findById(UUID.fromString(workspaceId)).orElseThrow();
        var account = userRepository.findByEmail(user.email()).orElseThrow();
        memberRepository.save(new WorkspaceMember(workspace, account, role));
    }

    private String userId(TestUser user) throws Exception {
        MvcResult result = mockMvc.perform(get("/api/users/me").header(AUTHORIZATION, bearer(user))).andReturn();
        return field(result.getResponse().getContentAsString(), "id");
    }

    private int createIssue(TestUser actor, String workspaceId, String projectId, String json) throws Exception {
        MvcResult result = mockMvc.perform(post(issues(workspaceId, projectId))
                        .header(AUTHORIZATION, bearer(actor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isCreated())
                .andReturn();
        return numberOf(result.getResponse().getContentAsString());
    }

    private int createStatus(TestUser actor, String workspaceId, String projectId, String title) throws Exception {
        return call(post(issues(workspaceId, projectId)), actor, "{\"title\":\"" + title + "\"}");
    }

    private int call(MockHttpServletRequestBuilder request, TestUser actor, String body) throws Exception {
        request.header(AUTHORIZATION, bearer(actor));
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        return mockMvc.perform(request).andReturn().getResponse().getStatus();
    }
}