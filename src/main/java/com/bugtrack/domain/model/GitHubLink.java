package com.bugtrack.domain.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

/**
 * Connects a project to one GitHub repository. The access token is stored only in
 * encrypted form, and this class never includes it in {@link #toString()}.
 */
@Entity
@Table(name = "github_links")
public class GitHubLink {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "link_id")
    private Integer linkId;

    @OneToOne(optional = false)
    @JoinColumn(name = "project_id", nullable = false, unique = true)
    private Project project;

    @Column(name = "repo_owner", nullable = false, length = 100)
    private String repoOwner;

    @Column(name = "repo_name", nullable = false, length = 100)
    private String repoName;

    @Column(name = "token_encrypted", nullable = false, length = 500)
    private String tokenEncrypted;

    @Column(name = "sync_enabled", nullable = false)
    private boolean syncEnabled = true;

    @Column(name = "auto_push", nullable = false)
    private boolean autoPush;

    @Column(name = "last_synced_at")
    private LocalDateTime lastSyncedAt;

    /** Required by Hibernate. */
    protected GitHubLink() {
    }

    /**
     * Links a project to a repository. Synchronization starts enabled and automatic
     * pushing starts disabled.
     *
     * @param project        the project to link
     * @param repoOwner      the GitHub user or organization that owns the repository
     * @param repoName       the repository name
     * @param tokenEncrypted the access token, already encrypted
     */
    public GitHubLink(Project project, String repoOwner, String repoName, String tokenEncrypted) {
        this.project = project;
        this.repoOwner = repoOwner;
        this.repoName = repoName;
        this.tokenEncrypted = tokenEncrypted;
    }

    /** {@return the database id} */
    public Integer getLinkId() {
        return linkId;
    }

    /** {@return the linked project} */
    public Project getProject() {
        return project;
    }

    /** {@return the repository owner} */
    public String getRepoOwner() {
        return repoOwner;
    }

    /**
     * Changes the repository owner.
     *
     * @param repoOwner the new owner
     */
    public void setRepoOwner(String repoOwner) {
        this.repoOwner = repoOwner;
    }

    /** {@return the repository name} */
    public String getRepoName() {
        return repoName;
    }

    /**
     * Changes the repository name.
     *
     * @param repoName the new name
     */
    public void setRepoName(String repoName) {
        this.repoName = repoName;
    }

    /** {@return the encrypted access token} */
    public String getTokenEncrypted() {
        return tokenEncrypted;
    }

    /**
     * Replaces the stored token.
     *
     * @param tokenEncrypted the new token, already encrypted
     */
    public void setTokenEncrypted(String tokenEncrypted) {
        this.tokenEncrypted = tokenEncrypted;
    }

    /** {@return whether synchronization is enabled} */
    public boolean isSyncEnabled() {
        return syncEnabled;
    }

    /**
     * Enables or disables synchronization.
     *
     * @param syncEnabled {@code true} to synchronize
     */
    public void setSyncEnabled(boolean syncEnabled) {
        this.syncEnabled = syncEnabled;
    }

    /** {@return whether new bugs are pushed to GitHub automatically} */
    public boolean isAutoPush() {
        return autoPush;
    }

    /**
     * Enables or disables automatic pushing of new bugs.
     *
     * @param autoPush {@code true} to push automatically
     */
    public void setAutoPush(boolean autoPush) {
        this.autoPush = autoPush;
    }

    /** {@return when the last successful sync finished, or {@code null}} */
    public LocalDateTime getLastSyncedAt() {
        return lastSyncedAt;
    }

    /**
     * Records when synchronization last succeeded.
     *
     * @param lastSyncedAt the time of the last successful sync
     */
    public void setLastSyncedAt(LocalDateTime lastSyncedAt) {
        this.lastSyncedAt = lastSyncedAt;
    }

    @Override
    public String toString() {
        return "GitHubLink{" + repoOwner + "/" + repoName + "}";
    }
}