package com.bugtrack.domain.model;

import java.time.Instant;

/**
 * A comment as read from an external tracker such as GitHub.
 *
 * @param id        the comment id in the tracker
 * @param author    the author's login name in the tracker
 * @param body      the comment text
 * @param createdAt when the comment was written
 */
public record ExternalComment(long id, String author, String body, Instant createdAt) {
}