package com.bugtrack.domain.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

/**
 * One message in a bug's discussion thread. It was written either by a BugTrack user or on
 * GitHub, in which case only the GitHub author name is known.
 */
@Entity
@Table(name = "comments")
public class Comment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "comment_id")
    private Integer commentId;

    @ManyToOne(optional = false)
    @JoinColumn(name = "bug_id", nullable = false)
    private Bug bug;

    @ManyToOne
    @JoinColumn(name = "author_id")
    private User author;

    @Column(name = "author_name", length = 100)
    private String authorName;

    @Column(name = "body", nullable = false, columnDefinition = "TEXT")
    private String body;

    @Enumerated(EnumType.STRING)
    @Column(name = "source", nullable = false)
    private BugSource source;

    @Column(name = "github_comment_id")
    private Long githubCommentId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    /** Required by Hibernate. */
    protected Comment() {
    }

    Comment(Bug bug, User author, String authorName, String body, BugSource source, Long githubCommentId) {
        if (body == null || body.isBlank()) {
            throw new IllegalArgumentException("Comment text must not be blank");
        }
        this.bug = bug;
        this.author = author;
        this.authorName = authorName;
        this.body = body;
        this.source = source;
        this.githubCommentId = githubCommentId;
    }

    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }

    /** {@return the database id} */
    public Integer getCommentId() {
        return commentId;
    }

    /** {@return the bug this comment belongs to} */
    public Bug getBug() {
        return bug;
    }

    /** {@return the BugTrack author, or {@code null} for a GitHub comment} */
    public User getAuthor() {
        return author;
    }

    /** {@return the name to show for the author, whether from BugTrack or GitHub} */
    public String getAuthorDisplayName() {
        return author != null ? author.getFullName() : authorName;
    }

    /** {@return the comment text} */
    public String getBody() {
        return body;
    }

    /** {@return where the comment was written} */
    public BugSource getSource() {
        return source;
    }

    /** {@return the id of the matching GitHub comment, or {@code null}} */
    public Long getGithubCommentId() {
        return githubCommentId;
    }
    /**
     * Remembers which GitHub comment this comment was copied to. The sync calls this after it
     * pushes a local comment, so that polling recognises the comment and never imports it again.
     *
     * @param id the id GitHub gave the comment, which must be positive
     * @throws IllegalArgumentException if the id is not positive
     * @throws IllegalStateException    if the comment is already linked to a different GitHub comment
     */
    public void linkToGitHubComment(long id) {
        if (id <= 0) {
            throw new IllegalArgumentException("A GitHub comment id must be positive");
        }
        if (githubCommentId != null && githubCommentId.longValue() != id) {
            throw new IllegalStateException(
                    "Comment is already linked to GitHub comment " + githubCommentId);
        }
        githubCommentId = id;
    }

    /** {@return when the comment was created} */
    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}