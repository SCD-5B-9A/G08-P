package com.bugtrack.domain.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ProjectAndLinkTest {

    private final User admin = new Administrator("admin", "hash", "Admin User", null);
    private final User developer = new Developer("dev", "hash", "Dev User", null);

    @Test
    void newProjectIsActive() {
        Project project = new Project("BugTrack", "Demo project", admin);
        assertEquals("BugTrack", project.getName());
        assertSame(admin, project.getCreatedBy());
        assertFalse(project.isArchived());
    }

    @Test
    void archiveMarksTheProjectArchived() {
        Project project = new Project("BugTrack", null, admin);
        project.archive();
        assertTrue(project.isArchived());
    }

    @Test
    void invalidProjectsAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> new Project(" ", null, admin));
        assertThrows(IllegalArgumentException.class, () -> new Project("Name", null, null));
    }

    @Test
    void membersCanBeAddedAndRemoved() {
        Project project = new Project("BugTrack", null, admin);
        project.addMember(developer);
        assertTrue(project.getMembers().contains(developer));
        project.removeMember(developer);
        assertTrue(project.getMembers().isEmpty());
    }

    @Test
    void newLinkSyncsButDoesNotAutoPush() {
        GitHubLink link = new GitHubLink(new Project("BugTrack", null, admin), "SCD-5B-9A", "G08-P", "encrypted");
        assertTrue(link.isSyncEnabled());
        assertFalse(link.isAutoPush());
    }

    @Test
    void linkNeverPrintsItsToken() {
        GitHubLink link = new GitHubLink(new Project("BugTrack", null, admin), "SCD-5B-9A", "G08-P", "secret-token-value");
        assertFalse(link.toString().contains("secret-token-value"));
        assertTrue(link.toString().contains("SCD-5B-9A/G08-P"));
    }
}