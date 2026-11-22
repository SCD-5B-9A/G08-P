package com.bugtrack.repository.jdbc;

import com.bugtrack.repository.TransactionManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import org.hibernate.Session;

/**
 * Runs parameterized queries on the connection of the current Hibernate transaction.
 */
abstract class JdbcSupport {

    private final TransactionManager transactions;

    JdbcSupport(TransactionManager transactions) {
        this.transactions = transactions;
    }

    /** The session of the running transaction. */
    protected Session session() {
        return transactions.currentSession();
    }

    /**
     * Runs a query. Values are always bound as parameters, never added to the SQL text.
     * Pending Hibernate changes are flushed first so the query sees them.
     */
    protected <T> List<T> query(String sql, List<Object> params, RowMapper<T> mapper) {
        Session session = session();
        session.flush();
        List<T> rows = new ArrayList<>();
        session.doWork(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                for (int i = 0; i < params.size(); i++) {
                    statement.setObject(i + 1, params.get(i));
                }
                try (ResultSet resultSet = statement.executeQuery()) {
                    while (resultSet.next()) {
                        rows.add(mapper.map(resultSet));
                    }
                }
            }
        });
        return rows;
    }

    /** Turns the current row of a result set into an object. */
    @FunctionalInterface
    protected interface RowMapper<T> {
        T map(ResultSet resultSet) throws SQLException;
    }
}