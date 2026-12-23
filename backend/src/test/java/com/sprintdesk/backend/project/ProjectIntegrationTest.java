package com.sprintdesk.backend.project;

import static com.sprintdesk.backend.support.TestUsers.field;
import static com.sprintdesk.backend.support.TestUsers.registerAndLogin;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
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
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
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
class ProjectIntegrationTest {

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
    void create_asAdmin_normalizesKey() throws Exception {
        TestUser owner = registerAndLogin(mockMvc);
        String workspaceId = createWorkspace(owner, "Projects One");

        mockMvc.perform(post(projects(workspaceId))
                        .header(AUTHORIZATION, bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(projectJson("dev", "Development", "Core platform work")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.key").value("DEV"))
                .andExpect(jsonPath("$.name").value("Development"))
                .andExpect(jsonPath("$.description").value("Core platform work"))
                .andExpect(jsonPath("$.archived").value(false))
                .andExpect(jsonPath("$.workspaceId").value(workspaceId));
    }

    @Test
    void create_requiresAdminRole() throws Exception {
        TestUser owner = registerAndLogin(mockMvc);
        TestUser admin = registerAndLogin(mockMvc);
        TestUser member = registerAndLogin(mockMvc);
        TestUser viewer = registerAndLogin(mockMvc);
        TestUser outsider = registerAndLogin(mockMvc);
        String workspaceId = createWorkspace(owner, "Create Rules");
        addMember(workspaceId, admin, WorkspaceRole.ADMIN);
        addMember(workspaceId, member, WorkspaceRole.MEMBER);
        addMember(workspaceId, viewer, WorkspaceRole.VIEWER);

        assertThat(createStatus(admin, workspaceId, "ADM", "By Admin")).isEqualTo(201);
        assertThat(createStatus(member, workspaceId, "MEM", "By Member")).isEqualTo(403);
        assertThat(createStatus(viewer, workspaceId, "VIE", "By Viewer")).isEqualTo(403);
        assertThat(createStatus(outsider, workspaceId, "OUT", "By Outsider")).isEqualTo(404);
    }

    @Test
    void create_withInvalidInput_returns400() throws Exception {
        TestUser owner = registerAndLogin(mockMvc);
        String workspaceId = createWorkspace(owner, "Validation");

        assertThat(createStatus(owner, workspaceId, "1abc", "Starts With Digit")).isEqualTo(400);
        assertThat(createStatus(owner, workspaceId, "A", "Too Short")).isEqualTo(400);
        assertThat(createStatus(owner, workspaceId, "AB-C", "Has Hyphen")).isEqualTo(400);
        assertThat(createStatus(owner, workspaceId, "TOOLONGKEY1", "Too Long")).isEqualTo(400);

        mockMvc.perform(post(projects(workspaceId))
                        .header(AUTHORIZATION, bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(projectJson("1bad", "  ", null)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.key").exists())
                .andExpect(jsonPath("$.fieldErrors.name").exists());
    }

    @Test
    void create_duplicateKey_conflictsWithinWorkspaceOnly() throws Exception {
        TestUser owner1 = registerAndLogin(mockMvc);
        TestUser owner2 = registerAndLogin(mockMvc);
        String workspace1 = createWorkspace(owner1, "Company One");
        String workspace2 = createWorkspace(owner2, "Company Two");

        assertThat(createStatus(owner1, workspace1, "WEB", "Website")).isEqualTo(201);
        assertThat(createStatus(owner1, workspace1, "web", "Website Again")).isEqualTo(409);

        // a different tenant may use the same key
        assertThat(createStatus(owner2, workspace2, "WEB", "Website")).isEqualTo(201);
    }

    // ---------- read ----------

    @Test
    void list_hidesArchivedByDefault_andAllRolesCanRead() throws Exception {
        TestUser owner = registerAndLogin(mockMvc);
        TestUser viewer = registerAndLogin(mockMvc);
        TestUser outsider = registerAndLogin(mockMvc);
        String workspaceId = createWorkspace(owner, "Listing");
        addMember(workspaceId, viewer, WorkspaceRole.VIEWER);

        createProject(owner, workspaceId, "AAA", "Alpha");
        String betaId = createProject(owner, workspaceId, "BBB", "Beta");
        assertThat(send(post(projects(workspaceId) + "/" + betaId + "/archive")
                .header(AUTHORIZATION, bearer(owner)))).isEqualTo(200);

        mockMvc.perform(get(projects(workspaceId)).header(AUTHORIZATION, bearer(viewer)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].key").value("AAA"));

        mockMvc.perform(get(projects(workspaceId) + "?archived=true").header(AUTHORIZATION, bearer(owner)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].key").value("BBB"));

        assertThat(send(get(projects(workspaceId)).header(AUTHORIZATION, bearer(outsider)))).isEqualTo(404);
    }

    // ---------- tenant isolation ----------

    @Test
    void projects_areTenantScoped() throws Exception {
        TestUser owner1 = registerAndLogin(mockMvc);
        TestUser owner2 = registerAndLogin(mockMvc);
        String workspace1 = createWorkspace(owner1, "Tenant One");
        String workspace2 = createWorkspace(owner2, "Tenant Two");
        String projectId = createProject(owner1, workspace1, "SEC", "Secret Project");

        String inOwn = projects(workspace2) + "/" + projectId;      // owner2's workspace, owner1's project id
        String inOther = projects(workspace1) + "/" + projectId;    // owner1's workspace

        assertThat(send(get(inOwn).header(AUTHORIZATION, bearer(owner2)))).isEqualTo(404);
        assertThat(send(get(inOther).header(AUTHORIZATION, bearer(owner2)))).isEqualTo(404);
        assertThat(send(put(inOwn).header(AUTHORIZATION, bearer(owner2))
                .contentType(MediaType.APPLICATION_JSON).content(updateJson("Hacked", null)))).isEqualTo(404);
        assertThat(send(post(inOwn + "/archive").header(AUTHORIZATION, bearer(owner2)))).isEqualTo(404);
        assertThat(send(delete(inOwn).header(AUTHORIZATION, bearer(owner2)))).isEqualTo(404);

        mockMvc.perform(get(projects(workspace2)).header(AUTHORIZATION, bearer(owner2)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        // the project is untouched
        mockMvc.perform(get(inOther).header(AUTHORIZATION, bearer(owner1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Secret Project"))
                .andExpect(jsonPath("$.archived").value(false));
    }

    // ---------- update, archive, delete ----------

    @Test
    void update_changesDetails_butNotKey_andIsBlockedWhenArchived() throws Exception {
        TestUser owner = registerAndLogin(mockMvc);
        TestUser member = registerAndLogin(mockMvc);
        String workspaceId = createWorkspace(owner, "Updates");
        addMember(workspaceId, member, WorkspaceRole.MEMBER);
        String projectId = createProject(owner, workspaceId, "DEV", "Development");
        String path = projects(workspaceId) + "/" + projectId;

        mockMvc.perform(put(path)
                        .header(AUTHORIZATION, bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateJson("Dev Renamed", "New text")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Dev Renamed"))
                .andExpect(jsonPath("$.description").value("New text"))
                .andExpect(jsonPath("$.key").value("DEV"));

        assertThat(send(put(path).header(AUTHORIZATION, bearer(member))
                .contentType(MediaType.APPLICATION_JSON).content(updateJson("By Member", null)))).isEqualTo(403);

        assertThat(send(post(path + "/archive").header(AUTHORIZATION, bearer(owner)))).isEqualTo(200);
        assertThat(send(put(path).header(AUTHORIZATION, bearer(owner))
                .contentType(MediaType.APPLICATION_JSON).content(updateJson("While Archived", null)))).isEqualTo(409);

        mockMvc.perform(get(path).header(AUTHORIZATION, bearer(owner)))
                .andExpect(jsonPath("$.name").value("Dev Renamed"));
    }

    @Test
    void archiveAndUnarchive_requireAdmin() throws Exception {
        TestUser owner = registerAndLogin(mockMvc);
        TestUser admin = registerAndLogin(mockMvc);
        TestUser member = registerAndLogin(mockMvc);
        String workspaceId = createWorkspace(owner, "Archiving");
        addMember(workspaceId, admin, WorkspaceRole.ADMIN);
        addMember(workspaceId, member, WorkspaceRole.MEMBER);
        String projectId = createProject(owner, workspaceId, "ARC", "Archive Me");
        String path = projects(workspaceId) + "/" + projectId;

        assertThat(send(post(path + "/archive").header(AUTHORIZATION, bearer(member)))).isEqualTo(403);

        mockMvc.perform(post(path + "/archive").header(AUTHORIZATION, bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.archived").value(true));

        assertThat(send(post(path + "/unarchive").header(AUTHORIZATION, bearer(member)))).isEqualTo(403);

        mockMvc.perform(post(path + "/unarchive").header(AUTHORIZATION, bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.archived").value(false));
    }

    @Test
    void delete_requiresArchivedProject_andAdminRole() throws Exception {
        TestUser owner = registerAndLogin(mockMvc);
        TestUser admin = registerAndLogin(mockMvc);
        TestUser member = registerAndLogin(mockMvc);
        String workspaceId = createWorkspace(owner, "Deleting");
        addMember(workspaceId, admin, WorkspaceRole.ADMIN);
        addMember(workspaceId, member, WorkspaceRole.MEMBER);
        String projectId = createProject(owner, workspaceId, "DEL", "Delete Me");
        String path = projects(workspaceId) + "/" + projectId;

        assertThat(send(delete(path).header(AUTHORIZATION, bearer(member)))).isEqualTo(403);
        assertThat(send(delete(path).header(AUTHORIZATION, bearer(admin)))).isEqualTo(409);   // not archived yet

        assertThat(send(post(path + "/archive").header(AUTHORIZATION, bearer(admin)))).isEqualTo(200);
        assertThat(send(delete(path).header(AUTHORIZATION, bearer(admin)))).isEqualTo(204);

        assertThat(send(get(path).header(AUTHORIZATION, bearer(owner)))).isEqualTo(404);
        assertThat(send(delete(path).header(AUTHORIZATION, bearer(owner)))).isEqualTo(404);

        // the key is free again
        assertThat(createStatus(owner, workspaceId, "DEL", "Reborn")).isEqualTo(201);
    }

    // ---------- helpers ----------

    private static String bearer(TestUser user) {
        return "Bearer " + user.accessToken();
    }

    private static String projects(String workspaceId) {
        return "/api/workspaces/" + workspaceId + "/projects";
    }

    private static String projectJson(String key, String name, String description) {
        String desc = description == null ? "null" : "\"" + description + "\"";
        return "{\"key\":\"" + key + "\",\"name\":\"" + name + "\",\"description\":" + desc + "}";
    }

    private static String updateJson(String name, String description) {
        String desc = description == null ? "null" : "\"" + description + "\"";
        return "{\"name\":\"" + name + "\",\"description\":" + desc + "}";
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

    /** Tests add members straight through the repositories; the invitation flow has its own tests. */
    private void addMember(String workspaceId, TestUser user, WorkspaceRole role) {
        Workspace workspace = workspaceRepository.findById(UUID.fromString(workspaceId)).orElseThrow();
        var account = userRepository.findByEmail(user.email()).orElseThrow();
        memberRepository.save(new WorkspaceMember(workspace, account, role));
    }

    private int createStatus(TestUser actor, String workspaceId, String key, String name) throws Exception {
        return send(post(projects(workspaceId))
                .header(AUTHORIZATION, bearer(actor))
                .contentType(MediaType.APPLICATION_JSON)
                .content(projectJson(key, name, null)));
    }

    private String createProject(TestUser actor, String workspaceId, String key, String name) throws Exception {
        MvcResult result = mockMvc.perform(post(projects(workspaceId))
                        .header(AUTHORIZATION, bearer(actor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(projectJson(key, name, null)))
                .andExpect(status().isCreated())
                .andReturn();
        return field(result.getResponse().getContentAsString(), "id");
    }

    private int send(MockHttpServletRequestBuilder request) throws Exception {
        return mockMvc.perform(request).andReturn().getResponse().getStatus();
    }
}