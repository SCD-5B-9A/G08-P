package com.bugtrack.service.sync;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.bugtrack.domain.exception.PermissionDeniedException;
import com.bugtrack.domain.model.GitHubLink;
import com.bugtrack.domain.model.Project;
import com.bugtrack.domain.model.User;
import com.bugtrack.integration.gateway.RepositoryRef;
import com.bugtrack.repository.GitHubLinkRepository;
import com.bugtrack.repository.hibernate.HibernateGitHubLinkRepository;
import com.bugtrack.service.DuplicateException;
import com.bugtrack.service.NotFoundException;
import com.bugtrack.testsupport.ServiceFixture;
import com.bugtrack.util.TokenEncryptor;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class GitHubLinkServiceTest {

    private static final String TOKEN = "ghp_plain_token_123";

    private ServiceFixture fixture;
    private GitHubLinkService service;
    private User admin;
    private User developer;
    private User tester;
    private Project project;

    @BeforeEach
    void setUp() {
        fixture = new ServiceFixture();
        GitHubLinkRepository links = new HibernateGitHubLinkRepository(fixture.tx);
        service = new GitHubLinkService(fixture.tx, links, fixture.projects,
                new TokenEncryptor("a-long-secret-used-only-in-tests"));
        admin = fixture.admin("admin");
        developer = fixture.developer("dev");
        tester = fixture.tester("qa");
        project = fixture.project("BugTrack", admin);
    }

    @AfterEach
    void tearDown() {
        fixture.close();
    }

    @Test
    void managersLinkAProjectAndTheTokenIsStoredEncrypted() {
        GitHubLink link = service.link(admin, project.getProjectId(), "octo", "hello", TOKEN);

        assertEquals("octo", link.getRepoOwner());
        assertEquals("hello", link.getRepoName());
        assertNotEquals(TOKEN, link.getTokenEncrypted());
        assertFalse(link.getTokenEncrypted().contains(TOKEN));
        assertTrue(link.isSyncEnabled());
        assertFalse(link.isAutoPush());
    }

    @Test
    void repositoryForDecryptsTheTokenButNeverPrintsIt() {
        GitHubLink link = service.link(admin, project.getProjectId(), "octo", "hello", " " + TOKEN + " ");

        RepositoryRef ref = service.repositoryFor(link);

        assertEquals("octo/hello", ref.fullName());
        assertEquals(TOKEN, ref.token());
        assertFalse(ref.toString().contains(TOKEN));
    }

    @Test
    void developersAndTestersCannotLink() {
        assertThrows(PermissionDeniedException.class,
                () -> service.link(developer, project.getProjectId(), "octo", "hello", TOKEN));
        assertThrows(PermissionDeniedException.class,
                () -> service.link(tester, project.getProjectId(), "octo", "hello", TOKEN));
    }

    @Test
    void linkingTheSameRepositoryAgainReplacesTheToken() {
        service.link(admin, project.getProjectId(), "octo", "hello", TOKEN);

        GitHubLink again = service.link(admin, project.getProjectId(), "Octo", "Hello", "new_token_456");

        assertEquals("new_token_456", service.repositoryFor(again).token());
        assertEquals(again.getLinkId(), service.findLink(admin, project.getProjectId()).orElseThrow().getLinkId());
    }

    @Test
    void aDifferentRepositoryNeedsAnUnlinkFirst() {
        service.link(admin, project.getProjectId(), "octo", "hello", TOKEN);

        assertThrows(DuplicateException.class,
                () -> service.link(admin, project.getProjectId(), "octo", "other", TOKEN));
    }

    @Test
    void unlinkRemovesTheLink() {
        service.link(admin, project.getProjectId(), "octo", "hello", TOKEN);

        service.unlink(admin, project.getProjectId());

        assertTrue(service.findLink(admin, project.getProjectId()).isEmpty());
        assertThrows(NotFoundException.class, () -> service.unlink(admin, project.getProjectId()));
    }

    @Test
    void unlinkNeedsPermission() {
        service.link(admin, project.getProjectId(), "octo", "hello", TOKEN);

        assertThrows(PermissionDeniedException.class, () -> service.unlink(developer, project.getProjectId()));
    }

    @Test
    void unknownProjectsAreRejected() {
        assertThrows(NotFoundException.class, () -> service.link(admin, 9999, "octo", "hello", TOKEN));
    }

    @Test
    void invalidValuesAreRejected() {
        int id = project.getProjectId();
        assertThrows(IllegalArgumentException.class, () -> service.link(admin, id, " ", "hello", TOKEN));
        assertThrows(IllegalArgumentException.class, () -> service.link(admin, id, "octo", "a/b", TOKEN));
        assertThrows(IllegalArgumentException.class, () -> service.link(admin, id, "octo", null, TOKEN));
        assertThrows(IllegalArgumentException.class, () -> service.link(admin, id, "octo", "hello", " "));
        assertThrows(IllegalArgumentException.class, () -> service.link(admin, id, "octo", "hello", null));
    }

    @Test
    void syncAndAutoPushFlagsCanBeChanged() {
        int id = project.getProjectId();
        service.link(admin, id, "octo", "hello", TOKEN);

        service.setSyncEnabled(admin, id, false);
        service.setAutoPush(admin, id, true);

        GitHubLink link = service.findLink(admin, id).orElseThrow();
        assertFalse(link.isSyncEnabled());
        assertTrue(link.isAutoPush());
    }

    @Test
    void changingFlagsNeedsPermissionAndALink() {
        int id = project.getProjectId();
        assertThrows(NotFoundException.class, () -> service.setSyncEnabled(admin, id, true));
        assertThrows(NotFoundException.class, () -> service.setAutoPush(admin, id, true));
        service.link(admin, id, "octo", "hello", TOKEN);
        assertThrows(PermissionDeniedException.class, () -> service.setSyncEnabled(tester, id, false));
        assertThrows(PermissionDeniedException.class, () -> service.setAutoPush(developer, id, true));
    }

    @Test
    void anyLoggedInUserCanReadTheLinkButNotAnonymous() {
        int id = project.getProjectId();
        service.link(admin, id, "octo", "hello", TOKEN);

        assertTrue(service.findLink(developer, id).isPresent());
        assertThrows(IllegalArgumentException.class, () -> service.findLink(null, id));
    }
}