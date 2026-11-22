package com.bugtrack.repository.jdbc;

import com.bugtrack.domain.model.BugStatus;
import com.bugtrack.domain.model.Priority;
import com.bugtrack.repository.ReportRepository;
import com.bugtrack.repository.TransactionManager;
import com.bugtrack.repository.TrendPoint;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * JDBC implementation of {@link ReportRepository}.
 */
public class JdbcReportRepository extends JdbcSupport implements ReportRepository {

    /**
     * Creates the repository.
     *
     * @param transactions the transaction manager whose session is used
     */
    public JdbcReportRepository(TransactionManager transactions) {
        super(transactions);
    }

    @Override
    public Map<BugStatus, Long> countByStatus(Integer projectId) {
        List<Object> params = new ArrayList<>();
        String sql = "SELECT status, COUNT(*) FROM bugs"
                + projectClause(projectId, params, " WHERE", "project_id") + " GROUP BY status";
        Map<BugStatus, Long> result = new EnumMap<>(BugStatus.class);
        for (BugStatus status : BugStatus.values()) {
            result.put(status, 0L);
        }
        for (CountRow row : query(sql, params, rs -> new CountRow(rs.getString(1), rs.getLong(2)))) {
            result.put(BugStatus.valueOf(row.key()), row.count());
        }
        return result;
    }

    @Override
    public Map<Priority, Long> countByPriority(Integer projectId) {
        List<Object> params = new ArrayList<>();
        String sql = "SELECT priority, COUNT(*) FROM bugs WHERE priority IS NOT NULL"
                + projectClause(projectId, params, " AND", "project_id") + " GROUP BY priority";
        Map<Priority, Long> result = new EnumMap<>(Priority.class);
        for (Priority priority : Priority.values()) {
            result.put(priority, 0L);
        }
        for (CountRow row : query(sql, params, rs -> new CountRow(rs.getString(1), rs.getLong(2)))) {
            result.put(Priority.valueOf(row.key()), row.count());
        }
        return result;
    }

    @Override
    public Map<String, Long> countByDeveloper(Integer projectId) {
        List<Object> params = new ArrayList<>();
        String sql = "SELECT u.full_name, COUNT(*) FROM bugs b JOIN users u ON b.assignee_id = u.user_id"
                + projectClause(projectId, params, " WHERE", "b.project_id")
                + " GROUP BY u.user_id, u.full_name ORDER BY COUNT(*) DESC, u.full_name";
        Map<String, Long> result = new LinkedHashMap<>();
        for (CountRow row : query(sql, params, rs -> new CountRow(rs.getString(1), rs.getLong(2)))) {
            result.merge(row.key(), row.count(), Long::sum);
        }
        return result;
    }

    @Override
    public List<TrendPoint> openVersusClosedTrend(Integer projectId) {
        Map<LocalDate, long[]> days = new TreeMap<>();

        List<Object> openedParams = new ArrayList<>();
        String openedSql = "SELECT CAST(created_at AS DATE), COUNT(*) FROM bugs"
                + projectClause(projectId, openedParams, " WHERE", "project_id")
                + " GROUP BY CAST(created_at AS DATE)";
        for (DateCount row : query(openedSql, openedParams,
                rs -> new DateCount(rs.getDate(1).toLocalDate(), rs.getLong(2)))) {
            days.computeIfAbsent(row.date(), day -> new long[2])[0] = row.count();
        }

        List<Object> closedParams = new ArrayList<>();
        String closedSql = "SELECT CAST(closed_at AS DATE), COUNT(*) FROM bugs WHERE closed_at IS NOT NULL"
                + projectClause(projectId, closedParams, " AND", "project_id")
                + " GROUP BY CAST(closed_at AS DATE)";
        for (DateCount row : query(closedSql, closedParams,
                rs -> new DateCount(rs.getDate(1).toLocalDate(), rs.getLong(2)))) {
            days.computeIfAbsent(row.date(), day -> new long[2])[1] = row.count();
        }

        return days.entrySet().stream()
                .map(entry -> new TrendPoint(entry.getKey(), entry.getValue()[0], entry.getValue()[1]))
                .collect(Collectors.toList());
    }

    @Override
    public Optional<Duration> averageResolutionTime(Integer projectId) {
        List<Object> params = new ArrayList<>();
        String sql = "SELECT created_at, closed_at FROM bugs WHERE closed_at IS NOT NULL"
                + projectClause(projectId, params, " AND", "project_id");
        List<Duration> durations = query(sql, params, rs -> Duration.between(
                rs.getTimestamp(1).toLocalDateTime(), rs.getTimestamp(2).toLocalDateTime()));
        if (durations.isEmpty()) {
            return Optional.empty();
        }
        long totalSeconds = durations.stream().mapToLong(Duration::getSeconds).sum();
        return Optional.of(Duration.ofSeconds(totalSeconds / durations.size()));
    }

    /** Adds the optional project condition and its parameter. Only fixed text is put in the SQL. */
    private static String projectClause(Integer projectId, List<Object> params, String keyword, String column) {
        if (projectId == null) {
            return "";
        }
        params.add(projectId);
        return keyword + " " + column + " = ?";
    }

    private record CountRow(String key, long count) {
    }

    private record DateCount(LocalDate date, long count) {
    }
}