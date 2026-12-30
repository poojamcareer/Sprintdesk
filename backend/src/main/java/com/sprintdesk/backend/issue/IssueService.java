package com.sprintdesk.backend.issue;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sprintdesk.backend.common.BadRequestException;
import com.sprintdesk.backend.common.ConflictException;
import com.sprintdesk.backend.common.PageResponse;
import com.sprintdesk.backend.common.ResourceNotFoundException;
import com.sprintdesk.backend.issue.dto.AssignIssueRequest;
import com.sprintdesk.backend.issue.dto.ChangeStatusRequest;
import com.sprintdesk.backend.issue.dto.CreateIssueRequest;
import com.sprintdesk.backend.issue.dto.IssueResponse;
import com.sprintdesk.backend.issue.dto.SetLabelsRequest;
import com.sprintdesk.backend.issue.dto.UpdateIssueRequest;
import com.sprintdesk.backend.label.Label;
import com.sprintdesk.backend.label.LabelRepository;
import com.sprintdesk.backend.label.dto.LabelResponse;
import com.sprintdesk.backend.notification.NotificationService;
import com.sprintdesk.backend.project.Project;
import com.sprintdesk.backend.project.ProjectRepository;
import com.sprintdesk.backend.user.User;
import com.sprintdesk.backend.user.UserRepository;
import com.sprintdesk.backend.user.dto.UserSummary;
import com.sprintdesk.backend.workspace.WorkspaceAccessService;
import com.sprintdesk.backend.workspace.WorkspaceMemberRepository;
import com.sprintdesk.backend.workspace.WorkspaceRole;

@Service
public class IssueService {

    private static final int MAX_PAGE_SIZE = 100;
    private static final int MAX_PAGE = 100_000;

    private final IssueRepository issueRepository;
    private final IssueSearch issueSearch;
    private final IssueNumberGenerator numberGenerator;
    private final ProjectRepository projectRepository;
    private final UserRepository userRepository;
    private final LabelRepository labelRepository;
    private final WorkspaceMemberRepository memberRepository;
    private final WorkspaceAccessService access;
    private final NotificationService notifications;

    public IssueService(IssueRepository issueRepository,
                        IssueSearch issueSearch,
                        IssueNumberGenerator numberGenerator,
                        ProjectRepository projectRepository,
                        UserRepository userRepository,
                        LabelRepository labelRepository,
                        WorkspaceMemberRepository memberRepository,
                        WorkspaceAccessService access,
                        NotificationService notifications) {
        this.issueRepository = issueRepository;
        this.issueSearch = issueSearch;
        this.numberGenerator = numberGenerator;
        this.projectRepository = projectRepository;
        this.userRepository = userRepository;
        this.labelRepository = labelRepository;
        this.memberRepository = memberRepository;
        this.access = access;
        this.notifications = notifications;
    }

    @Transactional
    public IssueResponse create(UUID actorId, UUID workspaceId, UUID projectId, CreateIssueRequest request) {
        access.requireRole(workspaceId, actorId, WorkspaceRole.MEMBER);
        Project project = findWritableProject(workspaceId, projectId);
        UUID assigneeId = validateAssignee(workspaceId, request.assigneeId());

        // Allocate the number last, so the project row stays locked for the shortest time.
        long number = numberGenerator.next(projectId);

        Issue issue = issueRepository.save(new Issue(
                projectId,
                number,
                request.title().trim(),
                clean(request.description()),
                request.type() != null ? request.type() : IssueType.TASK,
                request.priority() != null ? request.priority() : IssuePriority.MEDIUM,
                request.status() != null ? request.status() : IssueStatus.BACKLOG,
                assigneeId,
                actorId,
                request.dueDate()));

        if (assigneeId != null) {
            notifications.issueAssigned(issue, project, actorId, assigneeId);
        }
        return toResponse(issue, project);
    }

    @Transactional(readOnly = true)
    public PageResponse<IssueResponse> list(UUID actorId, UUID workspaceId, UUID projectId, IssueFilter filter,
                                            int page, int size, String sort, String direction) {
        access.requireMembership(workspaceId, actorId);
        Project project = findProject(workspaceId, projectId);

        if (page < 0 || page > MAX_PAGE || size < 1 || size > MAX_PAGE_SIZE) {
            throw new BadRequestException("page must be between 0 and " + MAX_PAGE
                    + " and size between 1 and " + MAX_PAGE_SIZE);
        }
        if (filter.unassigned() && filter.assigneeId() != null) {
            throw new BadRequestException("Use either assigneeId or unassigned, not both");
        }
        boolean descending;
        if ("desc".equalsIgnoreCase(direction)) {
            descending = true;
        } else if ("asc".equalsIgnoreCase(direction)) {
            descending = false;
        } else {
            throw new BadRequestException("direction must be 'asc' or 'desc'");
        }

        IssueSearch.Result result = issueSearch.search(projectId, filter, page, size, sort, descending);
        int totalPages = (int) Math.ceil(result.total() / (double) size);

        return new PageResponse<>(toResponses(result.items(), project), page, size, result.total(), totalPages);
    }

    @Transactional(readOnly = true)
    public IssueResponse get(UUID actorId, UUID workspaceId, UUID projectId, long number) {
        access.requireMembership(workspaceId, actorId);
        Project project = findProject(workspaceId, projectId);
        return toResponse(findIssue(projectId, number), project);
    }

    @Transactional
    public IssueResponse update(UUID actorId, UUID workspaceId, UUID projectId, long number,
                                UpdateIssueRequest request) {
        access.requireRole(workspaceId, actorId, WorkspaceRole.MEMBER);
        Project project = findWritableProject(workspaceId, projectId);
        Issue issue = findIssue(projectId, number);

        issue.updateDetails(request.title().trim(), clean(request.description()),
                request.type(), request.priority(), request.dueDate());
        return toResponse(issue, project);
    }

    @Transactional
    public IssueResponse changeStatus(UUID actorId, UUID workspaceId, UUID projectId, long number,
                                      ChangeStatusRequest request) {
        access.requireRole(workspaceId, actorId, WorkspaceRole.MEMBER);
        Project project = findWritableProject(workspaceId, projectId);
        Issue issue = findIssue(projectId, number);

        IssueStatus previous = issue.getStatus();
        issue.changeStatus(request.status());
        if (previous != issue.getStatus()) {
            notifications.statusChanged(issue, project, actorId);
        }
        return toResponse(issue, project);
    }

    @Transactional
    public IssueResponse assign(UUID actorId, UUID workspaceId, UUID projectId, long number,
                                AssignIssueRequest request) {
        access.requireRole(workspaceId, actorId, WorkspaceRole.MEMBER);
        Project project = findWritableProject(workspaceId, projectId);
        Issue issue = findIssue(projectId, number);

        UUID previous = issue.getAssigneeId();
        UUID next = validateAssignee(workspaceId, request.assigneeId());
        issue.assignTo(next);
        if (next != null && !next.equals(previous)) {
            notifications.issueAssigned(issue, project, actorId, next);
        }
        return toResponse(issue, project);
    }

    @Transactional
    public IssueResponse setLabels(UUID actorId, UUID workspaceId, UUID projectId, long number,
                                   SetLabelsRequest request) {
        access.requireRole(workspaceId, actorId, WorkspaceRole.MEMBER);
        Project project = findWritableProject(workspaceId, projectId);
        Issue issue = findIssue(projectId, number);

        Set<UUID> requested = request.labelIds();
        List<Label> found = requested.isEmpty()
                ? List.of()
                : labelRepository.findAllInWorkspaceByIds(workspaceId, requested);

        // Foreign and nonexistent labels give the same answer, so nothing leaks across tenants.
        if (found.size() != requested.size()) {
            throw new BadRequestException("One or more labels do not exist in this workspace");
        }

        issue.replaceLabels(new HashSet<>(found));
        issueRepository.flush();
        return toResponse(issue, project);
    }

    @Transactional
    public void delete(UUID actorId, UUID workspaceId, UUID projectId, long number) {
        access.requireRole(workspaceId, actorId, WorkspaceRole.ADMIN);
        findWritableProject(workspaceId, projectId);
        issueRepository.delete(findIssue(projectId, number));
    }

    // ---------- helpers ----------

    private Project findProject(UUID workspaceId, UUID projectId) {
        return projectRepository.findInWorkspace(projectId, workspaceId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found"));
    }

    private Project findWritableProject(UUID workspaceId, UUID projectId) {
        Project project = findProject(workspaceId, projectId);
        if (project.isArchived()) {
            throw new ConflictException("The project is archived; its issues are read-only");
        }
        return project;
    }

    private Issue findIssue(UUID projectId, long number) {
        return issueRepository.findInProject(projectId, number)
                .orElseThrow(() -> new ResourceNotFoundException("Issue not found"));
    }

    /** One message for "no such user" and "user in another workspace", so nothing leaks. */
    private UUID validateAssignee(UUID workspaceId, UUID assigneeId) {
        if (assigneeId == null) {
            return null;
        }
        if (memberRepository.findMembership(workspaceId, assigneeId).isEmpty()) {
            throw new BadRequestException("Assignee must be a member of this workspace");
        }
        return assigneeId;
    }

    private IssueResponse toResponse(Issue issue, Project project) {
        return toResponses(List.of(issue), project).get(0);
    }

    /** Loads the reporters, assignees and labels of a whole page with one query each. */
    private List<IssueResponse> toResponses(List<Issue> issues, Project project) {
        if (issues.isEmpty()) {
            return List.of();
        }

        Set<UUID> userIds = new HashSet<>();
        List<UUID> issueIds = new ArrayList<>();
        for (Issue issue : issues) {
            issueIds.add(issue.getId());
            userIds.add(issue.getReporterId());
            if (issue.getAssigneeId() != null) {
                userIds.add(issue.getAssigneeId());
            }
        }

        Map<UUID, UserSummary> users = userRepository.findAllById(userIds).stream()
                .collect(Collectors.toMap(User::getId, UserSummary::from));
        Map<UUID, List<LabelResponse>> labels = loadLabels(issueIds);

        return issues.stream()
                .map(issue -> IssueResponse.of(
                        issue,
                        project.getProjectKey(),
                        users.get(issue.getReporterId()),
                        issue.getAssigneeId() == null ? null : users.get(issue.getAssigneeId()),
                        labels.getOrDefault(issue.getId(), List.of())))
                .toList();
    }

    private Map<UUID, List<LabelResponse>> loadLabels(List<UUID> issueIds) {
        Map<UUID, List<LabelResponse>> byIssue = new HashMap<>();
        for (Object[] row : issueRepository.findLabelRows(issueIds)) {
            byIssue.computeIfAbsent((UUID) row[0], key -> new ArrayList<>())
                    .add(LabelResponse.from((Label) row[1]));
        }
        Comparator<LabelResponse> byName = Comparator.comparing(label -> label.name().toLowerCase(Locale.ROOT));
        byIssue.values().forEach(list -> list.sort(byName));
        return byIssue;
    }

    private String clean(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        return text.trim();
    }
}