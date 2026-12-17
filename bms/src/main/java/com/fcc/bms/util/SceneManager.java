package com.fcc.bms.util;

import com.fcc.bms.controller.LoginController;
import com.fcc.bms.model.Role;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.io.IOException;
import java.io.UncheckedIOException;

/** Loads FXML screens into the single application window. */
public final class SceneManager {
    private SceneManager() { }

    private static Stage stage;

    public static void init(Stage primaryStage) {
        stage = primaryStage;
        stage.setMinWidth(900);
        stage.setMinHeight(620);
    }

    @SuppressWarnings("unchecked")
    public static <T> T show(String fxmlFile, String title, double width, double height) {
        try {
            FXMLLoader loader = new FXMLLoader(SceneManager.class.getResource("/fxml/" + fxmlFile));
            Parent root = loader.load();
            Scene scene = new Scene(root, width, height);
            scene.getStylesheets().add(SceneManager.class.getResource("/css/style.css").toExternalForm());
            stage.setScene(scene);
            stage.setTitle(title);
            stage.centerOnScreen();
            stage.show();
            return (T) loader.getController();
        } catch (IOException e) {
            throw new UncheckedIOException("Could not load screen " + fxmlFile, e);
        }
    }

    public static void showLogin(Role role) {
        LoginController controller = show("login.fxml", "FCC Bank - Login", 900, 620);
        controller.setRole(role);
    }
}
