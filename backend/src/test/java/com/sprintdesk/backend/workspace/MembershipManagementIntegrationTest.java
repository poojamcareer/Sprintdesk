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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import com.sprintdesk.backend.BackendApplication;
import com.sprintdesk.backend.support.TestUsers.TestUser;

@SpringBootTest(classes = BackendApplication.class)
@ActiveProfiles("test")
class MembershipManagementIntegrationTest {

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    // ---------- invitations: create, list, accept ----------

    @Test
    void inviteAndAccept_addsMemberWithInvitedRole() throws Exception {
        TestUser owner = registerAndLogin(mockMvc);
        TestUser invitee = registerAndLogin(mockMvc);
        String workspaceId = createWorkspace(owner, "Invite Test");

        MvcResult invited = invite(owner, workspaceId, invitee.email(), "MEMBER");
        String token = tokenOf(invited);

        mockMvc.perform(get(ws(workspaceId) + "/invitations").header(AUTHORIZATION, bearer(owner)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].email").value(invitee.email()))
                .andExpect(jsonPath("$[0].status").value("PENDING"))
                .andExpect(jsonPath("$[0].inviteToken").doesNotExist())
                .andExpect(jsonPath("$[0].tokenHash").doesNotExist());

        assertThat(getWorkspace(invitee, workspaceId)).isEqualTo(404);

        MvcResult accepted = acceptRaw(invitee, token);
        assertThat(accepted.getResponse().getStatus()).isEqualTo(200);
        assertThat(field(accepted.getResponse().getContentAsString(), "myRole")).isEqualTo("MEMBER");

        assertThat(getWorkspace(invitee, workspaceId)).isEqualTo(200);

        mockMvc.perform(get(ws(workspaceId) + "/invitations").header(AUTHORIZATION, bearer(owner)))
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void invite_requiresAdminRole() throws Exception {
        TestUser owner = registerAndLogin(mockMvc);
        TestUser member = registerAndLogin(mockMvc);
        TestUser outsider = registerAndLogin(mockMvc);
        String workspaceId = createWorkspace(owner, "Invite Rules");
        join(workspaceId, owner, member, "MEMBER");

        assertThat(inviteStatus(member, workspaceId, freshEmail(), "VIEWER")).isEqualTo(403);
        assertThat(inviteStatus(outsider, workspaceId, freshEmail(), "VIEWER")).isEqualTo(404);
        assertThat(send(get(ws(workspaceId) + "/invitations").header(AUTHORIZATION, bearer(member)))).isEqualTo(403);
        assertThat(send(get(ws(workspaceId) + "/invitations").header(AUTHORIZATION, bearer(outsider)))).isEqualTo(404);
    }

    @Test
    void invite_cannotGrantRoleAtOrAboveYourOwn() throws Exception {
        TestUser owner = registerAndLogin(mockMvc);
        TestUser admin = registerAndLogin(mockMvc);
        String workspaceId = createWorkspace(owner, "Role Ceiling");
        join(workspaceId, owner, admin, "ADMIN");

        assertThat(inviteStatus(admin, workspaceId, freshEmail(), "ADMIN")).isEqualTo(403);
        assertThat(inviteStatus(admin, workspaceId, freshEmail(), "OWNER")).isEqualTo(400);
        assertThat(inviteStatus(admin, workspaceId, freshEmail(), "MEMBER")).isEqualTo(201);

        assertThat(inviteStatus(owner, workspaceId, freshEmail(), "ADMIN")).isEqualTo(201);
        assertThat(inviteStatus(owner, workspaceId, freshEmail(), "OWNER")).isEqualTo(400);
    }

    @Test
    void invite_withInvalidRoleOrEmail_returns400() throws Exception {
        TestUser owner = registerAndLogin(mockMvc);
        String workspaceId = createWorkspace(owner, "Validation");

        mockMvc.perform(post(ws(workspaceId) + "/invitations")
                        .header(AUTHORIZATION, bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"someone@example.com\",\"role\":\"GOD\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Malformed request body"));

        mockMvc.perform(post(ws(workspaceId) + "/invitations")
                        .header(AUTHORIZATION, bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"not-an-email\",\"role\":\"MEMBER\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.email").exists());
    }

    @Test
    void accept_withDifferentAccount_isRejected() throws Exception {
        TestUser owner = registerAndLogin(mockMvc);
        TestUser alice = registerAndLogin(mockMvc);
        TestUser mallory = registerAndLogin(mockMvc);
        String workspaceId = createWorkspace(owner, "Token Binding");

        String token = tokenOf(invite(owner, workspaceId, alice.email(), "MEMBER"));

        assertThat(accept(mallory, token)).isEqualTo(400);
        assertThat(getWorkspace(mallory, workspaceId)).isEqualTo(404);

        assertThat(accept(alice, token)).isEqualTo(200);
    }

    @Test
    void accept_tokenWorksOnlyOnce() throws Exception {
        TestUser owner = registerAndLogin(mockMvc);
        TestUser alice = registerAndLogin(mockMvc);
        String workspaceId = createWorkspace(owner, "Single Use");

        String token = tokenOf(invite(owner, workspaceId, alice.email(), "MEMBER"));
        assertThat(accept(alice, token)).isEqualTo(200);
        assertThat(accept(alice, token)).isEqualTo(400);

        // a removed member cannot rejoin with the old link
        assertThat(removeMember(owner, workspaceId, userId(alice))).isEqualTo(204);
        assertThat(accept(alice, token)).isEqualTo(400);
        assertThat(getWorkspace(alice, workspaceId)).isEqualTo(404);
    }

    @Test
    void accept_expiredInvitation_isRejected_andCanBeReissued() throws Exception {
        TestUser owner = registerAndLogin(mockMvc);
        TestUser alice = registerAndLogin(mockMvc);
        String workspaceId = createWorkspace(owner, "Expiry");

        MvcResult invited = invite(owner, workspaceId, alice.email(), "MEMBER");
        String oldToken = tokenOf(invited);
        UUID invitationId = UUID.fromString(field(invited.getResponse().getContentAsString(), "id"));

        jdbcTemplate.update(
                "update invitations set expires_at = now() - interval '1 day' where id = ?", invitationId);

        assertThat(accept(alice, oldToken)).isEqualTo(400);

        // the expired invitation does not block a fresh one for the same email
        String newToken = tokenOf(invite(owner, workspaceId, alice.email(), "VIEWER"));
        assertThat(accept(alice, oldToken)).isEqualTo(400);

        MvcResult accepted = acceptRaw(alice, newToken);
        assertThat(accepted.getResponse().getStatus()).isEqualTo(200);
        assertThat(field(accepted.getResponse().getContentAsString(), "myRole")).isEqualTo("VIEWER");
    }

    @Test
    void invite_duplicatesAreRejected() throws Exception {
        TestUser owner = registerAndLogin(mockMvc);
        TestUser bob = registerAndLogin(mockMvc);
        String workspaceId = createWorkspace(owner, "Duplicates");

        String email = freshEmail();
        assertThat(inviteStatus(owner, workspaceId, email, "MEMBER")).isEqualTo(201);
        assertThat(inviteStatus(owner, workspaceId, email, "VIEWER")).isEqualTo(409);

        join(workspaceId, owner, bob, "MEMBER");
        assertThat(inviteStatus(owner, workspaceId, bob.email(), "MEMBER")).isEqualTo(409);
    }

    // ---------- invitations: revoke ----------

    @Test
    void revoke_blocksAcceptance() throws Exception {
        TestUser owner = registerAndLogin(mockMvc);
        TestUser alice = registerAndLogin(mockMvc);
        String workspaceId = createWorkspace(owner, "Revoke");

        MvcResult invited = invite(owner, workspaceId, alice.email(), "MEMBER");
        String token = tokenOf(invited);
        String invitationId = field(invited.getResponse().getContentAsString(), "id");
        String path = ws(workspaceId) + "/invitations/" + invitationId;

        assertThat(send(delete(path).header(AUTHORIZATION, bearer(owner)))).isEqualTo(204);
        assertThat(accept(alice, token)).isEqualTo(400);
        assertThat(send(delete(path).header(AUTHORIZATION, bearer(owner)))).isEqualTo(409);
    }

    @Test
    void revoke_isScopedToTheWorkspaceInThePath() throws Exception {
        TestUser owner1 = registerAndLogin(mockMvc);
        TestUser owner2 = registerAndLogin(mockMvc);
        TestUser alice = registerAndLogin(mockMvc);
        String workspace1 = createWorkspace(owner1, "Tenant One");
        String workspace2 = createWorkspace(owner2, "Tenant Two");

        MvcResult invited = invite(owner1, workspace1, alice.email(), "MEMBER");
        String token = tokenOf(invited);
        String invitationId = field(invited.getResponse().getContentAsString(), "id");

        // owner2 knows the invitation id but it is not theirs: both paths give 404
        assertThat(send(delete(ws(workspace2) + "/invitations/" + invitationId)
                .header(AUTHORIZATION, bearer(owner2)))).isEqualTo(404);
        assertThat(send(delete(ws(workspace1) + "/invitations/" + invitationId)
                .header(AUTHORIZATION, bearer(owner2)))).isEqualTo(404);

        // the invitation is untouched
        assertThat(accept(alice, token)).isEqualTo(200);
    }

    // ---------- member management ----------

    @Test
    void changeRole_enforcesTheRankRules() throws Exception {
        TestUser owner = registerAndLogin(mockMvc);
        TestUser admin = registerAndLogin(mockMvc);
        TestUser member = registerAndLogin(mockMvc);
        TestUser viewer = registerAndLogin(mockMvc);
        String workspaceId = createWorkspace(owner, "Rank Rules");
        join(workspaceId, owner, admin, "ADMIN");
        join(workspaceId, owner, member, "MEMBER");
        join(workspaceId, owner, viewer, "VIEWER");

        String ownerId = userId(owner);
        String adminId = userId(admin);
        String memberId = userId(member);
        String viewerId = userId(viewer);

        assertThat(changeRole(admin, workspaceId, memberId, "VIEWER")).isEqualTo(200);   // admin may demote a member
        assertThat(changeRole(admin, workspaceId, viewerId, "ADMIN")).isEqualTo(403);    // but cannot grant ADMIN
        assertThat(changeRole(admin, workspaceId, ownerId, "MEMBER")).isEqualTo(400);    // nobody changes the owner's role
        assertThat(changeRole(admin, workspaceId, adminId, "VIEWER")).isEqualTo(403);    // nor their own
        assertThat(changeRole(viewer, workspaceId, memberId, "VIEWER")).isEqualTo(403);  // viewers manage nobody
        assertThat(changeRole(owner, workspaceId, memberId, "OWNER")).isEqualTo(400);    // OWNER only via transfer
        assertThat(changeRole(owner, workspaceId, ownerId, "ADMIN")).isEqualTo(400);
        assertThat(changeRole(owner, workspaceId, UUID.randomUUID().toString(), "MEMBER")).isEqualTo(404);
        assertThat(changeRole(owner, workspaceId, adminId, "MEMBER")).isEqualTo(200);    // the owner may demote an admin

        mockMvc.perform(get(ws(workspaceId) + "/members").header(AUTHORIZATION, bearer(owner)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.email=='" + admin.email() + "')].role").value("MEMBER"))
                .andExpect(jsonPath("$[?(@.email=='" + member.email() + "')].role").value("VIEWER"));
    }

    @Test
    void removeMember_takesEffectImmediately() throws Exception {
        TestUser owner = registerAndLogin(mockMvc);
        TestUser admin = registerAndLogin(mockMvc);
        TestUser member = registerAndLogin(mockMvc);
        TestUser viewer = registerAndLogin(mockMvc);
        String workspaceId = createWorkspace(owner, "Removal");
        join(workspaceId, owner, admin, "ADMIN");
        join(workspaceId, owner, member, "MEMBER");
        join(workspaceId, owner, viewer, "VIEWER");

        String ownerId = userId(owner);
        String adminId = userId(admin);
        String viewerId = userId(viewer);

        assertThat(getWorkspace(viewer, workspaceId)).isEqualTo(200);

        assertThat(removeMember(member, workspaceId, viewerId)).isEqualTo(403);  // members remove nobody
        assertThat(removeMember(admin, workspaceId, ownerId)).isEqualTo(403);    // nobody removes the owner
        assertThat(removeMember(admin, workspaceId, adminId)).isEqualTo(403);    // use "leave" instead
        assertThat(removeMember(admin, workspaceId, viewerId)).isEqualTo(204);

        // the removed viewer still holds a valid access token, yet loses access at once
        assertThat(getWorkspace(viewer, workspaceId)).isEqualTo(404);
        assertThat(removeMember(admin, workspaceId, viewerId)).isEqualTo(404);

        assertThat(removeMember(owner, workspaceId, adminId)).isEqualTo(204);
        assertThat(getWorkspace(admin, workspaceId)).isEqualTo(404);
    }

    @Test
    void leave_worksForMembers_butNotForTheOwner() throws Exception {
        TestUser owner = registerAndLogin(mockMvc);
        TestUser member = registerAndLogin(mockMvc);
        TestUser outsider = registerAndLogin(mockMvc);
        String workspaceId = createWorkspace(owner, "Leaving");
        join(workspaceId, owner, member, "MEMBER");

        assertThat(leave(member, workspaceId)).isEqualTo(204);
        assertThat(getWorkspace(member, workspaceId)).isEqualTo(404);

        assertThat(leave(owner, workspaceId)).isEqualTo(400);
        assertThat(getWorkspace(owner, workspaceId)).isEqualTo(200);

        assertThat(leave(outsider, workspaceId)).isEqualTo(404);
    }

    @Test
    void transferOwnership_movesTheSingleOwnerRole() throws Exception {
        TestUser owner = registerAndLogin(mockMvc);
        TestUser admin = registerAndLogin(mockMvc);
        TestUser member = registerAndLogin(mockMvc);
        String workspaceId = createWorkspace(owner, "Handover");
        join(workspaceId, owner, admin, "ADMIN");
        join(workspaceId, owner, member, "MEMBER");

        assertThat(transfer(admin, workspaceId, userId(member))).isEqualTo(403);
        assertThat(transfer(owner, workspaceId, userId(owner))).isEqualTo(400);
        assertThat(transfer(owner, workspaceId, UUID.randomUUID().toString())).isEqualTo(404);
        assertThat(transfer(owner, workspaceId, userId(admin))).isEqualTo(204);

        mockMvc.perform(get(ws(workspaceId) + "/members").header(AUTHORIZATION, bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.role=='OWNER')].email").value(admin.email()))
                .andExpect(jsonPath("$[?(@.email=='" + owner.email() + "')].role").value("ADMIN"));

        assertThat(send(delete(ws(workspaceId)).header(AUTHORIZATION, bearer(owner)))).isEqualTo(403);
        assertThat(send(delete(ws(workspaceId)).header(AUTHORIZATION, bearer(admin)))).isEqualTo(204);
    }

    @Test
    void rename_isPersisted() throws Exception {
        TestUser owner = registerAndLogin(mockMvc);
        String workspaceId = createWorkspace(owner, "Before Name");

        mockMvc.perform(patch(ws(workspaceId))
                        .header(AUTHORIZATION, bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"After Name\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(get(ws(workspaceId)).header(AUTHORIZATION, bearer(owner)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("After Name"));
    }

    // ---------- helpers ----------

    private static String bearer(TestUser user) {
        return "Bearer " + user.accessToken();
    }

    private static String ws(String workspaceId) {
        return "/api/workspaces/" + workspaceId;
    }

    private static String freshEmail() {
        return "invitee-" + UUID.randomUUID() + "@example.com";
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

    private MvcResult invite(TestUser actor, String workspaceId, String email, String role) throws Exception {
        return mockMvc.perform(post(ws(workspaceId) + "/invitations")
                        .header(AUTHORIZATION, bearer(actor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"role\":\"" + role + "\"}"))
                .andReturn();
    }

    private int inviteStatus(TestUser actor, String workspaceId, String email, String role) throws Exception {
        return invite(actor, workspaceId, email, role).getResponse().getStatus();
    }

    private String tokenOf(MvcResult invited) throws Exception {
        assertThat(invited.getResponse().getStatus()).isEqualTo(201);
        return field(invited.getResponse().getContentAsString(), "inviteToken");
    }

    private MvcResult acceptRaw(TestUser user, String token) throws Exception {
        return mockMvc.perform(post("/api/invitations/accept")
                        .header(AUTHORIZATION, bearer(user))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"" + token + "\"}"))
                .andReturn();
    }

    private int accept(TestUser user, String token) throws Exception {
        return acceptRaw(user, token).getResponse().getStatus();
    }

    /** The owner invites, the user accepts. */
    private void join(String workspaceId, TestUser owner, TestUser user, String role) throws Exception {
        String token = tokenOf(invite(owner, workspaceId, user.email(), role));
        assertThat(accept(user, token)).isEqualTo(200);
    }

    private String userId(TestUser user) throws Exception {
        MvcResult result = mockMvc.perform(get("/api/users/me").header(AUTHORIZATION, bearer(user))).andReturn();
        return field(result.getResponse().getContentAsString(), "id");
    }

    private int getWorkspace(TestUser user, String workspaceId) throws Exception {
        return send(get(ws(workspaceId)).header(AUTHORIZATION, bearer(user)));
    }

    private int changeRole(TestUser actor, String workspaceId, String targetId, String role) throws Exception {
        return send(patch(ws(workspaceId) + "/members/" + targetId)
                .header(AUTHORIZATION, bearer(actor))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"role\":\"" + role + "\"}"));
    }

    private int removeMember(TestUser actor, String workspaceId, String targetId) throws Exception {
        return send(delete(ws(workspaceId) + "/members/" + targetId).header(AUTHORIZATION, bearer(actor)));
    }

    private int leave(TestUser user, String workspaceId) throws Exception {
        return send(post(ws(workspaceId) + "/leave").header(AUTHORIZATION, bearer(user)));
    }

    private int transfer(TestUser actor, String workspaceId, String newOwnerId) throws Exception {
        return send(post(ws(workspaceId) + "/transfer-ownership")
                .header(AUTHORIZATION, bearer(actor))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"newOwnerId\":\"" + newOwnerId + "\"}"));
    }

    private int send(MockHttpServletRequestBuilder request) throws Exception {
        return mockMvc.perform(request).andReturn().getResponse().getStatus();
    }
}