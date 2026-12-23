package com.sprintdesk.backend.issue;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface IssueRepository extends JpaRepository<Issue, UUID> {

    @Query("select i from Issue i where i.projectId = :projectId and i.issueNumber = :number")
    Optional<Issue> findInProject(@Param("projectId") UUID projectId, @Param("number") long number);

    /** One query for the labels of a whole page of issues. Rows are [issueId, label]. */
    @Query("select i.id, l from Issue i join i.labels l where i.id in :ids")
    List<Object[]> findLabelRows(@Param("ids") Collection<UUID> ids);

    /** Used when a member leaves or is removed: their issues become unassigned. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update Issue i set i.assigneeId = null
            where i.assigneeId = :userId
              and i.projectId in (select p.id from Project p where p.workspaceId = :workspaceId)
            """)
    int unassignUserInWorkspace(@Param("userId") UUID userId, @Param("workspaceId") UUID workspaceId);
}