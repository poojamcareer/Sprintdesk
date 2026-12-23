package com.sprintdesk.backend.workspace;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface WorkspaceRepository extends JpaRepository<Workspace, UUID> {

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from Workspace w where w.id = :id")
    int deleteWorkspaceById(@Param("id") UUID id);
}