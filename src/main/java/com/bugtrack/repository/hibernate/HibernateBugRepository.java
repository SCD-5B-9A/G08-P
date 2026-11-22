package com.bugtrack.repository.hibernate;

import com.bugtrack.domain.model.Bug;
import com.bugtrack.domain.model.BugStatus;
import com.bugtrack.repository.BugRepository;
import com.bugtrack.repository.TransactionManager;
import java.util.List;
import java.util.Optional;

/**
 * Hibernate implementation of {@link BugRepository}.
 */
public class HibernateBugRepository extends HibernateRepositorySupport implements BugRepository {

    private static final String NEWEST_FIRST = " order by b.createdAt desc, b.bugId desc";

    /**
     * Creates the repository.
     *
     * @param transactions the transaction manager whose session is used
     */
    public HibernateBugRepository(TransactionManager transactions) {
        super(transactions);
    }

    @Override
    public Bug save(Bug bug) {
        return saveOrMerge(bug, bug.getBugId());
    }

    @Override
    public Optional<Bug> findById(int id) {
        return Optional.ofNullable(session().get(Bug.class, id));
    }

    @Override
    public Optional<Bug> findByIdWithDetails(int id) {
        Optional<Bug> bug = findById(id);
        bug.ifPresent(found -> {
            found.getComments().size();
            found.getStatusHistory().size();
            found.getResolutions().size();
        });
        return bug;
    }

    @Override
    public List<Bug> findByProject(int projectId) {
        return session().createQuery("from Bug b where b.project.projectId = :id" + NEWEST_FIRST, Bug.class)
                .setParameter("id", projectId)
                .getResultList();
    }

    @Override
    public List<Bug> findOpenByProject(int projectId) {
        return session().createQuery(
                        "from Bug b where b.project.projectId = :id and b.status <> :closed" + NEWEST_FIRST,
                        Bug.class)
                .setParameter("id", projectId)
                .setParameter("closed", BugStatus.CLOSED)
                .getResultList();
    }

    @Override
    public List<Bug> findByAssignee(int userId) {
        return session().createQuery("from Bug b where b.assignee.userId = :id" + NEWEST_FIRST, Bug.class)
                .setParameter("id", userId)
                .getResultList();
    }

    @Override
    public Optional<Bug> findByGitHubIssue(int projectId, int issueNumber) {
        return session().createQuery(
                        "from Bug b where b.project.projectId = :project and b.githubIssueNumber = :number",
                        Bug.class)
                .setParameter("project", projectId)
                .setParameter("number", issueNumber)
                .uniqueResultOptional();
    }

    @Override
    public List<Bug> findLinkedToGitHub(int projectId) {
        return session().createQuery(
                        "from Bug b where b.project.projectId = :id and b.githubIssueNumber is not null"
                                + NEWEST_FIRST, Bug.class)
                .setParameter("id", projectId)
                .getResultList();
    }

    @Override
    public boolean hasGitHubComment(int bugId, long githubCommentId) {
        Long count = session().createQuery(
                        "select count(c) from Comment c where c.bug.bugId = :bug and c.githubCommentId = :comment",
                        Long.class)
                .setParameter("bug", bugId)
                .setParameter("comment", githubCommentId)
                .getSingleResult();
        return count > 0;
    }
}