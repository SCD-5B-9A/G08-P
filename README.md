# BugTrack

A desktop application for reporting, assigning, fixing and verifying software bugs, with two-way
synchronization with GitHub Issues.

Course project for Software Construction and Development (5B), NUCES Lahore. Group G08.

## Team

| Name | Roll number |
|---|---|
| Minahil Basalat | 24L-3082 |
| Iman Abid | 24L-0707 |

Instructor: Sir Arslan Asif

## Demo video

DEMO_VIDEO_LINK

## Features

- Three roles: Manager, Developer and QA tester, each with its own permissions.
- Bug lifecycle: New, Assigned, In Progress, Resolved, Verified, Closed, and Reopened when a fix fails. A bug cannot be closed without QA verification.
- Comments and a history of every status change.
- Search and filters by project, status, priority, severity, assignee, source and date. Filters can be saved.
- Reports with counts by status, priority and developer, opened versus closed per week and average resolution time. Export to CSV or save as a serialized snapshot.
- In-app notifications and duplicate bug detection.
- GitHub Issues sync in both directions.

## Tech stack

Java 17, Maven, JavaFX 17 (FXML), MySQL 8, JDBC and Hibernate, Gson, JUnit 5, Mockito, JaCoCo.

## How to run

You need JDK 17, MySQL 8 and Git. Maven is included through `mvnw`.

**1. Clone the repository**
```powershell
git clone https://github.com/SCD-5B-9A/G08-P.git
cd G08-P
```

**2. Create the database** (in a MySQL client, with your own password)
```sql
CREATE DATABASE bugtrack CHARACTER SET utf8mb4;
CREATE USER 'bugtrack_user'@'localhost' IDENTIFIED BY 'choose-a-password';
GRANT ALL PRIVILEGES ON bugtrack.* TO 'bugtrack_user'@'localhost';
USE bugtrack;
SOURCE src/main/resources/db/schema.sql;
```

**3. Create the settings file**
```powershell
Copy-Item bugtrack.local.properties.example bugtrack.local.properties
```
Open `bugtrack.local.properties` and set `db.url`, `db.user`, `db.password`, and `security.secret`
(any random text of 32 or more characters, used to encrypt GitHub tokens). This file is ignored by git.
Do not commit it.

**4. Start the application**
```powershell
.\mvnw.cmd javafx:run
```
On the first start an administrator is created: username `admin`, password `ChangeMe123!`.
Log in, then create a project, a developer and a QA tester, and add them to the project.

**5. Run the tests**
```powershell
.\mvnw.cmd clean verify
```
The tests use an in-memory database, so MySQL is not needed for them.

## GitHub sync

1. Create a personal access token on GitHub with permission to read and write issues on your test repository.
2. Log in as a manager, open **github sync**, enter `owner/repository` and the token, and press **Save link**.
3. Tick **synchronize this project** and press **Sync now**.

The token is stored encrypted. Closing an issue on GitHub moves the bug to Resolved, never to Closed;
only QA can close it.

## Project structure

| Package | Purpose |
|---|---|
| `app` | Start-up and wiring |
| `controller` | JavaFX controllers |
| `service` | Business logic |
| `integration` | GitHub REST adapter |
| `repository` | Hibernate and JDBC data access |
| `domain` | Entities, bug states, strategies |
| `util` | Password hashing, encryption, configuration |

### Design patterns

| Pattern | Where |
|---|---|
| State | `domain.state`: one class per status, each with its own allowed transitions |
| Observer | `BugEventPublisher` with `NotificationListener` and `SyncEventListener` |
| Adapter | `IssueTrackerGateway` and `GitHubRestAdapter` |
| Factory Method | `BugFactory` builds a bug from the report form or from a GitHub issue |
| Strategy | `ExportStrategy` (CSV, serialized), `LabelMappingStrategy`, `DuplicateDetectionStrategy` |

## Known limitations

- Reports and the CSV export contain statistics only, not the filtered bug list.
- One GitHub repository per project, and changes on GitHub are found by polling, not webhooks.