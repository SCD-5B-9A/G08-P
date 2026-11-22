package com.bugtrack.repository.jdbc;

import com.bugtrack.domain.model.Bug;
import com.bugtrack.repository.BugFilter;
import com.bugtrack.repository.BugSearchRepository;
import com.bugtrack.repository.TransactionManager;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * JDBC implementation of {@link BugSearchRepository}. The query finds the matching bug ids with
 * a parameterized statement, then Hibernate loads the bugs.
 */
public class JdbcBugSearchRepository extends JdbcSupport implements BugSearchRepository {

    /**
     * Creates the repository.
     *
     * @param transactions the transaction manager whose session is used
     */
    public JdbcBugSearchRepository(TransactionManager transactions) {
        super(transactions);
    }

    @Override
    public List<Bug> search(BugFilter filter) {
        StringBuilder sql = new StringBuilder("SELECT bug_id FROM bugs WHERE 1 = 1");
        List<Object> params = new ArrayList<>();
        if (filter.projectId() != null) {
            sql.append(" AND project_id = ?");
            params.add(filter.projectId());
        }
        if (filter.status() != null) {
            sql.append(" AND status = ?");
            params.add(filter.status().name());
        }
        if (filter.priority() != null) {
            sql.append(" AND priority = ?");
            params.add(filter.priority().name());
        }
        if (filter.severity() != null) {
            sql.append(" AND severity = ?");
            params.add(filter.severity().name());
        }
        if (filter.assigneeId() != null) {
            sql.append(" AND assignee_id = ?");
            params.add(filter.assigneeId());
        }
        if (filter.source() != null) {
            sql.append(" AND source = ?");
            params.add(filter.source().name());
        }
        if (filter.createdFrom() != null) {
            sql.append(" AND created_at >= ?");
            params.add(Timestamp.valueOf(filter.createdFrom().atStartOfDay()));
        }
        if (filter.createdTo() != null) {
            sql.append(" AND created_at < ?");
            params.add(Timestamp.valueOf(filter.createdTo().plusDays(1).atStartOfDay()));
        }
        if (filter.titleContains() != null && !filter.titleContains().isBlank()) {
            sql.append(" AND LOWER(title) LIKE ? ESCAPE '!'");
            params.add("%" + escapeLike(filter.titleContains().trim().toLowerCase(Locale.ROOT)) + "%");
        }
        sql.append(" ORDER BY created_at DESC, bug_id DESC");

        List<Integer> ids = query(sql.toString(), params, rs -> rs.getInt(1));
        return loadInOrder(ids);
    }

    private List<Bug> loadInOrder(List<Integer> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }
        Map<Integer, Bug> byId = session()
                .createQuery("from Bug b where b.bugId in :ids", Bug.class)
                .setParameterList("ids", ids)
                .getResultList().stream()
                .collect(Collectors.toMap(Bug::getBugId, Function.identity()));
        return ids.stream().map(byId::get).filter(Objects::nonNull).collect(Collectors.toList());
    }

    /** Makes the characters that LIKE treats specially match literally. */
    private static String escapeLike(String text) {
        return text.replace("!", "!!").replace("%", "!%").replace("_", "!_");
    }
}