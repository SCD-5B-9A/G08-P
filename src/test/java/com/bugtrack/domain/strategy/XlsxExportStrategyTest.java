package com.bugtrack.domain.strategy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.bugtrack.domain.model.BugStatus;
import com.bugtrack.domain.model.Priority;
import com.bugtrack.domain.model.Severity;
import com.bugtrack.domain.report.BugReport;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import org.junit.jupiter.api.Test;

class XlsxExportStrategyTest {

    private final XlsxExportStrategy xlsx = new XlsxExportStrategy();

    private static BugReport sample() {
        Map<BugStatus, Long> statuses = new LinkedHashMap<>();
        statuses.put(BugStatus.NEW, 1L);
        statuses.put(BugStatus.CLOSED, 2L);
        Map<Priority, Long> priorities = new LinkedHashMap<>();
        priorities.put(Priority.HIGH, 3L);
        Map<String, Long> developers = new LinkedHashMap<>();
        developers.put("Smith & <Jane>", 3L);
        List<BugReport.BugLine> bugs = List.of(
                new BugReport.BugLine(1, "Crash, \"save\" & exit", BugStatus.NEW, Priority.HIGH,
                        Severity.CRITICAL, "Smith & <Jane>", LocalDateTime.of(2026, 11, 28, 17, 21)),
                new BugReport.BugLine(2, "=1+1", BugStatus.CLOSED, null, Severity.MINOR, null, null));
        return new BugReport(LocalDateTime.of(2026, 11, 29, 2, 18), "admin", 1, "Demo", statuses, priorities,
                developers, List.of(new BugReport.TrendEntry(LocalDate.of(2026, 11, 28), 3, 2)),
                Duration.ofMinutes(256), bugs);
    }

    private static Map<String, String> unzip(byte[] data) throws IOException {
        Map<String, String> files = new LinkedHashMap<>();
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(data))) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                files.put(entry.getName(), new String(zip.readAllBytes(), StandardCharsets.UTF_8));
            }
        }
        return files;
    }

    @Test
    void theWorkbookHasTheRequiredPartsAndTwoSheets() throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        xlsx.export(sample(), out);

        Map<String, String> files = unzip(out.toByteArray());

        assertTrue(files.containsKey("[Content_Types].xml"));
        assertTrue(files.containsKey("xl/workbook.xml"));
        assertTrue(files.containsKey("xl/styles.xml"));
        assertTrue(files.containsKey("xl/worksheets/sheet1.xml"));
        assertTrue(files.containsKey("xl/worksheets/sheet2.xml"));
        assertTrue(files.get("xl/workbook.xml").contains("name=\"Summary\""));
        assertTrue(files.get("xl/workbook.xml").contains("name=\"Bugs\""));
    }

    @Test
    void textIsEscapedAndFormulasStayPlainText() throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        xlsx.export(sample(), out);

        String bugs = unzip(out.toByteArray()).get("xl/worksheets/sheet2.xml");

        assertTrue(bugs.contains("Crash, &quot;save&quot; &amp; exit"));
        assertTrue(bugs.contains("Smith &amp; &lt;Jane&gt;"));
        assertTrue(bugs.contains("<t xml:space=\"preserve\">=1+1</t>"));
        assertFalse(bugs.contains("<f>"), "no cell may hold a formula");
        assertTrue(bugs.contains("<autoFilter ref=\"A1:G3\"/>"));
    }

    @Test
    void anEmptyBugListStillGivesAValidSheet() throws IOException {
        BugReport empty = new BugReport(LocalDateTime.of(2026, 11, 29, 2, 18), "admin", null, null,
                null, null, null, null, null);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        xlsx.export(empty, out);

        String bugs = unzip(out.toByteArray()).get("xl/worksheets/sheet2.xml");

        assertTrue(bugs.contains("<autoFilter ref=\"A1:G1\"/>"));
    }

    @Test
    void theFormatDescribesItself() {
        assertEquals("Excel workbook", xlsx.name());
        assertEquals("xlsx", xlsx.fileExtension());
    }
}
