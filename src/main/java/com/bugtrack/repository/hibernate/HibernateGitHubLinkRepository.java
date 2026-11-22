package com.bugtrack.repository.hibernate;

import com.bugtrack.domain.model.GitHubLink;
import com.bugtrack.repository.GitHubLinkRepository;
import com.bugtrack.repository.TransactionManager;
import java.util.List;
import java.util.Optional;

/**
 * Hibernate implementation of {@link GitHubLinkRepository}.
 */
public class HibernateGitHubLinkRepository extends HibernateRepositorySupport implements GitHubLinkRepository {

    /**
     * Creates the repository.
     *
     * @param transactions the transaction manager whose session is used
     */
    public HibernateGitHubLinkRepository(TransactionManager transactions) {
        super(transactions);
    }

    @Override
    public GitHubLink save(GitHubLink link) {
        return saveOrMerge(link, link.getLinkId());
    }

    @Override
    public Optional<GitHubLink> findByProject(int projectId) {
        return session().createQuery("from GitHubLink l where l.project.projectId = :id", GitHubLink.class)
                .setParameter("id", projectId)
                .uniqueResultOptional();
    }

    @Override
    public List<GitHubLink> findAllSyncEnabled() {
        return session().createQuery(
                        "from GitHubLink l where l.syncEnabled = true and l.project.archived = false "
                                + "order by l.linkId", GitHubLink.class)
                .getResultList();
    }

    @Override
    public void delete(GitHubLink link) {
        session().remove(session().contains(link) ? link : session().merge(link));
    }
}