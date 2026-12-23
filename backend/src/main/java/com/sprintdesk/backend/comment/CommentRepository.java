package com.sprintdesk.backend.comment;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CommentRepository extends JpaRepository<Comment, UUID> {

    /** Always filters by issue, so a comment id from another issue is simply not found. */
    @Query("select c from Comment c where c.id = :id and c.issueId = :issueId")
    Optional<Comment> findInIssue(@Param("id") UUID id, @Param("issueId") UUID issueId);

    Page<Comment> findByIssueId(UUID issueId, Pageable pageable);
}