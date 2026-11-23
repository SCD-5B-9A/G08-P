# Handoff: half 1 (core) to half 2 (UI and GitHub sync)

Half 1 is tagged `v0.5-half1`. Build and test everything with `.\mvnw.cmd clean verify`
(tests, 80% coverage gate on service and domain, JavaDoc check).

## What exists

- `util`: PasswordHasher, TokenEncryptor (AES-GCM, for GitHub tokens), DbConfig, SerializedFiles.
- `domain`: entities, the Bug State machine, Observer events, BugFactory (Factory Method),
  label mapping, duplicate detection and export formats (Strategy), BugReport snapshot.
- `repository`: Hibernate repositories plus JDBC login, search and report queries,
  all sharing one transaction through TransactionManager.
- `service`: AuthService, UserService, ProjectService, BugService, NotificationService,
  ReportService, SettingsService.
- `integration.gateway`: the contracts to implement for GitHub (RepositoryRef, GatewayException,
  IssueReader, IssueWriter, IssueTrackerGateway).

## Wiring (composition root)

1. `HibernateBootstrap.build(DbConfig.load())` gives the SessionFactory; wrap it in `new TransactionManager(sessionFactory)`.
2. Create each repository with the TransactionManager (Hibernate*Repository, Jdbc*Repository).
3. Create one `BugEventPublisher`, subscribe `new NotificationListener(notificationRepository)`.
4. Create the services with constructor injection (see each constructor's JavaDoc).
5. `UserService.createInitialAdminIfNoUsers(...)` on start-up so the first login is possible.

## Rules the UI must respect

- Services take the acting user as the first argument: pass `authService.requireCurrentUser()`.
- Permission and state rules are enforced in the domain and services. Catch `PermissionDeniedException`,
  `IllegalTransitionException`, `NotFoundException`, `DuplicateException`, `AuthenticationException`
  and show their messages; do not re-implement the rules in controllers.
- Use the `Action` enum (`user.canPerform(...)`) only to hide or disable controls.
- Never log or show tokens or password hashes. `RepositoryRef.toString()` already hides the token.

## For the GitHub sync (half 2)

- Subscribe a listener to the `BugEventPublisher`. Use `afterCommit` (not `onBugEvent`) to queue pushes,
  so nothing is pushed for a change that was rolled back.
- Ignore events whose origin is `GITHUB`, otherwise a pulled change is pushed straight back.
- Pulled issues become bugs with `BugFactory.createFromGitHubIssue`; pulled status changes use
  `Bug.changeStatusFromGitHub`; pulled comments use `Bug.addGitHubComment` (check
  `BugRepository.hasGitHubComment` first so polling never duplicates a comment).
- Tables `sync_queue`, `sync_log`, `github_links` and the matching repositories already exist.
- Linking a project to a repository (token encrypted with `TokenEncryptor`) still needs a small
  service; `GitHubLinkRepository` is ready for it.

## Still to do in half 2

JavaFX screens for FR-1 to FR-24, `GitHubRestAdapter` (Adapter pattern), `GitHubSyncService`,
polling, retry queue, sync log screen, notification UI, final README and coverage report.