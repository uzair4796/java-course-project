package com.fcc.bms;

import com.fcc.bms.db.Database;
import com.fcc.bms.exception.BankException;
import com.fcc.bms.model.Role;
import com.fcc.bms.util.SceneManager;
import com.fcc.bms.util.UiUtil;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.stage.Stage;

public class Main extends Application {

    @Override
    public void start(Stage stage) {
        try {
            Database.initialize();
        } catch (BankException e) {
            UiUtil.error(e.getMessage());
            Platform.exit();
            return;
        }
        SceneManager.init(stage);
        SceneManager.showLogin(Role.CUSTOMER);
    }

    public static void main(String[] args) {
        launch(args);
    }
}
