package com.bugtrack.controller;

import com.bugtrack.controller.support.Async;
import com.bugtrack.controller.support.Dialogs;
import com.bugtrack.controller.support.TrendBuckets;
import com.bugtrack.controller.support.Ui;
import com.bugtrack.domain.model.BugStatus;
import com.bugtrack.domain.model.Priority;
import com.bugtrack.domain.model.Project;
import com.bugtrack.domain.report.BugReport;
import com.bugtrack.domain.strategy.CsvExportStrategy;
import com.bugtrack.domain.strategy.ExportStrategy;
import com.bugtrack.domain.strategy.SerializedExportStrategy;
import com.bugtrack.domain.strategy.XlsxExportStrategy;
import java.io.File;
import java.time.LocalDate;
import java.util.Map;
import java.util.TreeMap;
import javafx.fxml.FXML;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.XYChart;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.stage.FileChooser;
import javafx.stage.Window;

/**
 * The dashboard and reports for managers (FR-13): bugs by status, priority and developer, opened
 * versus closed per week and the average resolution time. The report can be exported to CSV, saved
 * as a serialized snapshot and a saved snapshot can be opened again (FR-22, FR-24).
 */
public class ReportsController {

    private static final int WEEKS = 7;

    private final Session session;
    private BugReport current;

    @FXML
    private CheckBox allProjects;
    @FXML
    private Label snapshotLabel;
    @FXML
    private Label avgLabel;
    @FXML
    private Label totalLabel;
    @FXML
    private Label weekLabel;
    @FXML
    private BarChart<String, Number> statusChart;
    @FXML
    private BarChart<String, Number> priorityChart;
    @FXML
    private BarChart<String, Number> developerChart;
    @FXML
    private BarChart<String, Number> trendChart;

    /**
     * Creates the controller.
     *
     * @param session the application, user and main window
     */
    public ReportsController(Session session) {
        this.session = session;
    }

    @FXML
    private void initialize() {
        handleReload();
    }

    @FXML
    private void handleReload() {
        Project project = session.host().selectedProject();
        Integer projectId = allProjects.isSelected() || project == null ? null : project.getProjectId();
        Async.run(() -> session.app().reportService().generateReport(session.user(), projectId),
                report -> {
                    snapshotLabel.setText("");
                    render(report);
                },
                Dialogs::error);
    }

    @FXML
    private void handleExportCsv() {
        export(new CsvExportStrategy());
    }

    @FXML
    private void handleExportExcel() {
        export(new XlsxExportStrategy());
    }

    @FXML
    private void handleSaveSnapshot() {
        export(new SerializedExportStrategy());
    }

    @FXML
    private void handleOpenSnapshot() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Open a saved snapshot");
        String extension = new SerializedExportStrategy().fileExtension();
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("BugTrack snapshot", "*." + extension));
        File file = chooser.showOpenDialog(window());
        if (file == null) {
            return;
        }
        Async.run(() -> session.app().reportService().loadSnapshot(session.user(), file.toPath()),
                report -> {
                    render(report);
                    snapshotLabel.setText("SNAPSHOT FROM " + report.generatedAt().toLocalDate()
                            + " BY " + report.generatedBy().toUpperCase());
                },
                Dialogs::error);
    }

    private void export(ExportStrategy strategy) {
        if (current == null) {
            return;
        }
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Save the report");
        chooser.setInitialFileName("bugtrack-report." + strategy.fileExtension());
        chooser.getExtensionFilters().add(
                new FileChooser.ExtensionFilter(strategy.name(), "*." + strategy.fileExtension()));
        File file = chooser.showSaveDialog(window());
        if (file == null) {
            return;
        }
        BugReport report = current;
        Async.run(() -> session.app().reportService().export(session.user(), report, strategy, file.toPath()),
                path -> Dialogs.info("Saved " + path), Dialogs::error);
    }

    private Window window() {
        return snapshotLabel.getScene().getWindow();
    }

    private void render(BugReport report) {
        current = report;
        avgLabel.setText(Ui.duration(report.averageResolution()));
        totalLabel.setText(String.valueOf(report.totalBugs()));
        long[][] weeks = TrendBuckets.weekly(report.trend(), LocalDate.now(), WEEKS);
        weekLabel.setText(String.valueOf(weeks[1][WEEKS - 1]));

        Map<String, Long> byStatus = new TreeMap<>();
        for (BugStatus status : BugStatus.values()) {
            byStatus.put(Ui.statusText(status), report.count(status));
        }
        fill(statusChart, "STATUS", byStatus);

        Map<String, Long> byPriority = new TreeMap<>();
        for (Priority priority : Priority.values()) {
            byPriority.put(priority.name(), report.byPriority().getOrDefault(priority, 0L));
        }
        fill(priorityChart, "PRIORITY", byPriority);
        fill(developerChart, "DEVELOPER", new TreeMap<>(report.byDeveloper()));

        XYChart.Series<String, Number> opened = new XYChart.Series<>();
        opened.setName("OPENED");
        XYChart.Series<String, Number> closed = new XYChart.Series<>();
        closed.setName("CLOSED");
        for (int i = 0; i < WEEKS; i++) {
            String week = "W" + (i + 1);
            opened.getData().add(new XYChart.Data<String, Number>(week, weeks[0][i]));
            closed.getData().add(new XYChart.Data<String, Number>(week, weeks[1][i]));
        }
        trendChart.getData().clear();
        trendChart.getData().add(opened);
        trendChart.getData().add(closed);
    }

    private static void fill(BarChart<String, Number> chart, String name, Map<String, Long> data) {
        XYChart.Series<String, Number> series = new XYChart.Series<>();
        series.setName(name);
        data.forEach((key, value) -> series.getData().add(new XYChart.Data<String, Number>(key, value)));
        chart.getData().clear();
        chart.getData().add(series);
    }
}