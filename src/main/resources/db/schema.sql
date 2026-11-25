-- BugTrack database schema (MySQL 8).
-- Run against an empty database named "bugtrack".

CREATE TABLE IF NOT EXISTS users (
                                     user_id        INT AUTO_INCREMENT PRIMARY KEY,
                                     username       VARCHAR(50)  NOT NULL UNIQUE,
    password_hash  VARCHAR(255) NOT NULL,
    full_name      VARCHAR(100) NOT NULL,
    email          VARCHAR(100) NULL,
    role           ENUM('ADMIN','DEVELOPER','QA') NOT NULL,
    is_active      BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
    ) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS projects (
                                        project_id   INT AUTO_INCREMENT PRIMARY KEY,
                                        name         VARCHAR(100) NOT NULL UNIQUE,
    description  TEXT NULL,
    is_archived  BOOLEAN  NOT NULL DEFAULT FALSE,
    created_by   INT      NOT NULL,
    created_at   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_projects_creator FOREIGN KEY (created_by) REFERENCES users (user_id)
    ) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS project_members (
                                               project_id  INT NOT NULL,
                                               user_id     INT NOT NULL,
                                               PRIMARY KEY (project_id, user_id),
    CONSTRAINT fk_members_project FOREIGN KEY (project_id) REFERENCES projects (project_id) ON DELETE CASCADE,
    CONSTRAINT fk_members_user    FOREIGN KEY (user_id)    REFERENCES users (user_id)       ON DELETE CASCADE
    ) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS github_links (
                                            link_id         INT AUTO_INCREMENT PRIMARY KEY,
                                            project_id      INT          NOT NULL UNIQUE,
                                            repo_owner      VARCHAR(100) NOT NULL,
    repo_name       VARCHAR(100) NOT NULL,
    token_encrypted VARCHAR(500) NOT NULL,
    sync_enabled    BOOLEAN      NOT NULL DEFAULT TRUE,
    auto_push       BOOLEAN      NOT NULL DEFAULT FALSE,
    last_synced_at  DATETIME     NULL,
    CONSTRAINT fk_links_project FOREIGN KEY (project_id) REFERENCES projects (project_id) ON DELETE CASCADE
    ) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS bugs (
                                    bug_id              INT AUTO_INCREMENT PRIMARY KEY,
                                    project_id          INT          NOT NULL,
                                    reporter_id         INT          NOT NULL,
                                    assignee_id         INT          NULL,
                                    title               VARCHAR(200) NOT NULL,
    description         TEXT         NOT NULL,
    steps_to_reproduce  TEXT         NULL,
    environment         VARCHAR(200) NULL,
    attachment_path     VARCHAR(500) NULL,
    severity            ENUM('CRITICAL','MAJOR','MINOR','TRIVIAL') NOT NULL,
    priority            ENUM('HIGH','MEDIUM','LOW') NULL,
    status              ENUM('NEW','ASSIGNED','IN_PROGRESS','RESOLVED','VERIFIED','CLOSED','REOPENED') NOT NULL DEFAULT 'NEW',
    source              ENUM('LOCAL','GITHUB') NOT NULL DEFAULT 'LOCAL',
    github_issue_number INT          NULL,
    github_issue_url    VARCHAR(300) NULL,
    github_issue_open   BOOLEAN      NULL,
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    closed_at           DATETIME     NULL,
    CONSTRAINT fk_bugs_project  FOREIGN KEY (project_id)  REFERENCES projects (project_id),
    CONSTRAINT fk_bugs_reporter FOREIGN KEY (reporter_id) REFERENCES users (user_id),
    CONSTRAINT fk_bugs_assignee FOREIGN KEY (assignee_id) REFERENCES users (user_id),
    CONSTRAINT uq_bugs_issue UNIQUE (project_id, github_issue_number),
    INDEX idx_bugs_status (status),
    INDEX idx_bugs_assignee (assignee_id),
    INDEX idx_bugs_created (created_at)
    ) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS comments (
                                        comment_id        INT AUTO_INCREMENT PRIMARY KEY,
                                        bug_id            INT          NOT NULL,
                                        author_id         INT          NULL,
                                        author_name       VARCHAR(100) NULL,
    body              TEXT         NOT NULL,
    source            ENUM('LOCAL','GITHUB') NOT NULL DEFAULT 'LOCAL',
    github_comment_id BIGINT       NULL,
    created_at        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_comments_bug    FOREIGN KEY (bug_id)    REFERENCES bugs (bug_id)   ON DELETE CASCADE,
    CONSTRAINT fk_comments_author FOREIGN KEY (author_id) REFERENCES users (user_id) ON DELETE SET NULL
    ) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS status_history (
                                              history_id  INT AUTO_INCREMENT PRIMARY KEY,
                                              bug_id      INT      NOT NULL,
                                              changed_by  INT      NULL,
                                              old_status  ENUM('NEW','ASSIGNED','IN_PROGRESS','RESOLVED','VERIFIED','CLOSED','REOPENED') NULL,
    new_status  ENUM('NEW','ASSIGNED','IN_PROGRESS','RESOLVED','VERIFIED','CLOSED','REOPENED') NOT NULL,
    reason      TEXT     NULL,
    changed_at  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_history_bug  FOREIGN KEY (bug_id)     REFERENCES bugs (bug_id)   ON DELETE CASCADE,
    CONSTRAINT fk_history_user FOREIGN KEY (changed_by) REFERENCES users (user_id) ON DELETE SET NULL
    ) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS resolutions (
                                           resolution_id       INT AUTO_INCREMENT PRIMARY KEY,
                                           bug_id              INT          NOT NULL,
                                           resolved_by         INT          NOT NULL,
                                           root_cause          TEXT         NOT NULL,
                                           fix_description     TEXT         NOT NULL,
                                           affected_components VARCHAR(300) NULL,
    resolved_at         DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_resolutions_bug  FOREIGN KEY (bug_id)      REFERENCES bugs (bug_id)   ON DELETE CASCADE,
    CONSTRAINT fk_resolutions_user FOREIGN KEY (resolved_by) REFERENCES users (user_id)
    ) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS sync_queue (
                                          queue_id         INT AUTO_INCREMENT PRIMARY KEY,
                                          link_id          INT         NOT NULL,
                                          bug_id           INT         NOT NULL,
                                          action           VARCHAR(50) NOT NULL,
    payload          TEXT        NULL,
    retry_count      INT         NOT NULL DEFAULT 0,
    status           ENUM('PENDING','DONE','FAILED') NOT NULL DEFAULT 'PENDING',
    created_at       DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    last_attempt_at  DATETIME    NULL,
    CONSTRAINT fk_queue_link FOREIGN KEY (link_id) REFERENCES github_links (link_id) ON DELETE CASCADE,
    CONSTRAINT fk_queue_bug  FOREIGN KEY (bug_id)  REFERENCES bugs (bug_id)          ON DELETE CASCADE
    ) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS sync_log (
                                        log_id     INT AUTO_INCREMENT PRIMARY KEY,
                                        link_id    INT      NOT NULL,
                                        bug_id     INT      NULL,
                                        direction  ENUM('IMPORT','PUSH') NOT NULL,
    outcome    ENUM('SUCCESS','FAILED','QUEUED') NOT NULL,
    message    TEXT     NULL,
    logged_at  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_log_link FOREIGN KEY (link_id) REFERENCES github_links (link_id) ON DELETE CASCADE,
    CONSTRAINT fk_log_bug  FOREIGN KEY (bug_id)  REFERENCES bugs (bug_id)          ON DELETE SET NULL
    ) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS notifications (
                                             notification_id  INT AUTO_INCREMENT PRIMARY KEY,
                                             user_id          INT          NOT NULL,
                                             bug_id           INT          NULL,
                                             message          VARCHAR(300) NOT NULL,
    is_read          BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_notif_user FOREIGN KEY (user_id) REFERENCES users (user_id) ON DELETE CASCADE,
    CONSTRAINT fk_notif_bug  FOREIGN KEY (bug_id)  REFERENCES bugs (bug_id)   ON DELETE SET NULL
    ) ENGINE=InnoDB;