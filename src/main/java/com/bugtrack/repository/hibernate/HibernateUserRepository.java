package com.bugtrack.repository.hibernate;

import com.bugtrack.domain.model.Role;
import com.bugtrack.domain.model.User;
import com.bugtrack.repository.TransactionManager;
import com.bugtrack.repository.UserRepository;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Hibernate implementation of {@link UserRepository}.
 */
public class HibernateUserRepository extends HibernateRepositorySupport implements UserRepository {

    /**
     * Creates the repository.
     *
     * @param transactions the transaction manager whose session is used
     */
    public HibernateUserRepository(TransactionManager transactions) {
        super(transactions);
    }

    @Override
    public User save(User user) {
        return saveOrMerge(user, user.getUserId());
    }

    @Override
    public Optional<User> findById(int id) {
        return Optional.ofNullable(session().get(User.class, id));
    }

    @Override
    public Optional<User> findByUsername(String username) {
        return session().createQuery("from User u where u.username = :name", User.class)
                .setParameter("name", username)
                .uniqueResultOptional();
    }

    @Override
    public boolean existsByUsername(String username) {
        return findByUsername(username).isPresent();
    }

    @Override
    public List<User> findAll() {
        return session().createQuery("from User u order by u.fullName", User.class).getResultList();
    }

    @Override
    public List<User> findByRole(Role role) {
        return findAll().stream()
                .filter(user -> user.getRole() == role)
                .collect(Collectors.toList());
    }

    @Override
    public void changeRole(int userId, Role newRole) {
        User existing = session().get(User.class, userId);
        if (existing == null) {
            throw new IllegalArgumentException("No user with id " + userId);
        }
        session().flush();
        session().evict(existing);
        session().createNativeQuery("UPDATE users SET role = :role WHERE user_id = :id")
                .setParameter("role", newRole.name())
                .setParameter("id", userId)
                .executeUpdate();
    }
}