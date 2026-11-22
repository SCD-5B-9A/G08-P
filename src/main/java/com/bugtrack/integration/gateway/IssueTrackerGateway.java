package com.bugtrack.integration.gateway;

/**
 * Everything BugTrack needs from an external issue tracker. The GitHub REST adapter and the
 * mock used in tests both implement this interface; code that only reads or only writes should
 * depend on {@link IssueReader} or {@link IssueWriter} instead.
 */
public interface IssueTrackerGateway extends IssueReader, IssueWriter {
}