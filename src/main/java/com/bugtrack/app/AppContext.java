package com.bugtrack.app;

import com.bugtrack.domain.factory.BugFactory;
import com.bugtrack.domain.observer.BugEventPublisher;
import com.bugtrack.domain.strategy.DefaultLabelMapping;
import com.bugtrack.domain.strategy.DuplicateDetectionStrategy;
import com.bugtrack.domain.strategy.LabelMappingStrategy;
import com.bugtrack.domain.strategy.TitleSimilarityStrategy;
import com.bugtrack.integration.gateway.IssueTrackerGateway;
import com.bugtrack.integration.github.GitHubRestAdapter;
import com.bugtrack.repository.BugRepository;
import com.bugtrack.repository.BugSearchRepository;
import com.bugtrack.repository.GitHubLinkRepository;
import com.bugtrack.repository.LoginRepository;
import com.bugtrack.repository.NotificationRepository;
import com.bugtrack.repository.ProjectRepository;
import com.bugtrack.repository.ReportRepository;
import com.bugtrack.repository.SyncLogRepository;
import com.bugtrack.repository.SyncQueueRepository;
import com.bugtrack.repository.TransactionManager;
import com.bugtrack.repository.UserRepository;
import com.bugtrack.repository.hibernate.HibernateBootstrap;
import com.bugtrack.repository.hibernate.HibernateBugRepository;
import com.bugtrack.repository.hibernate.HibernateGitHubLinkRepository;
import com.bugtrack.repository.hibernate.HibernateNotificationRepository;
import com.bugtrack.repository.hibernate.HibernateProjectRepository;
import com.bugtrack.repository.hibernate.HibernateSyncLogRepository;
import com.bugtrack.repository.hibernate.HibernateSyncQueueRepository;
import com.bugtrack.repository.hibernate.HibernateUserRepository;
import com.bugtrack.repository.jdbc.JdbcBugSearchRepository;
import com.bugtrack.repository.jdbc.JdbcLoginRepository;
import com.bugtrack.repository.jdbc.JdbcReportRepository;
import com.bugtrack.service.auth.AuthService;
import com.bugtrack.service.auth.UserService;
import com.bugtrack.service.bug.BugService;
import com.bugtrack.service.notification.NotificationListener;
import com.bugtrack.service.notification.NotificationService;
import com.bugtrack.service.project.ProjectService;
import com.bugtrack.service.report.ReportService;
import com.bugtrack.service.settings.SettingsService;
import com.bugtrack.service.sync.GitHubChangePuller;
import com.bugtrack.service.sync.GitHubIssueImporter;
import com.bugtrack.service.sync.GitHubLinkService;
import com.bugtrack.service.sync.GitHubSyncService;
import com.bugtrack.service.sync.SyncEventListener;
import com.bugtrack.service.sync.SyncQueueProcessor;
import com.bugtrack.util.DbConfig;
import com.bugtrack.util.PasswordHasher;
import com.bugtrack.util.TokenEncryptor;
import java.nio.file.Path;
import org.hibernate.SessionFactory;
import com.bugtrack.service.sync.SyncScheduler;

/**
 * The composition root. It builds every repository, listener and service once and connects
 * them through constructor injection, so no other class creates its own dependencies. The user
 * interface only asks this class for the services it needs.
 */
public final class AppContext implements AutoCloseable {

    /** Username of the administrator created when the database has no users yet. */
    static final String INITIAL_ADMIN_USERNAME = "admin";

    /** Password of that administrator; it should be changed after the first login. */
    static final String INITIAL_ADMIN_PASSWORD = "ChangeMe123!";

    /** Full name of that administrator. */
    static final String INITIAL_ADMIN_NAME = "Administrator";

    private final SessionFactory sessionFactory;
    private final TokenEncryptor tokenEncryptor;
    private final TransactionManager transactions;
    private final BugEventPublisher publisher;
    private final AuthService authService;
    private final UserService userService;
    private final ProjectService projectService;
    private final BugService bugService;
    private final NotificationService notificationService;
    private final ReportService reportService;
    private final SettingsService settingsService;
    private final GitHubLinkService gitHubLinkService;
    private final GitHubSyncService gitHubSyncService;
    private final SyncScheduler syncScheduler;

    private AppContext(SessionFactory sessionFactory, TokenEncryptor tokenEncryptor,
                       Path settingsDirectory) {
        this.sessionFactory = sessionFactory;
        this.tokenEncryptor = tokenEncryptor;
        this.transactions = new TransactionManager(sessionFactory);

        UserRepository users = new HibernateUserRepository(transactions);
        ProjectRepository projects = new HibernateProjectRepository(transactions);
        BugRepository bugs = new HibernateBugRepository(transactions);
        NotificationRepository notifications = new HibernateNotificationRepository(transactions);
        LoginRepository logins = new JdbcLoginRepository(transactions);
        BugSearchRepository search = new JdbcBugSearchRepository(transactions);
        ReportRepository reports = new JdbcReportRepository(transactions);
        GitHubLinkRepository gitHubLinks = new HibernateGitHubLinkRepository(transactions);
        SyncQueueRepository syncQueue = new HibernateSyncQueueRepository(transactions);
        SyncLogRepository syncLog = new HibernateSyncLogRepository(transactions);

        PasswordHasher hasher = new PasswordHasher();
        LabelMappingStrategy labelMapping = new DefaultLabelMapping();
        BugFactory factory = new BugFactory(labelMapping);
        DuplicateDetectionStrategy duplicateDetection = new TitleSimilarityStrategy();

        this.publisher = new BugEventPublisher();
        this.publisher.subscribe(new NotificationListener(notifications));
        this.publisher.subscribe(new SyncEventListener(transactions, gitHubLinks, bugs, syncQueue, syncLog));

        this.authService = new AuthService(transactions, logins, users, hasher);
        this.userService = new UserService(transactions, users, bugs, hasher);
        this.projectService = new ProjectService(transactions, projects, users);
        this.bugService = new BugService(transactions, bugs, search, projects, users, factory,
                duplicateDetection, publisher);
        this.notificationService = new NotificationService(transactions, notifications);
        this.reportService = new ReportService(transactions, reports, projects, search);
        this.settingsService = new SettingsService(settingsDirectory);
        this.gitHubLinkService = new GitHubLinkService(transactions, gitHubLinks, projects, tokenEncryptor);

        IssueTrackerGateway gateway = new GitHubRestAdapter();
        GitHubIssueImporter importer = new GitHubIssueImporter(transactions, bugs, projects, syncLog,
                factory, duplicateDetection, publisher);
        GitHubChangePuller puller = new GitHubChangePuller(transactions, gateway, bugs, syncLog, publisher);
        SyncQueueProcessor processor = new SyncQueueProcessor(transactions, gateway, bugs, syncQueue,
                syncLog, labelMapping);
        this.gitHubSyncService = new GitHubSyncService(transactions, gitHubLinkService, gateway, gitHubLinks,
                syncQueue, syncLog, bugs, importer, puller, processor);
        this.syncScheduler = new SyncScheduler(gitHubSyncService, transactions, gitHubLinks);

        userService.createInitialAdminIfNoUsers(
                INITIAL_ADMIN_USERNAME, INITIAL_ADMIN_PASSWORD, INITIAL_ADMIN_NAME);
    }

    /**
     * Connects to the configured database and wires the application.
     *
     * @param config            the database settings and the application secret
     * @param settingsDirectory the folder that holds each user's settings file
     * @return the running context; close it when the application ends
     */
    public static AppContext start(DbConfig config, Path settingsDirectory) {
        SessionFactory sessionFactory = HibernateBootstrap.build(config);
        try {
            return create(sessionFactory, new TokenEncryptor(config.getSecret()), settingsDirectory);
        } catch (RuntimeException e) {
            sessionFactory.close();
            throw e;
        }
    }

    /**
     * Wires the application on an existing database connection, which lets tests use H2.
     *
     * @param sessionFactory    the Hibernate session factory
     * @param tokenEncryptor    the encryptor for GitHub tokens
     * @param settingsDirectory the folder that holds each user's settings file
     * @return the wired context
     */
    public static AppContext create(SessionFactory sessionFactory, TokenEncryptor tokenEncryptor,
                                    Path settingsDirectory) {
        return new AppContext(sessionFactory, tokenEncryptor, settingsDirectory);
    }

    /** {@return the folder where settings are kept by default, inside the user's home folder} */
    public static Path defaultSettingsDirectory() {
        return Path.of(System.getProperty("user.home"), ".bugtrack");
    }

    /** {@return the transaction manager shared by every service} */
    public TransactionManager transactions() {
        return transactions;
    }

    /** {@return the encryptor that protects GitHub tokens} */
    public TokenEncryptor tokenEncryptor() {
        return tokenEncryptor;
    }

    /** {@return the publisher that tells listeners what happened to a bug} */
    public BugEventPublisher publisher() {
        return publisher;
    }

    /** {@return the login and current-user service} */
    public AuthService authService() {
        return authService;
    }

    /** {@return the user account service} */
    public UserService userService() {
        return userService;
    }

    /** {@return the project service} */
    public ProjectService projectService() {
        return projectService;
    }

    /** {@return the bug lifecycle service} */
    public BugService bugService() {
        return bugService;
    }

    /** {@return the in-app notification service} */
    public NotificationService notificationService() {
        return notificationService;
    }

    /** {@return the report service} */
    public ReportService reportService() {
        return reportService;
    }

    /** {@return the settings service} */
    public SettingsService settingsService() {
        return settingsService;
    }

    /** {@return the service that links projects to GitHub repositories} */
    public GitHubLinkService gitHubLinkService() {
        return gitHubLinkService;
    }

    /** {@return the service that synchronizes bugs with GitHub issues} */
    public GitHubSyncService gitHubSyncService() {
        return gitHubSyncService;
    }
    /** {@return the background poller; the user interface starts it after login} */
    public SyncScheduler syncScheduler() {
        return syncScheduler;
    }

    /** Releases the database connections. It is safe to call more than once. */
    @Override
    public void close() {
        syncScheduler.close();
        if (sessionFactory.isOpen()) {
            sessionFactory.close();
        }
    }
}