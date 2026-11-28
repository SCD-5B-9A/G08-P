package com.bugtrack.controller;

import com.bugtrack.controller.fun.Captions;
import com.bugtrack.controller.support.Async;
import com.bugtrack.controller.support.Dialogs;
import com.bugtrack.controller.support.Ui;
import com.bugtrack.domain.model.Notification;
import com.bugtrack.service.notification.NotificationService;
import java.util.List;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

/**
 * The user's in-app notifications (FR-24). Opening one marks it as read and shows its bug.
 */
public class NotificationsController {

    private final Session session;

    @FXML
    private Label subtitle;
    @FXML
    private VBox list;

    /**
     * Creates the controller.
     *
     * @param session the application, user and main window
     */
    public NotificationsController(Session session) {
        this.session = session;
    }

    @FXML
    private void initialize() {
        refresh();
    }

    @FXML
    private void handleMarkAll() {
        Async.runVoid(() -> {
            for (Notification notification : service().listFor(session.user())) {
                if (!notification.isRead()) {
                    service().markRead(session.user(), notification.getNotificationId());
                }
            }
        }, this::refresh, Dialogs::error);
    }

    private NotificationService service() {
        return session.app().notificationService();
    }

    private void refresh() {
        Async.run(() -> service().listFor(session.user()), this::show, Dialogs::error);
    }

    private void show(List<Notification> notifications) {
        long unread = notifications.stream().filter(notification -> !notification.isRead()).count();
        subtitle.setText(unread + " unread");
        list.getChildren().clear();
        if (notifications.isEmpty()) {
            list.getChildren().add(Ui.label(Captions.emptyNotifications(), "tagline"));
        }
        for (Notification notification : notifications) {
            list.getChildren().add(row(notification));
        }
    }

    private Node row(Notification notification) {
        Label message = new Label(notification.getMessage());
        message.setWrapText(true);
        Ui.growHorizontally(message);
        HBox row = new HBox(14, message, Ui.label(Ui.ago(notification.getCreatedAt()), "mono"));
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().add("row-card");
        if (!notification.isRead()) {
            row.getStyleClass().add("unread");
        }
        row.setOnMouseClicked(event -> Async.runVoid(() -> {
            if (!notification.isRead()) {
                service().markRead(session.user(), notification.getNotificationId());
            }
        }, () -> open(notification), Dialogs::error));
        return row;
    }

    private void open(Notification notification) {
        try {
            if (notification.getBug() != null) {
                session.host().openBug(notification.getBug().getBugId());
                return;
            }
        } catch (RuntimeException e) {
            // The bug could not be read here; just refresh the list.
        }
        refresh();
    }
}