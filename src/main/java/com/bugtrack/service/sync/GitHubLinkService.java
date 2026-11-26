package com.bugtrack.service.sync;

import com.bugtrack.domain.model.Action;
import com.bugtrack.domain.model.GitHubLink;
import com.bugtrack.domain.model.Project;
import com.bugtrack.domain.model.User;
import com.bugtrack.integration.gateway.RepositoryRef;
import com.bugtrack.repository.GitHubLinkRepository;
import com.bugtrack.repository.ProjectRepository;
import com.bugtrack.repository.TransactionManager;
import com.bugtrack.service.DuplicateException;
import com.bugtrack.service.NotFoundException;
import com.bugtrack.service.Permissions;
import com.bugtrack.util.TokenEncryptor;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Links a project to one GitHub repository (FR-14, NFR-13). Only managers may change a link.
 * The access token is encrypted before it is stored and is never returned in plain text except
 * through {@link #repositoryFor(GitHubLink)}, which the sync services use.
 */
public class GitHubLinkService {

    private static final Pattern NAME = Pattern.compile("[A-Za-z0-9._-]{1,100}");

    private final TransactionManager transactions;
    private final GitHubLinkRepository links;
    private final ProjectRepository projects;
    private final TokenEncryptor encryptor;

    /**
     * Creates the service.
     *
     * @param transactions the transaction manager
     * @param links        the link repository
     * @param projects     the project repository
     * @param encryptor    the encryptor that protects tokens
     */
    public GitHubLinkService(TransactionManager transactions, GitHubLinkRepository links,
                             ProjectRepository projects, TokenEncryptor encryptor) {
        this.transactions = transactions;
        this.links = links;
        this.projects = projects;
        this.encryptor = encryptor;
    }

    /**
     * Links a project to a repository, or replaces the token of an existing link to the same
     * repository.
     *
     * @param actor    the manager
     * @param projectId the project
     * @param owner    the repository owner
     * @param repoName the repository name
     * @param token    the GitHub access token
     * @return the saved link
     * @throws IllegalArgumentException if a value is blank or malformed
     * @throws NotFoundException        if the project does not exist
     * @throws DuplicateException       if the project is already linked to a different repository
     */
    public GitHubLink link(User actor, int projectId, String owner, String repoName, String token) {
        Permissions.require(actor, Action.LINK_GITHUB);
        String cleanOwner = requireName(owner, "owner");
        String cleanName = requireName(repoName, "repository name");
        if (token == null || token.isBlank()) {
            throw new IllegalArgumentException("A GitHub access token is required");
        }
        return transactions.execute(() -> {
            Project project = projects.findById(projectId)
                    .orElseThrow(() -> new NotFoundException("Project not found: " + projectId));
            String encrypted = encryptor.encrypt(token.trim());
            Optional<GitHubLink> existing = links.findByProject(projectId);
            if (existing.isEmpty()) {
                return links.save(new GitHubLink(project, cleanOwner, cleanName, encrypted));
            }
            GitHubLink link = existing.get();
            if (!link.getRepoOwner().equalsIgnoreCase(cleanOwner)
                    || !link.getRepoName().equalsIgnoreCase(cleanName)) {
                throw new DuplicateException("This project is already linked to " + link.getRepoOwner()
                        + "/" + link.getRepoName() + ". Unlink it first.");
            }
            link.setTokenEncrypted(encrypted);
            return links.save(link);
        });
    }

    /**
     * Removes the link of a project. Its queued updates and sync log are removed with it.
     *
     * @param actor     the manager
     * @param projectId the project
     * @throws NotFoundException if the project has no link
     */
    public void unlink(User actor, int projectId) {
        Permissions.require(actor, Action.LINK_GITHUB);
        transactions.run(() -> links.delete(requireLink(projectId)));
    }

    /**
     * Turns background synchronization of a project on or off.
     *
     * @param actor     the manager
     * @param projectId the project
     * @param enabled   {@code true} to synchronize
     * @throws NotFoundException if the project has no link
     */
    public void setSyncEnabled(User actor, int projectId, boolean enabled) {
        Permissions.require(actor, Action.LINK_GITHUB);
        transactions.run(() -> {
            GitHubLink link = requireLink(projectId);
            link.setSyncEnabled(enabled);
            links.save(link);
        });
    }

    /**
     * Turns automatic pushing of new bugs to GitHub on or off.
     *
     * @param actor     the manager
     * @param projectId the project
     * @param autoPush  {@code true} to push new bugs automatically
     * @throws NotFoundException if the project has no link
     */
    public void setAutoPush(User actor, int projectId, boolean autoPush) {
        Permissions.require(actor, Action.LINK_GITHUB);
        transactions.run(() -> {
            GitHubLink link = requireLink(projectId);
            link.setAutoPush(autoPush);
            links.save(link);
        });
    }

    /**
     * Finds the link of a project.
     *
     * @param actor     the logged-in user
     * @param projectId the project
     * @return the link, or empty if the project is not linked
     */
    public Optional<GitHubLink> findLink(User actor, int projectId) {
        Permissions.requireLoggedIn(actor);
        return transactions.execute(() -> links.findByProject(projectId));
    }

    /**
     * Builds the repository reference, with the decrypted token, that the gateway needs. Only the
     * sync services should call this.
     *
     * @param link the stored link
     * @return the reference; its {@code toString} never shows the token
     */
    public RepositoryRef repositoryFor(GitHubLink link) {
        return new RepositoryRef(link.getRepoOwner(), link.getRepoName(),
                encryptor.decrypt(link.getTokenEncrypted()));
    }

    private GitHubLink requireLink(int projectId) {
        return links.findByProject(projectId)
                .orElseThrow(() -> new NotFoundException("Project " + projectId + " has no GitHub link"));
    }

    private static String requireName(String value, String label) {
        String text = value == null ? "" : value.trim();
        if (!NAME.matcher(text).matches()) {
            throw new IllegalArgumentException(
                    "The " + label + " must use only letters, digits, '.', '_' or '-'");
        }
        return text;
    }
}