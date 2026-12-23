package com.sprintdesk.backend.invitation;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface InvitationRepository extends JpaRepository<Invitation, UUID> {

    @Query("select i from Invitation i join fetch i.workspace where i.tokenHash = :hash")
    Optional<Invitation> findByTokenHashWithWorkspace(@Param("hash") String hash);

    /** Always filters by workspace, so an id from another tenant simply is not found. */
    @Query("select i from Invitation i where i.id = :id and i.workspace.id = :workspaceId")
    Optional<Invitation> findInWorkspace(@Param("id") UUID id, @Param("workspaceId") UUID workspaceId);

    @Query("""
            select i from Invitation i
            where i.workspace.id = :workspaceId and i.email = :email and i.status = :status
            """)
    Optional<Invitation> findByEmailAndStatus(@Param("workspaceId") UUID workspaceId,
                                              @Param("email") String email,
                                              @Param("status") InvitationStatus status);

    @Query("""
            select i from Invitation i
            where i.workspace.id = :workspaceId and i.status = :status
            order by i.createdAt desc
            """)
    List<Invitation> findAllByStatus(@Param("workspaceId") UUID workspaceId,
                                     @Param("status") InvitationStatus status);
}