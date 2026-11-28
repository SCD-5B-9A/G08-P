package com.bugtrack.controller;

import com.bugtrack.controller.fun.Captions;
import com.bugtrack.controller.fun.MudScene;
import com.bugtrack.controller.support.Async;
import com.bugtrack.controller.support.Dialogs;
import com.bugtrack.service.auth.AuthService;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;

/**
 * The login screen (FR-1). It passes the credentials to {@link AuthService} off the JavaFX thread
 * and shows the service's message when the login fails.
 */
public class LoginController {

    private final AuthService auth;
    private final Navigator navigator;

    @FXML
    private TextField usernameField;
    @FXML
    private PasswordField passwordField;
    @FXML
    private Button loginButton;
    @FXML
    private Label errorLabel;
    @FXML
    private VBox introBox;

    /**
     * Creates the controller.
     *
     * @param auth      the login service
     * @param navigator opens the main window after a successful login
     */
    public LoginController(AuthService auth, Navigator navigator) {
        this.auth = auth;
        this.navigator = navigator;
    }

    @FXML
    private void initialize() {
        introBox.getChildren().add(MudScene.fitted(Captions.SCENE_START, false));
    }

    @FXML
    private void handleLogin() {
        String username = usernameField.getText().trim();
        String password = passwordField.getText();
        errorLabel.setText("");
        if (username.isEmpty() || password.isEmpty()) {
            errorLabel.setText("Enter your username and password.");
            return;
        }
        loginButton.setDisable(true);
        Async.run(() -> auth.login(username, password),
                navigator::showShell,
                error -> {
                    loginButton.setDisable(false);
                    passwordField.clear();
                    errorLabel.setText(Dialogs.messageFor(error));
                });
    }
}