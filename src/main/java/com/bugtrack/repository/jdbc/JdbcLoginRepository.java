package com.bugtrack.repository.jdbc;

import com.bugtrack.repository.Credentials;
import com.bugtrack.repository.LoginRepository;
import com.bugtrack.repository.TransactionManager;
import java.util.List;
import java.util.Optional;

/**
 * JDBC implementation of {@link LoginRepository}.
 */
public class JdbcLoginRepository extends JdbcSupport implements LoginRepository {

    /**
     * Creates the repository.
     *
     * @param transactions the transaction manager whose session is used
     */
    public JdbcLoginRepository(TransactionManager transactions) {
        super(transactions);
    }

    @Override
    public Optional<Credentials> findActiveCredentials(String username) {
        if (username == null) {
            return Optional.empty();
        }
        List<Credentials> rows = query(
                "SELECT user_id, password_hash FROM users WHERE username = ? AND is_active = TRUE",
                List.of(username),
                rs -> new Credentials(rs.getInt(1), rs.getString(2)));
        return rows.stream().findFirst();
    }
}