package com.sprintdesk.backend.support;

import static com.sprintdesk.backend.support.TestUsers.field;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.sprintdesk.backend.support.TestUsers.TestUser;
import com.sprintdesk.backend.workspace.WorkspaceRole;

/** Small helper that drives the real HTTP API, so tests read like the user stories they check. */
public final class TestApi {

    private static final Pattern NUMBER = Pattern.compile("\"number\":(\\d+)");

    private final MockMvc mockMvc;

    public TestApi(MockMvc mockMvc) {
        this.mockMvc = mockMvc;
    }

    public static String bearer(TestUser user) {
        return "Bearer " + user.accessToken();
    }

    public static String issuesPath(String workspaceId, String projectId) {
        return "/api/workspaces/" + workspaceId + "/projects/" + projectId + "/issues";
    }

    public TestUser newUser() throws Exception {
        return TestUsers.registerAndLogin(mockMvc);
    }

    public ResultActions perform(MockHttpServletRequestBuilder request, TestUser actor, String body)
            throws Exception {
        request.header(AUTHORIZATION, bearer(actor));
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        return mockMvc.perform(request);
    }

    public int statusOf(MockHttpServletRequestBuilder request, TestUser actor, String body) throws Exception {
        return perform(request, actor, body).andReturn().getResponse().getStatus();
    }

    public String workspace(TestUser owner, String name) throws Exception {
        MvcResult result = perform(post("/api/workspaces"), owner, "{\"name\":\"" + name + "\"}")
                .andExpect(status().isCreated())
                .andReturn();
        return field(result.getResponse().getContentAsString(), "id");
    }

    public String project(TestUser actor, String workspaceId, String key) throws Exception {
        MvcResult result = perform(post("/api/workspaces/" + workspaceId + "/projects"), actor,
                "{\"key\":\"" + key + "\",\"name\":\"" + key + " project\"}")
                .andExpect(status().isCreated())
                .andReturn();
        return field(result.getResponse().getContentAsString(), "id");
    }

    /** Creates an issue and returns its number within the project. */
    public long issue(TestUser actor, String workspaceId, String projectId, String title) throws Exception {
        MvcResult result = perform(post(issuesPath(workspaceId, projectId)), actor,
                "{\"title\":\"" + title + "\"}")
                .andExpect(status().isCreated())
                .andReturn();
        Matcher matcher = NUMBER.matcher(result.getResponse().getContentAsString());
        if (!matcher.find()) {
            throw new IllegalStateException("No issue number in response");
        }
        return Long.parseLong(matcher.group(1));
    }

    public String issueId(TestUser actor, String workspaceId, String projectId, long number) throws Exception {
        MvcResult result = perform(get(issuesPath(workspaceId, projectId) + "/" + number), actor, null)
                .andExpect(status().isOk())
                .andReturn();
        return field(result.getResponse().getContentAsString(), "id");
    }

    public String label(TestUser actor, String workspaceId, String name, String color) throws Exception {
        MvcResult result = perform(post("/api/workspaces/" + workspaceId + "/labels"), actor,
                "{\"name\":\"" + name + "\",\"color\":\"" + color + "\"}")
                .andExpect(status().isCreated())
                .andReturn();
        return field(result.getResponse().getContentAsString(), "id");
    }

    public String userId(TestUser user) throws Exception {
        MvcResult result = perform(get("/api/users/me"), user, null).andReturn();
        return field(result.getResponse().getContentAsString(), "id");
    }

    /** Joins through the real invitation flow: the owner invites, the user accepts. */
    public void join(String workspaceId, TestUser owner, TestUser user, WorkspaceRole role) throws Exception {
        MvcResult invited = perform(post("/api/workspaces/" + workspaceId + "/invitations"), owner,
                "{\"email\":\"" + user.email() + "\",\"role\":\"" + role.name() + "\"}")
                .andExpect(status().isCreated())
                .andReturn();
        String token = field(invited.getResponse().getContentAsString(), "inviteToken");
        perform(post("/api/invitations/accept"), user, "{\"token\":\"" + token + "\"}")
                .andExpect(status().isOk());
    }
}