package com.bugtrack.repository.hibernate;

import com.bugtrack.domain.model.Project;
import com.bugtrack.domain.model.User;
import com.bugtrack.repository.ProjectRepository;
import com.bugtrack.repository.TransactionManager;
import java.util.List;
import java.util.Optional;

/**
 * Hibernate implementation of {@link ProjectRepository}.
 */
public class HibernateProjectRepository extends HibernateRepositorySupport implements ProjectRepository {

    /**
     * Creates the repository.
     *
     * @param transactions the transaction manager whose session is used
     */
    public HibernateProjectRepository(TransactionManager transactions) {
        super(transactions);
    }

    @Override
    public Project save(Project project) {
        return saveOrMerge(project, project.getProjectId());
    }

    @Override
    public Optional<Project> findById(int id) {
        return Optional.ofNullable(session().get(Project.class, id));
    }

    @Override
    public Optional<Project> findByName(String name) {
        return session().createQuery("from Project p where p.name = :name", Project.class)
                .setParameter("name", name)
                .uniqueResultOptional();
    }

    @Override
    public List<Project> findAll() {
        return session().createQuery("from Project p order by p.name", Project.class).getResultList();
    }

    @Override
    public List<Project> findActive() {
        return session().createQuery("from Project p where p.archived = false order by p.name", Project.class)
                .getResultList();
    }

    @Override
    public List<Project> findForUser(int userId) {
        return session().createQuery(
                        "select p from Project p join p.members m "
                                + "where m.userId = :id and p.archived = false order by p.name", Project.class)
                .setParameter("id", userId)
                .getResultList();
    }

    @Override
    public List<User> findMembers(int projectId) {
        return session().createQuery(
                        "select m from Project p join p.members m "
                                + "where p.projectId = :id order by m.fullName", User.class)
                .setParameter("id", projectId)
                .getResultList();
    }
}