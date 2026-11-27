package com.bugtrack.controller;

import com.bugtrack.controller.support.Async;
import com.bugtrack.controller.support.Dialogs;
import com.bugtrack.controller.support.Form;
import com.bugtrack.controller.support.Ui;
import com.bugtrack.domain.model.Role;
import com.bugtrack.domain.model.User;
import com.bugtrack.service.auth.UserService;
import java.util.List;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.ComboBox;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

/**
 * User and role management for managers: create accounts, change roles, activate or deactivate
 * accounts and reset passwords. Every rule is enforced by {@link UserService}.
 */
public class UsersController {

    private final Session session;

    @FXML
    private VBox list;

    /**
     * Creates the controller.
     *
     * @param session the application, user and main window
     */
    public UsersController(Session session) {
        this.session = session;
    }

    @FXML
    private void initialize() {
        refresh();
    }

    @FXML
    private void handleNew() {
        Form form = new Form();
        TextField username = form.text("username");
        PasswordField password = form.password("password");
        TextField fullName = form.text("full name");
        TextField email = form.text("email (optional)");
        ComboBox<Role> role = form.choice("role", List.of(Role.values()), Ui::roleText);
        role.setValue(Role.DEVELOPER);
        if (form.show("New user")) {
            if (role.getValue() == null) {
                Dialogs.info("Choose a role.");
                return;
            }
            String mail = email.getText().isBlank() ? null : email.getText().trim();
            change(() -> service().createUser(session.user(), username.getText(), password.getText(),
                    fullName.getText(), mail, role.getValue()));
        }
    }

    private UserService service() {
        return session.app().userService();
    }

    private void change(Runnable work) {
        Async.runVoid(work, this::refresh, Dialogs::error);
    }

    private void refresh() {
        Async.run(() -> service().listAll(session.user()), this::show, Dialogs::error);
    }

    private void show(List<User> users) {
        list.getChildren().clear();
        for (User user : users) {
            list.getChildren().add(row(user));
        }
    }

    private Node row(User user) {
        String detail = user.getUsername() + "   " + Ui.roleText(user.getRole())
                + (user.isActive() ? "" : "   INACTIVE");
        HBox row = new HBox(10,
                new VBox(2, Ui.label(user.getFullName(), "user-name"), Ui.label(detail, "mono")),
                Ui.grow(),
                Ui.pill("ROLE", () -> changeRole(user)),
                Ui.pill(user.isActive() ? "DEACTIVATE" : "ACTIVATE",
                        () -> change(() -> service().setActive(session.user(), user.getUserId(), !user.isActive()))),
                Ui.pill("PASSWORD", () -> resetPassword(user)));
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().add("row-card");
        return row;
    }

    private void changeRole(User user) {
        Form form = new Form();
        ComboBox<Role> role = form.choice("new role", List.of(Role.values()), Ui::roleText);
        role.setValue(user.getRole());
        if (form.show("Role of " + user.getFullName()) && role.getValue() != null) {
            change(() -> service().changeRole(session.user(), user.getUserId(), role.getValue()));
        }
    }

    private void resetPassword(User user) {
        Form form = new Form();
        PasswordField password = form.password("new password");
        if (form.show("Reset the password of " + user.getFullName())) {
            change(() -> service().resetPassword(session.user(), user.getUserId(), password.getText()));
        }
    }
}