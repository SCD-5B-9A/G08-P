package com.bugtrack.domain.strategy;

import com.bugtrack.domain.report.BugReport;
import java.io.IOException;
import java.io.ObjectOutputStream;
import java.io.OutputStream;

/**
 * Writes a report as a Java-serialized snapshot that the application can load again later.
 */
public class SerializedExportStrategy implements ExportStrategy {

    @Override
    public String name() {
        return "Serialized snapshot";
    }

    @Override
    public String fileExtension() {
        return "ser";
    }

    @Override
    public void export(BugReport report, OutputStream out) throws IOException {
        ObjectOutputStream objects = new ObjectOutputStream(out);
        objects.writeObject(report);
        objects.flush();
    }
}