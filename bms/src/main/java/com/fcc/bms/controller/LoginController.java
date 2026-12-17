package com.fcc.bms.controller;

import com.fcc.bms.exception.BankException;
import com.fcc.bms.model.Role;
import com.fcc.bms.model.User;
import com.fcc.bms.service.AuthService;
import com.fcc.bms.service.Session;
import com.fcc.bms.util.SceneManager;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;

import java.util.logging.Level;
import java.util.logging.Logger;

/** One login screen used for both roles; setRole() switches between the customer and administrator flows. */
public class LoginController {
    private static final Logger LOG = Logger.getLogger(LoginController.class.getName());

    @FXML private Label titleLabel;
    @FXML private Label hintLabel;
    @FXML private Label errorLabel;
    @FXML private TextField usernameField;
    @FXML private PasswordField secretField;
    @FXML private Button switchButton;

    private final AuthService authService = new AuthService();
    private Role role = Role.CUSTOMER;

    public void setRole(Role newRole) {
        this.role = newRole;
        boolean admin = newRole == Role.ADMIN;
        titleLabel.setText(admin ? "Administrator Login" : "Customer Login");
        hintLabel.setText(admin ? "Bank teller / administrator access" : "Access your accounts securely");
        secretField.setPromptText(admin ? "Password" : "PIN");
        switchButton.setText(admin ? "Customer login" : "Administrator login");
        errorLabel.setText("");
        usernameField.clear();
        secretField.clear();
        usernameField.requestFocus();
    }

    @FXML
    private void onLogin() {
        errorLabel.setText("");
        try {
            User user = authService.login(usernameField.getText(), secretField.getText(), role);
            Session.start(user);
            secretField.clear();
            if (role == Role.ADMIN) {
                SceneManager.show("admin-dashboard.fxml", "FCC Bank - Administrator", 1150, 720);
            } else {
                SceneManager.show("customer-dashboard.fxml", "FCC Bank - My Accounts", 1100, 700);
            }
        } catch (BankException e) {
            errorLabel.setText(e.getMessage());
            secretField.clear();
        } catch (RuntimeException e) {
            LOG.log(Level.SEVERE, "Login failed unexpectedly", e);
            errorLabel.setText("Something went wrong. Please try again.");
        }
    }

    @FXML
    private void onSwitchRole() {
        SceneManager.showLogin(role == Role.ADMIN ? Role.CUSTOMER : Role.ADMIN);
    }
}
