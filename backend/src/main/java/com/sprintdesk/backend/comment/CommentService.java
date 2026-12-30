package com.sprintdesk.backend.comment;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sprintdesk.backend.comment.dto.CommentRequest;
import com.sprintdesk.backend.comment.dto.CommentResponse;
import com.sprintdesk.backend.common.BadRequestException;
import com.sprintdesk.backend.common.ConflictException;
import com.sprintdesk.backend.common.ForbiddenException;
import com.sprintdesk.backend.common.PageResponse;
import com.sprintdesk.backend.common.ResourceNotFoundException;
import com.sprintdesk.backend.issue.Issue;
import com.sprintdesk.backend.issue.IssueRepository;
import com.sprintdesk.backend.notification.NotificationService;
import com.sprintdesk.backend.project.Project;
import com.sprintdesk.backend.project.ProjectRepository;
import com.sprintdesk.backend.user.User;
import com.sprintdesk.backend.user.UserRepository;
import com.sprintdesk.backend.user.dto.UserSummary;
import com.sprintdesk.backend.workspace.WorkspaceAccessService;
import com.sprintdesk.backend.workspace.WorkspaceMember;
import com.sprintdesk.backend.workspace.WorkspaceRole;

@Service
public class CommentService {

    private static final int MAX_PAGE_SIZE = 100;
    private static final int MAX_PAGE = 100_000;

    private final CommentRepository commentRepository;
    private final IssueRepository issueRepository;
    private final ProjectRepository projectRepository;
    private final UserRepository userRepository;
    private final WorkspaceAccessService access;
    private final NotificationService notifications;

    public CommentService(CommentRepository commentRepository,
                          IssueRepository issueRepository,
                          ProjectRepository projectRepository,
                          UserRepository userRepository,
                          WorkspaceAccessService access,
                          NotificationService notifications) {
        this.commentRepository = commentRepository;
        this.issueRepository = issueRepository;
        this.projectRepository = projectRepository;
        this.userRepository = userRepository;
        this.access = access;
        this.notifications = notifications;
    }

    @Transactional
    public CommentResponse add(UUID actorId, UUID workspaceId, UUID projectId, long number, CommentRequest request) {
        access.requireRole(workspaceId, actorId, WorkspaceRole.MEMBER);
        Project project = findWritableProject(workspaceId, projectId);
        Issue issue = findIssue(projectId, number);

        Comment comment = commentRepository.save(new Comment(issue.getId(), actorId, request.body().trim()));
        notifications.commentAdded(issue, project, actorId);
        return toResponses(List.of(comment)).get(0);
    }

    @Transactional(readOnly = true)
    public PageResponse<CommentResponse> list(UUID actorId, UUID workspaceId, UUID projectId, long number,
                                              int page, int size) {
        access.requireMembership(workspaceId, actorId);
        findProject(workspaceId, projectId);
        Issue issue = findIssue(projectId, number);

        if (page < 0 || page > MAX_PAGE || size < 1 || size > MAX_PAGE_SIZE) {
            throw new BadRequestException("page must be between 0 and " + MAX_PAGE
                    + " and size between 1 and " + MAX_PAGE_SIZE);
        }

        Page<Comment> result = commentRepository.findByIssueId(issue.getId(),
                PageRequest.of(page, size, Sort.by(Sort.Order.asc("createdAt"), Sort.Order.asc("id"))));

        return new PageResponse<>(toResponses(result.getContent()), page, size,
                result.getTotalElements(), result.getTotalPages());
    }

    @Transactional
    public CommentResponse edit(UUID actorId, UUID workspaceId, UUID projectId, long number,
                                UUID commentId, CommentRequest request) {
        access.requireRole(workspaceId, actorId, WorkspaceRole.MEMBER);
        findWritableProject(workspaceId, projectId);
        Issue issue = findIssue(projectId, number);
        Comment comment = findComment(commentId, issue.getId());

        if (!comment.getAuthorId().equals(actorId)) {
            throw new ForbiddenException("Only the author can edit a comment");
        }
        comment.edit(request.body().trim());
        return toResponses(List.of(comment)).get(0);
    }

    @Transactional
    public void delete(UUID actorId, UUID workspaceId, UUID projectId, long number, UUID commentId) {
        WorkspaceMember actor = access.requireRole(workspaceId, actorId, WorkspaceRole.MEMBER);
        findWritableProject(workspaceId, projectId);
        Issue issue = findIssue(projectId, number);
        Comment comment = findComment(commentId, issue.getId());

        boolean isAuthor = comment.getAuthorId().equals(actorId);
        if (!isAuthor && !actor.getRole().isAtLeast(WorkspaceRole.ADMIN)) {
            throw new ForbiddenException("Only the author or an admin can delete a comment");
        }
        commentRepository.delete(comment);
    }

    // ---------- helpers ----------

    private Project findProject(UUID workspaceId, UUID projectId) {
        return projectRepository.findInWorkspace(projectId, workspaceId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found"));
    }

    private Project findWritableProject(UUID workspaceId, UUID projectId) {
        Project project = findProject(workspaceId, projectId);
        if (project.isArchived()) {
            throw new ConflictException("The project is archived; its issues and comments are read-only");
        }
        return project;
    }

    private Issue findIssue(UUID projectId, long number) {
        return issueRepository.findInProject(projectId, number)
                .orElseThrow(() -> new ResourceNotFoundException("Issue not found"));
    }

    private Comment findComment(UUID commentId, UUID issueId) {
        return commentRepository.findInIssue(commentId, issueId)
                .orElseThrow(() -> new ResourceNotFoundException("Comment not found"));
    }

    /** Loads all authors of the page with a single query. */
    private List<CommentResponse> toResponses(List<Comment> comments) {
        Set<UUID> authorIds = comments.stream().map(Comment::getAuthorId).collect(Collectors.toSet());
        Map<UUID, UserSummary> authors = userRepository.findAllById(authorIds).stream()
                .collect(Collectors.toMap(User::getId, UserSummary::from));

        return comments.stream()
                .map(comment -> CommentResponse.of(comment, authors.get(comment.getAuthorId())))
                .toList();
    }
}