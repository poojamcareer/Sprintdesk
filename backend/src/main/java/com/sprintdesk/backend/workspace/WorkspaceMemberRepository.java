package com.sprintdesk.backend.workspace;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface WorkspaceMemberRepository extends JpaRepository<WorkspaceMember, UUID> {

    @Query("""
            select m from WorkspaceMember m
            join fetch m.workspace
            where m.workspace.id = :workspaceId and m.user.id = :userId
            """)
    Optional<WorkspaceMember> findMembership(@Param("workspaceId") UUID workspaceId,
                                             @Param("userId") UUID userId);

    @Query("""
            select m from WorkspaceMember m
            join fetch m.workspace w
            where m.user.id = :userId
            order by w.name
            """)
    List<WorkspaceMember> findAllByUserId(@Param("userId") UUID userId);

    @Query("""
            select m from WorkspaceMember m
            join fetch m.user
            where m.workspace.id = :workspaceId
            order by m.joinedAt
            """)
    List<WorkspaceMember> findAllByWorkspaceId(@Param("workspaceId") UUID workspaceId);
        @Query("""
            select count(m) > 0 from WorkspaceMember m
            where m.workspace.id = :workspaceId and m.user.email = :email
            """)
    boolean existsByWorkspaceIdAndEmail(@Param("workspaceId") UUID workspaceId,
                                        @Param("email") String email);
 @Query("select m.user.id from WorkspaceMember m where m.workspace.id = :workspaceId")
    List<UUID> findUserIdsByWorkspaceId(@Param("workspaceId") UUID workspaceId);
}