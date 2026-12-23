package com.sprintdesk.backend.issue;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Repository;

import com.sprintdesk.backend.common.BadRequestException;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.TypedQuery;

/**
 * Dynamic search: a clause is added only when its filter is present, and every value is
 * bound as a parameter (never concatenated), so user input cannot change the query.
 */
@Repository
public class IssueSearch {

    public record Result(List<Issue> items, long total) {
    }

    @PersistenceContext
    private EntityManager entityManager;

    public Result search(UUID projectId, IssueFilter filter, int page, int size,
                         String sort, boolean descending) {
        String orderBy = orderBy(sort, descending);

        StringBuilder where = new StringBuilder(" where i.projectId = :projectId");
        Map<String, Object> params = new HashMap<>();
        params.put("projectId", projectId);

        if (filter.status() != null) {
            where.append(" and i.status = :status");
            params.put("status", filter.status());
        }
        if (filter.priority() != null) {
            where.append(" and i.priority = :priority");
            params.put("priority", filter.priority());
        }
        if (filter.type() != null) {
            where.append(" and i.issueType = :issueType");
            params.put("issueType", filter.type());
        }
        if (filter.unassigned()) {
            where.append(" and i.assigneeId is null");
        } else if (filter.assigneeId() != null) {
            where.append(" and i.assigneeId = :assigneeId");
            params.put("assigneeId", filter.assigneeId());
        }
        if (filter.labelId() != null) {
            where.append(" and i.id in (select x.id from Issue x join x.labels l where l.id = :labelId)");
            params.put("labelId", filter.labelId());
        }
        if (filter.text() != null && !filter.text().isBlank()) {
            where.append(" and (lower(i.title) like :q escape '!' or lower(i.description) like :q escape '!')");
            params.put("q", "%" + escapeLike(filter.text().trim().toLowerCase(Locale.ROOT)) + "%");
        }

        TypedQuery<Long> countQuery =
                entityManager.createQuery("select count(i) from Issue i" + where, Long.class);
        TypedQuery<Issue> dataQuery =
                entityManager.createQuery("select i from Issue i" + where + " order by " + orderBy, Issue.class);

        params.forEach((name, value) -> countQuery.setParameter(name, value));
        params.forEach((name, value) -> dataQuery.setParameter(name, value));
        dataQuery.setFirstResult(page * size);
        dataQuery.setMaxResults(size);

        return new Result(dataQuery.getResultList(), countQuery.getSingleResult());
    }

    private String orderBy(String sort, boolean descending) {
        String column = switch (sort) {
            case "number" -> "i.issueNumber";
            case "createdAt" -> "i.createdAt";
            case "updatedAt" -> "i.updatedAt";
            case "dueDate" -> "i.dueDate";
            default -> throw new BadRequestException("sort must be one of: number, createdAt, updatedAt, dueDate");
        };
        String direction = descending ? "desc" : "asc";

        if (sort.equals("number")) {
            return column + " " + direction;
        }
        String nulls = sort.equals("dueDate") ? " nulls last" : "";
        return column + " " + direction + nulls + ", i.issueNumber " + direction;
    }

    private static String escapeLike(String value) {
        return value.replace("!", "!!").replace("%", "!%").replace("_", "!_");
    }
}