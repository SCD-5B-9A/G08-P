package com.bugtrack.controller;

import com.bugtrack.controller.fun.Captions;
import com.bugtrack.controller.support.Async;
import com.bugtrack.controller.support.Dialogs;
import com.bugtrack.controller.support.Form;
import com.bugtrack.controller.support.Ui;
import com.bugtrack.domain.model.Project;
import com.bugtrack.domain.model.User;
import com.bugtrack.service.project.ProjectService;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.ComboBox;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

/**
 * Project management for managers: create, edit, archive and choose the members of a project.
 * Every rule is enforced by {@link ProjectService}.
 */
public class ProjectsController {

    private final Session session;

    @FXML
    private VBox list;

    /**
     * Creates the controller.
     *
     * @param session the application, user and main window
     */
    public ProjectsController(Session session) {
        this.session = session;
    }

    @FXML
    private void initialize() {
        refresh();
    }

    @FXML
    private void handleNew() {
        Form form = new Form();
        TextField name = form.text("name");
        TextArea description = form.area("description", 3);
        if (form.show("New project")) {
            change(() -> service().createProject(session.user(), name.getText(), description.getText()));
        }
    }

    private ProjectService service() {
        return session.app().projectService();
    }

    private void change(Runnable work) {
        Async.runVoid(work, () -> {
            refresh();
            session.host().reloadProjects();
        }, Dialogs::error);
    }

    private void refresh() {
        Async.run(() -> service().listAllProjects(session.user()), this::show, Dialogs::error);
    }

    private void show(List<Project> projects) {
        list.getChildren().clear();
        if (projects.isEmpty()) {
            list.getChildren().add(Ui.label(Captions.emptyProjects(), "tagline"));
        }
        for (Project project : projects) {
            list.getChildren().add(row(project));
        }
    }

    private Node row(Project project) {
        String title = project.getName() + (project.isArchived() ? "   (archived)" : "");
        VBox text = new VBox(2, Ui.label(title, "user-name"), Ui.label(project.getDescription(), "mono"));
        HBox row = new HBox(10, text, Ui.grow(), Ui.pill("MEMBERS", () -> members(project)));
        if (!project.isArchived()) {
            row.getChildren().addAll(Ui.pill("EDIT", () -> edit(project)),
                    Ui.pill("ARCHIVE", () -> archive(project)));
        }
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().add("row-card");
        return row;
    }

    private void edit(Project project) {
        Form form = new Form();
        TextField name = form.text("name");
        name.setText(project.getName());
        TextArea description = form.area("description", 3);
        description.setText(project.getDescription() == null ? "" : project.getDescription());
        if (form.show("Edit project")) {
            change(() -> service().editProject(session.user(), project.getProjectId(), name.getText(),
                    description.getText()));
        }
    }

    private void archive(Project project) {
        if (Dialogs.confirm("Archive " + project.getName() + "? Archived projects cannot get new bugs.")) {
            change(() -> service().archiveProject(session.user(), project.getProjectId()));
        }
    }

    private record People(List<User> members, List<User> everyone) {
    }

    private void members(Project project) {
        Async.run(() -> new People(service().getMembers(project.getProjectId()),
                        session.app().userService().listAll(session.user())),
                people -> editMembers(project, people), Dialogs::error);
    }

    private void editMembers(Project project, People people) {
        Set<Integer> memberIds = people.members().stream().map(User::getUserId).collect(Collectors.toSet());
        List<User> candidates = people.everyone().stream()
                .filter(person -> person.isActive() && !memberIds.contains(person.getUserId())).toList();
        Form form = new Form();
        form.note("Members: " + (people.members().isEmpty() ? "none"
                : people.members().stream().map(User::getFullName).collect(Collectors.joining(", "))));
        ComboBox<User> add = form.choice("add a member", candidates, User::getFullName);
        ComboBox<User> remove = form.choice("remove a member", people.members(), User::getFullName);
        if (form.show("Members of " + project.getName())) {
            change(() -> {
                if (add.getValue() != null) {
                    service().addMember(session.user(), project.getProjectId(), add.getValue().getUserId());
                }
                if (remove.getValue() != null) {
                    service().removeMember(session.user(), project.getProjectId(), remove.getValue().getUserId());
                }
            });
        }
    }
}