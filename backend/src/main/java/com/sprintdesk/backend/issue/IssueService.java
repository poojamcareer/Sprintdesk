package com.sprintdesk.backend.issue;

import java.util.HashSet;
import java.util.List;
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
import com.sprintdesk.backend.issue.dto.UpdateIssueRequest;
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
    private final WorkspaceMemberRepository memberRepository;
    private final WorkspaceAccessService access;

    public IssueService(IssueRepository issueRepository,
                        IssueSearch issueSearch,
                        IssueNumberGenerator numberGenerator,
                        ProjectRepository projectRepository,
                        UserRepository userRepository,
                        WorkspaceMemberRepository memberRepository,
                        WorkspaceAccessService access) {
        this.issueRepository = issueRepository;
        this.issueSearch = issueSearch;
        this.numberGenerator = numberGenerator;
        this.projectRepository = projectRepository;
        this.userRepository = userRepository;
        this.memberRepository = memberRepository;
        this.access = access;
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

        issue.changeStatus(request.status());
        return toResponse(issue, project);
    }

    @Transactional
    public IssueResponse assign(UUID actorId, UUID workspaceId, UUID projectId, long number,
                                AssignIssueRequest request) {
        access.requireRole(workspaceId, actorId, WorkspaceRole.MEMBER);
        Project project = findWritableProject(workspaceId, projectId);
        Issue issue = findIssue(projectId, number);

        issue.assignTo(validateAssignee(workspaceId, request.assigneeId()));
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

    /** Loads all reporters and assignees of the page with a single query. */
    private List<IssueResponse> toResponses(List<Issue> issues, Project project) {
        Set<UUID> userIds = new HashSet<>();
        for (Issue issue : issues) {
            userIds.add(issue.getReporterId());
            if (issue.getAssigneeId() != null) {
                userIds.add(issue.getAssigneeId());
            }
        }
        Map<UUID, UserSummary> users = userRepository.findAllById(userIds).stream()
                .collect(Collectors.toMap(User::getId, UserSummary::from));

        return issues.stream()
                .map(issue -> IssueResponse.of(
                        issue,
                        project.getProjectKey(),
                        users.get(issue.getReporterId()),
                        issue.getAssigneeId() == null ? null : users.get(issue.getAssigneeId())))
                .toList();
    }

    private String clean(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        return text.trim();
    }
}