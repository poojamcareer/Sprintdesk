package com.sprintdesk.backend.label;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Arrays;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import com.sprintdesk.backend.BackendApplication;
import com.sprintdesk.backend.support.TestApi;
import com.sprintdesk.backend.support.TestUsers.TestUser;
import com.sprintdesk.backend.workspace.WorkspaceRole;

@SpringBootTest(classes = BackendApplication.class)
@ActiveProfiles("test")
class LabelIntegrationTest {

    private static final String NOT_FOUND_MESSAGE = "One or more labels do not exist in this workspace";

    @Autowired
    private WebApplicationContext context;

    private TestApi api;

    @BeforeEach
    void setUp() {
        api = new TestApi(MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build());
    }

    // ---------- label management ----------

    @Test
    void create_trimsNameAndNormalizesColor() throws Exception {
        TestUser owner = api.newUser();
        String ws = api.workspace(owner, "Labels One");

        api.perform(post(labels(ws)), owner, labelJson("  Bug  ", "#d73a4a"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.name").value("Bug"))
                .andExpect(jsonPath("$.color").value("#D73A4A"));
    }

    @Test
    void create_requiresAdminRole() throws Exception {
        TestUser owner = api.newUser();
        TestUser admin = api.newUser();
        TestUser member = api.newUser();
        TestUser viewer = api.newUser();
        TestUser outsider = api.newUser();
        String ws = api.workspace(owner, "Label Rules");
        api.join(ws, owner, admin, WorkspaceRole.ADMIN);
        api.join(ws, owner, member, WorkspaceRole.MEMBER);
        api.join(ws, owner, viewer, WorkspaceRole.VIEWER);

        assertThat(api.statusOf(post(labels(ws)), admin, labelJson("by-admin", "#111111"))).isEqualTo(201);
        assertThat(api.statusOf(post(labels(ws)), member, labelJson("by-member", "#222222"))).isEqualTo(403);
        assertThat(api.statusOf(post(labels(ws)), viewer, labelJson("by-viewer", "#333333"))).isEqualTo(403);
        assertThat(api.statusOf(post(labels(ws)), outsider, labelJson("by-outsider", "#444444"))).isEqualTo(404);
    }

    @Test
    void create_rejectsInvalidInput() throws Exception {
        TestUser owner = api.newUser();
        String ws = api.workspace(owner, "Label Validation");

        String[] badBodies = {
                labelJson("   ", "#FF0000"),
                labelJson("Bug", "red"),
                labelJson("Bug", "#12345"),
                labelJson("Bug", "#GGGGGG"),
                labelJson("x".repeat(51), "#FF0000"),
                "{\"name\":\"NoColor\"}"
        };
        for (String body : badBodies) {
            assertThat(api.statusOf(post(labels(ws)), owner, body)).isEqualTo(400);
        }
        api.perform(get(labels(ws)), owner, null).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void names_areUniquePerWorkspace_caseInsensitive() throws Exception {
        TestUser owner1 = api.newUser();
        TestUser owner2 = api.newUser();
        String ws1 = api.workspace(owner1, "Company One");
        String ws2 = api.workspace(owner2, "Company Two");

        assertThat(api.statusOf(post(labels(ws1)), owner1, labelJson("Bug", "#FF0000"))).isEqualTo(201);
        assertThat(api.statusOf(post(labels(ws1)), owner1, labelJson("bug", "#00FF00"))).isEqualTo(409);
        assertThat(api.statusOf(post(labels(ws1)), owner1, labelJson(" BUG ", "#0000FF"))).isEqualTo(409);

        // a different company may use the same name
        assertThat(api.statusOf(post(labels(ws2)), owner2, labelJson("Bug", "#FF0000"))).isEqualTo(201);
    }

    @Test
    void list_isSortedByName_andReadableByViewers() throws Exception {
        TestUser owner = api.newUser();
        TestUser viewer = api.newUser();
        TestUser outsider = api.newUser();
        String ws = api.workspace(owner, "Label Listing");
        api.join(ws, owner, viewer, WorkspaceRole.VIEWER);
        api.label(owner, ws, "zeta", "#111111");
        api.label(owner, ws, "Alpha", "#222222");
        api.label(owner, ws, "beta", "#333333");

        api.perform(get(labels(ws)), viewer, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].name").value("Alpha"))
                .andExpect(jsonPath("$[1].name").value("beta"))
                .andExpect(jsonPath("$[2].name").value("zeta"));

        assertThat(api.statusOf(get(labels(ws)), outsider, null)).isEqualTo(404);
    }

    @Test
    void update_changesNameAndColor_andKeepsNamesUnique() throws Exception {
        TestUser owner = api.newUser();
        TestUser member = api.newUser();
        String ws = api.workspace(owner, "Label Updates");
        api.join(ws, owner, member, WorkspaceRole.MEMBER);
        String bug = api.label(owner, ws, "Bug", "#FF0000");
        api.label(owner, ws, "Feature", "#00FF00");
        String path = labels(ws) + "/" + bug;

        api.perform(put(path), owner, labelJson("Defect", "#aabbcc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Defect"))
                .andExpect(jsonPath("$.color").value("#AABBCC"));

        assertThat(api.statusOf(put(path), owner, labelJson("feature", "#AABBCC"))).isEqualTo(409);   // taken by another label
        assertThat(api.statusOf(put(path), owner, labelJson("DEFECT", "#AABBCC"))).isEqualTo(200);    // own name, new case
        assertThat(api.statusOf(put(path), member, labelJson("ByMember", "#AABBCC"))).isEqualTo(403);
        assertThat(api.statusOf(put(labels(ws) + "/" + UUID.randomUUID()), owner, labelJson("Ghost", "#AABBCC")))
                .isEqualTo(404);
    }

    @Test
    void delete_removesTheLabelFromIssues_andFreesTheName() throws Exception {
        TestUser owner = api.newUser();
        TestUser member = api.newUser();
        String ws = api.workspace(owner, "Label Deleting");
        api.join(ws, owner, member, WorkspaceRole.MEMBER);
        String project = api.project(owner, ws, "DEL");
        long issue = api.issue(owner, ws, project, "Tagged");
        String bug = api.label(owner, ws, "bug", "#FF0000");
        String issuePath = issuePath(ws, project, issue);

        assertThat(api.statusOf(put(issuePath + "/labels"), member, ids(bug))).isEqualTo(200);
        api.perform(get(issuePath), owner, null).andExpect(jsonPath("$.labels.length()").value(1));

        assertThat(api.statusOf(delete(labels(ws) + "/" + bug), member, null)).isEqualTo(403);
        assertThat(api.statusOf(delete(labels(ws) + "/" + bug), owner, null)).isEqualTo(204);
        assertThat(api.statusOf(delete(labels(ws) + "/" + bug), owner, null)).isEqualTo(404);

        api.perform(get(issuePath), owner, null).andExpect(jsonPath("$.labels.length()").value(0));
        api.perform(get(labels(ws)), owner, null).andExpect(jsonPath("$.length()").value(0));
        assertThat(api.statusOf(post(labels(ws)), owner, labelJson("bug", "#FF0000"))).isEqualTo(201);
    }

    // ---------- attaching labels to issues ----------

    @Test
    void setLabels_replacesTheWholeSet() throws Exception {
        TestUser owner = api.newUser();
        String ws = api.workspace(owner, "Label Sets");
        String project = api.project(owner, ws, "LBL");
        long issue = api.issue(owner, ws, project, "Tag me");
        String bug = api.label(owner, ws, "bug", "#D73A4A");
        String ui = api.label(owner, ws, "UI", "#0075CA");
        String path = issuePath(ws, project, issue);

        api.perform(put(path + "/labels"), owner, ids(bug, ui))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.labels.length()").value(2))
                .andExpect(jsonPath("$.labels[0].name").value("bug"))
                .andExpect(jsonPath("$.labels[1].name").value("UI"))
                .andExpect(jsonPath("$.labels[1].color").value("#0075CA"));

        // sending only one label removes the other; duplicates in the request collapse
        api.perform(put(path + "/labels"), owner, ids(ui, ui))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.labels.length()").value(1))
                .andExpect(jsonPath("$.labels[0].name").value("UI"));

        api.perform(get(path), owner, null)
                .andExpect(jsonPath("$.labels.length()").value(1));

        api.perform(put(path + "/labels"), owner, ids())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.labels.length()").value(0));
    }

    @Test
    void setLabels_rejectsForeignAndUnknownLabels_andChecksPermissions() throws Exception {
        TestUser ownerA = api.newUser();
        TestUser ownerB = api.newUser();
        TestUser viewer = api.newUser();
        TestUser outsider = api.newUser();
        String wsA = api.workspace(ownerA, "Company A");
        String wsB = api.workspace(ownerB, "Company B");
        api.join(wsA, ownerA, viewer, WorkspaceRole.VIEWER);
        String project = api.project(ownerA, wsA, "SET");
        long issue = api.issue(ownerA, wsA, project, "Labelled");
        String own = api.label(ownerA, wsA, "own", "#111111");
        String foreign = api.label(ownerB, wsB, "foreign", "#222222");
        String path = issuePath(wsA, project, issue);

        // a label of another tenant and a made-up label look exactly the same
        api.perform(put(path + "/labels"), ownerA, ids(foreign))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(NOT_FOUND_MESSAGE));
        api.perform(put(path + "/labels"), ownerA, ids(UUID.randomUUID().toString()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(NOT_FOUND_MESSAGE));

        // all or nothing: one bad id means the valid one is not applied either
        assertThat(api.statusOf(put(path + "/labels"), ownerA, ids(own, foreign))).isEqualTo(400);
        api.perform(get(path), ownerA, null).andExpect(jsonPath("$.labels.length()").value(0));

        assertThat(api.statusOf(put(path + "/labels"), viewer, ids(own))).isEqualTo(403);
        assertThat(api.statusOf(put(path + "/labels"), outsider, ids(own))).isEqualTo(404);

        api.perform(put(path + "/labels"), ownerA, "{}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.labelIds").exists());

        String[] tooMany = IntStream.range(0, 21)
                .mapToObj(i -> UUID.randomUUID().toString())
                .toArray(String[]::new);
        assertThat(api.statusOf(put(path + "/labels"), ownerA, ids(tooMany))).isEqualTo(400);
    }

    @Test
    void list_filtersByLabel_andShowsLabelsOnEveryIssue() throws Exception {
        TestUser owner = api.newUser();
        String ws = api.workspace(owner, "Label Filter");
        String project = api.project(owner, ws, "FLT");
        long first = api.issue(owner, ws, project, "First");
        long second = api.issue(owner, ws, project, "Second");
        api.issue(owner, ws, project, "Third");
        String bug = api.label(owner, ws, "bug", "#FF0000");
        String ui = api.label(owner, ws, "ui", "#00FF00");

        assertThat(api.statusOf(put(issuePath(ws, project, first) + "/labels"), owner, ids(bug))).isEqualTo(200);
        assertThat(api.statusOf(put(issuePath(ws, project, second) + "/labels"), owner, ids(bug, ui))).isEqualTo(200);
        String list = TestApi.issuesPath(ws, project);

        api.perform(get(list).param("labelId", bug), owner, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2));
        api.perform(get(list).param("labelId", ui), owner, null)
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].number").value(second));
        api.perform(get(list).param("labelId", UUID.randomUUID().toString()), owner, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));
        api.perform(get(list).param("labelId", "not-a-uuid"), owner, null)
                .andExpect(status().isBadRequest());

        // the unfiltered list carries each issue's own labels (newest first)
        api.perform(get(list), owner, null)
                .andExpect(jsonPath("$.content[0].labels.length()").value(0))
                .andExpect(jsonPath("$.content[1].labels.length()").value(2))
                .andExpect(jsonPath("$.content[2].labels.length()").value(1));
    }

    // ---------- tenant isolation and archiving ----------

    @Test
    void labels_areTenantScoped() throws Exception {
        TestUser owner1 = api.newUser();
        TestUser owner2 = api.newUser();
        String ws1 = api.workspace(owner1, "Tenant One");
        String ws2 = api.workspace(owner2, "Tenant Two");
        String secret = api.label(owner1, ws1, "secret", "#123456");

        for (String base : new String[] {labels(ws1), labels(ws2)}) {
            assertThat(api.statusOf(put(base + "/" + secret), owner2, labelJson("hacked", "#654321"))).isEqualTo(404);
            assertThat(api.statusOf(delete(base + "/" + secret), owner2, null)).isEqualTo(404);
        }

        api.perform(get(labels(ws2)), owner2, null).andExpect(jsonPath("$.length()").value(0));
        assertThat(api.statusOf(get(labels(ws1)), owner2, null)).isEqualTo(404);

        // untouched
        api.perform(get(labels(ws1)), owner1, null)
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].name").value("secret"))
                .andExpect(jsonPath("$[0].color").value("#123456"));
    }

    @Test
    void archivedProject_blocksLabelChangesOnIssues() throws Exception {
        TestUser owner = api.newUser();
        String ws = api.workspace(owner, "Archived Labels");
        String project = api.project(owner, ws, "ARC");
        long issue = api.issue(owner, ws, project, "Frozen");
        String bug = api.label(owner, ws, "bug", "#FF0000");
        String path = issuePath(ws, project, issue);
        String projectPath = "/api/workspaces/" + ws + "/projects/" + project;

        assertThat(api.statusOf(post(projectPath + "/archive"), owner, null)).isEqualTo(200);
        assertThat(api.statusOf(put(path + "/labels"), owner, ids(bug))).isEqualTo(409);

        assertThat(api.statusOf(post(projectPath + "/unarchive"), owner, null)).isEqualTo(200);
        assertThat(api.statusOf(put(path + "/labels"), owner, ids(bug))).isEqualTo(200);
    }

    // ---------- helpers ----------

    private static String labels(String workspaceId) {
        return "/api/workspaces/" + workspaceId + "/labels";
    }

    private static String issuePath(String workspaceId, String projectId, long number) {
        return TestApi.issuesPath(workspaceId, projectId) + "/" + number;
    }

    private static String labelJson(String name, String color) {
        return "{\"name\":\"" + name + "\",\"color\":\"" + color + "\"}";
    }

    private static String ids(String... labelIds) {
        return "{\"labelIds\":[" + Arrays.stream(labelIds)
                .map(id -> "\"" + id + "\"")
                .collect(Collectors.joining(",")) + "]}";
    }
}
