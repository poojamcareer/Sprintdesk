package com.sprintdesk.backend.workspace;

import static com.sprintdesk.backend.support.TestUsers.field;
import static com.sprintdesk.backend.support.TestUsers.registerAndLogin;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import com.sprintdesk.backend.BackendApplication;
import com.sprintdesk.backend.support.TestUsers.TestUser;
import com.sprintdesk.backend.user.UserRepository;

@SpringBootTest(classes = BackendApplication.class)
@ActiveProfiles("test")
class WorkspaceIntegrationTest {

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

    // ---------- creating and reading ----------

    @Test
    void createWorkspace_makesTheCreatorTheOwner() throws Exception {
        TestUser owner = registerAndLogin(mockMvc);

        mockMvc.perform(post("/api/workspaces")
                        .header(AUTHORIZATION, bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Acme Engineering\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Acme Engineering"))
                .andExpect(jsonPath("$.myRole").value("OWNER"))
                .andExpect(jsonPath("$.slug").value(org.hamcrest.Matchers.startsWith("acme-engineering-")));
    }

    @Test
    void createWorkspace_withBlankName_returns400() throws Exception {
        TestUser owner = registerAndLogin(mockMvc);

        mockMvc.perform(post("/api/workspaces")
                        .header(AUTHORIZATION, bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"   \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.name").exists());
    }

    @Test
    void workspaces_withoutToken_returns401() throws Exception {
        mockMvc.perform(get("/api/workspaces"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void listWorkspaces_returnsOnlyMine() throws Exception {
        TestUser alice = registerAndLogin(mockMvc);
        TestUser bob = registerAndLogin(mockMvc);
        createWorkspace(alice, "Alice Team");
        createWorkspace(bob, "Bob Team");

        mockMvc.perform(get("/api/workspaces").header(AUTHORIZATION, bearer(alice)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].name").value("Alice Team"));
    }

    @Test
    void listMembers_showsTheOwnerWithProfileDetails() throws Exception {
        TestUser owner = registerAndLogin(mockMvc);
        String workspaceId = createWorkspace(owner, "Members Test");

        mockMvc.perform(get("/api/workspaces/" + workspaceId + "/members")
                        .header(AUTHORIZATION, bearer(owner)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].email").value(owner.email()))
                .andExpect(jsonPath("$[0].role").value("OWNER"))
                .andExpect(jsonPath("$[0].passwordHash").doesNotExist());
    }

    // ---------- tenant isolation ----------

    @Test
    void outsider_cannotSeeOrTouchAnotherWorkspace() throws Exception {
        TestUser alice = registerAndLogin(mockMvc);
        TestUser mallory = registerAndLogin(mockMvc);
        String aliceWorkspace = createWorkspace(alice, "Alice Secret Team");
        String base = "/api/workspaces/" + aliceWorkspace;

        // Every attempt gets 404: Mallory cannot even tell that the workspace exists.
        assertThat(statusOf(get(base).header(AUTHORIZATION, bearer(mallory)))).isEqualTo(404);
        assertThat(statusOf(get(base + "/members").header(AUTHORIZATION, bearer(mallory)))).isEqualTo(404);
        assertThat(statusOf(patch(base).header(AUTHORIZATION, bearer(mallory))
                .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Hacked\"}"))).isEqualTo(404);
        assertThat(statusOf(delete(base).header(AUTHORIZATION, bearer(mallory)))).isEqualTo(404);

        // Alice's workspace is untouched.
        mockMvc.perform(get(base).header(AUTHORIZATION, bearer(alice)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Alice Secret Team"));
    }

    @Test
    void unknownWorkspaceId_looksIdenticalToSomeoneElsesWorkspace() throws Exception {
        TestUser alice = registerAndLogin(mockMvc);

        mockMvc.perform(get("/api/workspaces/" + UUID.randomUUID()).header(AUTHORIZATION, bearer(alice)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Workspace not found"));
    }

    // ---------- roles ----------

    @Test
    void roles_controlWhatAMemberCanDo() throws Exception {
        TestUser owner = registerAndLogin(mockMvc);
        TestUser admin = registerAndLogin(mockMvc);
        TestUser member = registerAndLogin(mockMvc);
        TestUser viewer = registerAndLogin(mockMvc);

        String workspaceId = createWorkspace(owner, "Roles Test");
        addMember(workspaceId, admin, WorkspaceRole.ADMIN);
        addMember(workspaceId, member, WorkspaceRole.MEMBER);
        addMember(workspaceId, viewer, WorkspaceRole.VIEWER);
        String base = "/api/workspaces/" + workspaceId;

        // everyone in the workspace can read it
        for (TestUser user : new TestUser[] {owner, admin, member, viewer}) {
            assertThat(statusOf(get(base).header(AUTHORIZATION, bearer(user)))).isEqualTo(200);
        }

        // renaming needs ADMIN or higher
        assertThat(rename(base, viewer)).isEqualTo(403);
        assertThat(rename(base, member)).isEqualTo(403);
        assertThat(rename(base, admin)).isEqualTo(200);

        // deleting needs OWNER
        assertThat(statusOf(delete(base).header(AUTHORIZATION, bearer(admin)))).isEqualTo(403);
        assertThat(statusOf(delete(base).header(AUTHORIZATION, bearer(owner)))).isEqualTo(204);

        // after deletion it is gone for everyone
        assertThat(statusOf(get(base).header(AUTHORIZATION, bearer(owner)))).isEqualTo(404);
        assertThat(statusOf(get(base).header(AUTHORIZATION, bearer(viewer)))).isEqualTo(404);
    }

    // ---------- helpers ----------

    private static String bearer(TestUser user) {
        return "Bearer " + user.accessToken();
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

    /** Invitations arrive in milestone 3.2, so for now tests add members directly. */
    private void addMember(String workspaceId, TestUser user, WorkspaceRole role) {
        Workspace workspace = workspaceRepository.findById(UUID.fromString(workspaceId)).orElseThrow();
        var account = userRepository.findByEmail(user.email()).orElseThrow();
        memberRepository.save(new WorkspaceMember(workspace, account, role));
    }

    private int rename(String base, TestUser user) throws Exception {
        return statusOf(patch(base)
                .header(AUTHORIZATION, bearer(user))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Renamed\"}"));
    }

    private int statusOf(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request)
            throws Exception {
        return mockMvc.perform(request).andReturn().getResponse().getStatus();
    }
}