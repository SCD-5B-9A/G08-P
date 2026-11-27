# G08-P
# BugTrack

**Bug Tracking and Issue Management System.** A Java desktop application for reporting, assigning,
resolving and verifying software bugs, with two-way synchronization with GitHub Issues.

Project for *Software Construction and Development*, NUCES Lahore (Department of Computer Science).
Instructor: **Sir Arslan Asif**, who is credited with the idea.
Team: **Minahil Basalat** (24L-3082) and **Iman Abid** (24L-0707).

## What it does

- **Three roles.** Managers (administrators) manage projects, users, priorities, assignments, reports and
  the GitHub link. Developers fix bugs and record the resolution. QA testers report bugs, verify fixes,
  close bugs and reopen them with a reason.
- **An enforced lifecycle.** New, Assigned, In Progress, Resolved (Ready for QA), Verified, Closed, with
  Reopened if a fix fails. A bug can never be closed without QA verification.
- **History.** A comment thread and an audit trail of every status change.
- **Search and filters** by project, status, priority, severity, assignee, source and date. A filter can
  be saved and is restored on the next launch.
- **Reports.** Counts by status, priority and developer, opened versus closed per week and the average
  resolution time. Reports export to CSV and can be saved as a serialized snapshot and opened again.
- **Also.** In-app notifications, duplicate detection by title similarity (also for imported GitHub
  issues) and saved interface settings.
- **GitHub Issues sync.** New issues become bugs, bugs can be pushed as issues, status changes and
  comments sync both ways, and BugTrack never lets GitHub close a bug behind QA's back.

## Technology

Java 17, Maven (wrapper included), JavaFX 17 with FXML, MySQL 8 (H2 in memory for tests), JDBC and
Hibernate sharing one transaction, JDK `HttpClient` and Gson, Java serialization, JUnit 5, Mockito,
JaCoCo and JavaDoc. No Spring, no Lombok, no webhooks.

## Requirements

- JDK 17 (`java -version` must say 17)
- MySQL 8 running locally
- Git

## Setup

### 1. Get the code
```powershell
git clone https://github.com/SCD-5B-9A/G08-P.git
cd G08-P
```

### 2. Create the database
In a MySQL client (use your own password):
```sql
CREATE DATABASE bugtrack CHARACTER SET utf8mb4;
CREATE USER 'bugtrack_user'@'localhost' IDENTIFIED BY 'choose-a-password';
GRANT ALL PRIVILEGES ON bugtrack.* TO 'bugtrack_user'@'localhost';
USE bugtrack;
SOURCE src/main/resources/db/schema.sql;
```
The schema creates 11 tables: users, projects, project_members, bugs, comments, resolutions,
status_history, notifications, github_links, sync_queue and sync_log.

*Upgrading an older database:* if your `bugs` table was created before the GitHub sync work, run
`ALTER TABLE bugs ADD COLUMN github_issue_open BOOLEAN NULL AFTER github_issue_url;`

### 3. Create your local settings
```powershell
Copy-Item bugtrack.local.properties.example bugtrack.local.properties
```
Edit the new file: `db.url` (the address of your database), `db.user`, `db.password`, and
`security.secret` (a long random text, 32 or more characters, used to encrypt GitHub tokens).
This file is git-ignored; never commit it. Do not change the secret later, or stored tokens can no
longer be decrypted.

### 4. Run
```powershell
.\mvnw.cmd javafx:run
```
On the first start the application creates an administrator: **`admin` / `ChangeMe123!`**.
Log in, then create projects and users (a developer and a QA tester), and add them to a project.

## Using BugTrack

| Role | Can do |
|---|---|
| Manager | Create/edit/archive projects and members, manage users and roles, assign developers, set priority, link a project to GitHub, push bugs, run "Sync now", reports and exports |
| QA tester | Report bugs (with severity), verify fixes, close bugs, reopen with a reason, comment |
| Developer | Start work, record root cause, fix and components, submit for QA, comment |

The sidebar only shows the screens that the logged-in role may use. Every rule is also enforced in the
service layer, so hiding a button is never the only protection.

## GitHub integration

1. Create a GitHub **personal access token**: fine-grained with *Issues: read and write* on the test
   repository (metadata read is added automatically), or a classic token with `repo` (private) or
   `public_repo` (public).
2. As a manager open **github sync**, enter `owner/repository` and the token once, and press **Save link**.
   The token is stored encrypted, is never logged and is never serialized.
3. Tick **synchronize this project**, choose a poll interval, and use **Sync now** at any time.

| Event | In BugTrack | On GitHub |
|---|---|---|
| Issue opened | New bug created and linked | none |
| Bug pushed (manually or automatically) | Bug linked to the issue | Issue opened |
| Assigned, In Progress or Resolved | Status and history updated | Labels and a comment updated |
| QA verifies and closes | Verified, then Closed | Issue closed |
| QA reopens with a reason | Reopened | Issue reopened with a comment |
| Issue closed on GitHub | Resolved (Ready for QA), never Closed | none |
| Issue reopened on GitHub | Reopened | none |
| Comment on either side | Added to the thread | Added to the issue |

Pull requests are skipped. Updates that fail are kept in a retry queue and retried on the next poll
(5 attempts for temporary errors, none for permanent ones); every run is written to the sync log.
Changes made by BugTrack are never imported back.

## Architecture

```
view (FXML + theme.css) -> controller -> service -> integration (GitHub) -> repository -> domain
                                                    util is used by all layers
```

| Package | Responsibility |
|---|---|
| `com.bugtrack.app` | Start-up and the composition root (`AppContext`) that wires everything by constructor injection |
| `com.bugtrack.view` (resources) | FXML screens, the single stylesheet `theme.css`, bundled fonts |
| `com.bugtrack.controller` | JavaFX controllers; they only call services |
| `com.bugtrack.service` | Use cases: auth, users, projects, bugs, reports, settings, notifications, GitHub link and sync |
| `com.bugtrack.integration` | The issue gateway contract and the GitHub REST adapter |
| `com.bugtrack.repository` | Hibernate and JDBC repositories, transactions, schema |
| `com.bugtrack.domain` | Entities, lifecycle states, events, factory, strategies, report snapshot |
| `com.bugtrack.util` | Password hashing, token encryption, configuration, safe serialization |

### Design patterns

| Pattern | Where |
|---|---|
| State | `domain.state`: one class per bug status; each defines its own allowed transitions |
| Observer | `BugEventPublisher` with `NotificationListener` and `SyncEventListener` |
| Adapter | `IssueTrackerGateway` and `GitHubRestAdapter` |
| Factory Method | `BugFactory` builds a bug from the report form or from a GitHub issue |
| Strategy | `ExportStrategy` (CSV, serialized), `LabelMappingStrategy`, `DuplicateDetectionStrategy` |

SOLID in practice: each service has one job (SRP); new states, strategies or adapters are new classes
(OCP, LSP: the mock gateway replaces the adapter); small interfaces such as `IssueReader` and
`IssueWriter` (ISP); services depend on interfaces injected through constructors (DIP).

## Testing and quality

```powershell
.\mvnw.cmd clean verify
```
This compiles, runs every test, generates and checks the JavaDoc, and enforces **80% line coverage on the
`service` and `domain` packages** (JaCoCo). Tests use H2 in memory, so neither MySQL nor the internet is
needed. GitHub synchronization is tested offline against `MockIssueTrackerGateway`, and the REST adapter
against a local fake HTTP server.

- Coverage report: `target\site\jacoco\index.html`
- JavaDoc: `target\site\apidocs\index.html`

## Known limitations

- A report snapshot and the CSV export contain statistics only, not the filtered bug list.
- BugTrack owns the labels of an issue it is linked to (it replaces them with severity and status labels).
- One GitHub repository per project; GitHub changes are found by polling, not webhooks.
- A crash between saving a bug change and queueing its push can lose that one push.

## Credits and licenses

Fonts: Outfit, DM Mono and Instrument Serif, all under the SIL Open Font License.