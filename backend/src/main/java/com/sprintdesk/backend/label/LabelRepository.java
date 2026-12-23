package com.sprintdesk.backend.label;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface LabelRepository extends JpaRepository<Label, UUID> {

    @Query("select l from Label l where l.id = :id and l.workspaceId = :workspaceId")
    Optional<Label> findInWorkspace(@Param("id") UUID id, @Param("workspaceId") UUID workspaceId);

    @Query("select l from Label l where l.workspaceId = :workspaceId order by lower(l.name)")
    List<Label> findAllInWorkspace(@Param("workspaceId") UUID workspaceId);

    @Query("select l from Label l where l.workspaceId = :workspaceId and l.id in :ids")
    List<Label> findAllInWorkspaceByIds(@Param("workspaceId") UUID workspaceId,
                                        @Param("ids") Collection<UUID> ids);

    @Query("select count(l) > 0 from Label l where l.workspaceId = :workspaceId and lower(l.name) = :name")
    boolean nameTaken(@Param("workspaceId") UUID workspaceId, @Param("name") String lowerCaseName);

    @Query("""
            select count(l) > 0 from Label l
            where l.workspaceId = :workspaceId and lower(l.name) = :name and l.id <> :excludeId
            """)
    boolean nameTakenByAnother(@Param("workspaceId") UUID workspaceId,
                               @Param("name") String lowerCaseName,
                               @Param("excludeId") UUID excludeId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from Label l where l.id = :id and l.workspaceId = :workspaceId")
    int deleteInWorkspace(@Param("id") UUID id, @Param("workspaceId") UUID workspaceId);
}