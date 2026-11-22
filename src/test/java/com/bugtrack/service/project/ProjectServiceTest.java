package com.bugtrack.service.project;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.bugtrack.domain.exception.PermissionDeniedException;
import com.bugtrack.domain.model.Project;
import com.bugtrack.domain.model.User;
import com.bugtrack.service.DuplicateException;
import com.bugtrack.service.NotFoundException;
import com.bugtrack.testsupport.ServiceFixture;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ProjectServiceTest {

    private ServiceFixture fixture;
    private ProjectService service;
    private User admin;
    private User developer;
    private User tester;

    @BeforeEach
    void setUp() {
        fixture = new ServiceFixture();
        service = new ProjectService(fixture.tx, fixture.projects, fixture.users);
        admin = fixture.admin("admin");
        developer = fixture.developer("dev");
        tester = fixture.tester("qa");
    }

    @AfterEach
    void tearDown() {
        fixture.close();
    }

    private static List<String> names(List<Project> list) {
        return list.stream().map(Project::getName).collect(Collectors.toList());
    }

    @Test
    void managersCreateProjects() {
        Project project = service.createProject(admin, "BugTrack", "Demo");
        assertEquals("BugTrack", project.getName());
        assertEquals("admin", project.getCreatedBy().getUsername());
        assertFalse(project.isArchived());
    }

    @Test
    void onlyManagersManageProjects() {
        Project project = service.createProject(admin, "BugTrack", null);
        int id = project.getProjectId();
        assertThrows(PermissionDeniedException.class, () -> service.createProject(developer, "Mine", null));
        assertThrows(PermissionDeniedException.class, () -> service.editProject(tester, id, "New", null));
        assertThrows(PermissionDeniedException.class, () -> service.archiveProject(developer, id));
        assertThrows(PermissionDeniedException.class, () -> service.addMember(developer, id, tester.getUserId()));
    }

    @Test
    void projectNamesMustBeUniqueAndNotBlank() {
        service.createProject(admin, "BugTrack", null);
        assertThrows(DuplicateException.class, () -> service.createProject(admin, "BugTrack", null));
        assertThrows(IllegalArgumentException.class, () -> service.createProject(admin, "  ", null));
    }

    @Test
    void projectsCanBeRenamedButNotToATakenName() {
        Project first = service.createProject(admin, "First", null);
        service.createProject(admin, "Second", null);

        Project renamed = service.editProject(admin, first.getProjectId(), "Renamed", "New text");
        assertEquals("Renamed", renamed.getName());
        assertEquals("New text", renamed.getDescription());

        assertThrows(DuplicateException.class,
                () -> service.editProject(admin, first.getProjectId(), "Second", null));
        assertEquals("Renamed", service.getProject(first.getProjectId()).getName());
    }

    @Test
    void archivedProjectsDisappearFromListsAndRefuseChanges() {
        Project project = service.createProject(admin, "Old", null);
        int id = project.getProjectId();
        service.archiveProject(admin, id);
        service.archiveProject(admin, id);

        assertTrue(service.getProject(id).isArchived());
        assertTrue(service.listVisibleProjects(admin).isEmpty());
        assertEquals(List.of("Old"), names(service.listAllProjects(admin)));
        assertThrows(IllegalStateException.class, () -> service.editProject(admin, id, "Again", null));
        assertThrows(IllegalStateException.class, () -> service.addMember(admin, id, developer.getUserId()));
    }

    @Test
    void teamMembersSeeTheirProjectsAndManagersSeeAll() {
        Project project = service.createProject(admin, "BugTrack", null);
        service.createProject(admin, "Other", null);
        service.addMember(admin, project.getProjectId(), developer.getUserId());

        assertEquals(List.of("BugTrack"), names(service.listVisibleProjects(developer)));
        assertTrue(service.listVisibleProjects(tester).isEmpty());
        assertEquals(List.of("BugTrack", "Other"), names(service.listVisibleProjects(admin)));
        assertEquals(List.of("dev"),
                service.getMembers(project.getProjectId()).stream().map(User::getUsername).collect(Collectors.toList()));
    }

    @Test
    void membersCanBeRemoved() {
        Project project = service.createProject(admin, "BugTrack", null);
        service.addMember(admin, project.getProjectId(), developer.getUserId());
        service.removeMember(admin, project.getProjectId(), developer.getUserId());
        assertTrue(service.getMembers(project.getProjectId()).isEmpty());
    }

    @Test
    void inactiveUsersCannotJoinAndUnknownIdsAreReported() {
        Project project = service.createProject(admin, "BugTrack", null);
        fixture.tx.run(() -> fixture.users.findById(developer.getUserId()).orElseThrow().setActive(false));

        assertThrows(IllegalArgumentException.class,
                () -> service.addMember(admin, project.getProjectId(), developer.getUserId()));
        assertThrows(NotFoundException.class, () -> service.getProject(9999));
        assertThrows(NotFoundException.class, () -> service.addMember(admin, project.getProjectId(), 9999));
    }
}