package com.sprintdesk.backend.project;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProjectRepository extends JpaRepository<Project, UUID> {

    /** Always filters by workspace, so an id from another tenant is simply not found. */
    @Query("select p from Project p where p.id = :id and p.workspaceId = :workspaceId")
    Optional<Project> findInWorkspace(@Param("id") UUID id, @Param("workspaceId") UUID workspaceId);

    @Query("""
            select p from Project p
            where p.workspaceId = :workspaceId and p.archived = :archived
            order by p.name
            """)
    List<Project> findAllInWorkspace(@Param("workspaceId") UUID workspaceId,
                                     @Param("archived") boolean archived);

    boolean existsByWorkspaceIdAndProjectKey(UUID workspaceId, String projectKey);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from Project p where p.id = :id and p.workspaceId = :workspaceId")
    int deleteInWorkspace(@Param("id") UUID id, @Param("workspaceId") UUID workspaceId);
}