package com.bugtrack.domain.strategy;

import com.bugtrack.domain.report.BugReport;
import java.io.IOException;
import java.io.OutputStream;

/**
 * Strategy for writing a {@link BugReport} in one file format (FR-22, FR-24). The report service works
 * with this interface only, so a new format means a new class and no change to the service.
 */
public interface ExportStrategy {

    /** {@return the name of the format, for menus and messages} */
    String name();

    /** {@return the file extension of the format, without the dot} */
    String fileExtension();

    /**
     * Writes the report. The stream is flushed but not closed; the caller closes it.
     *
     * @param report the report to write
     * @param out    where to write it
     * @throws IOException if writing fails
     */
    void export(BugReport report, OutputStream out) throws IOException;
}