package com.bugtrack.domain.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

/**
 * A developer's record of how a bug was fixed: the root cause, the fix and the components
 * it touched.
 */
@Entity
@Table(name = "resolutions")
public class Resolution {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "resolution_id")
    private Integer resolutionId;

    @ManyToOne(optional = false)
    @JoinColumn(name = "bug_id", nullable = false)
    private Bug bug;

    @ManyToOne(optional = false)
    @JoinColumn(name = "resolved_by", nullable = false)
    private User resolvedBy;

    @Column(name = "root_cause", nullable = false, columnDefinition = "TEXT")
    private String rootCause;

    @Column(name = "fix_description", nullable = false, columnDefinition = "TEXT")
    private String fixDescription;

    @Column(name = "affected_components", length = 300)
    private String affectedComponents;

    @Column(name = "resolved_at", nullable = false, updatable = false)
    private LocalDateTime resolvedAt;

    /** Required by Hibernate. */
    protected Resolution() {
    }

    Resolution(Bug bug, User resolvedBy, String rootCause, String fixDescription, String affectedComponents) {
        if (resolvedBy == null || rootCause == null || rootCause.isBlank()
                || fixDescription == null || fixDescription.isBlank()) {
            throw new IllegalArgumentException("resolvedBy, rootCause and fixDescription are required");
        }
        this.bug = bug;
        this.resolvedBy = resolvedBy;
        this.rootCause = rootCause;
        this.fixDescription = fixDescription;
        this.affectedComponents = affectedComponents;
    }

    @PrePersist
    void onCreate() {
        if (resolvedAt == null) {
            resolvedAt = LocalDateTime.now();
        }
    }

    /** {@return the database id} */
    public Integer getResolutionId() {
        return resolutionId;
    }

    /** {@return the bug that was resolved} */
    public Bug getBug() {
        return bug;
    }

    /** {@return the developer who fixed the bug} */
    public User getResolvedBy() {
        return resolvedBy;
    }

    /** {@return the root cause} */
    public String getRootCause() {
        return rootCause;
    }

    /** {@return what was changed to fix the bug} */
    public String getFixDescription() {
        return fixDescription;
    }

    /** {@return the affected components, possibly {@code null}} */
    public String getAffectedComponents() {
        return affectedComponents;
    }

    /** {@return when the resolution was recorded} */
    public LocalDateTime getResolvedAt() {
        return resolvedAt;
    }
}