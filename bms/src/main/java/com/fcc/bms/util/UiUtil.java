package com.fcc.bms.util;

import com.fcc.bms.exception.BankException;
import com.fcc.bms.model.Role;
import com.fcc.bms.model.Transaction;
import com.fcc.bms.model.User;
import com.fcc.bms.service.AuthService;
import com.fcc.bms.service.Session;
import javafx.beans.property.SimpleStringProperty;
import javafx.event.ActionEvent;
import javafx.scene.control.*;
import javafx.scene.layout.GridPane;

import java.time.LocalDate;
import java.util.List;
import java.util.function.Function;
import java.util.logging.Level;
import java.util.logging.Logger;

/** Small helpers shared by the JavaFX controllers (dialogs, table columns, safe execution). */
public final class UiUtil {
    private UiUtil() { }

    private static final Logger LOG = Logger.getLogger(UiUtil.class.getName());

    public static void error(String message) { show(Alert.AlertType.ERROR, "Error", message); }
    public static void info(String message) { show(Alert.AlertType.INFORMATION, "Success", message); }

    public static boolean confirm(String message) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION, message, ButtonType.YES, ButtonType.NO);
        alert.setHeaderText(null);
        alert.setTitle("Please confirm");
        return alert.showAndWait().filter(b -> b == ButtonType.YES).isPresent();
    }

    private static void show(Alert.AlertType type, String title, String message) {
        Alert alert = new Alert(type, message, ButtonType.OK);
        alert.setHeaderText(null);
        alert.setTitle(title);
        alert.showAndWait();
    }

    /** Runs a UI action; shows a friendly message for expected failures and never lets the app crash. */
    public static void run(Runnable action) {
        try {
            action.run();
        } catch (BankException e) {
            error(e.getMessage());
        } catch (RuntimeException e) {
            LOG.log(Level.SEVERE, "Unexpected error in UI action", e);
            error("Something went wrong. Please try again.");
        }
    }

    public static <T> TableColumn<T, String> col(String title, Function<T, String> value, double width) {
        TableColumn<T, String> column = new TableColumn<>(title);
        column.setPrefWidth(width);
        column.setCellValueFactory(cd -> new SimpleStringProperty(value.apply(cd.getValue())));
        return column;
    }

    public static void configureStatementTable(TableView<Transaction> table) {
        table.getColumns().add(UiUtil.<Transaction>col("Txn ID", Transaction::getDisplayId, 100));
        table.getColumns().add(UiUtil.<Transaction>col("Date / Time", t -> DateUtil.format(t.getTimestamp()), 160));
        table.getColumns().add(UiUtil.<Transaction>col("Type", t -> t.getType().getLabel(), 110));
        table.getColumns().add(UiUtil.<Transaction>col("Counterparty",
                t -> t.getRelatedAccount() == null ? "-" : t.getRelatedAccount(), 110));
        table.getColumns().add(UiUtil.<Transaction>col("Description",
                t -> t.getDescription() == null ? "" : t.getDescription(), 220));
        table.getColumns().add(UiUtil.<Transaction>col("Amount",
                t -> (t.getType().isCredit() ? "+" : "-") + Money.format(t.getAmount()), 110));
        table.getColumns().add(UiUtil.<Transaction>col("Balance", t -> Money.format(t.getBalanceAfter()), 120));
        table.setPlaceholder(new Label("No transactions to show."));
    }

    public static List<Transaction> filterByDate(List<Transaction> list, LocalDate from, LocalDate to) {
        if (from != null && to != null && from.isAfter(to)) {
            throw new BankException("The 'From' date cannot be after the 'To' date.");
        }
        return list.stream()
                .filter(t -> from == null || !t.getTimestamp().toLocalDate().isBefore(from))
                .filter(t -> to == null || !t.getTimestamp().toLocalDate().isAfter(to))
                .toList();
    }

    /** Dialog used by both administrators (password) and customers (PIN). */
    public static void changeSecretDialog() {
        User user = Session.user();
        String what = user.role() == Role.CUSTOMER ? "PIN" : "password";

        PasswordField oldField = new PasswordField();
        PasswordField newField = new PasswordField();
        PasswordField confirmField = new PasswordField();
        Label errorLabel = new Label();
        errorLabel.getStyleClass().add("error");
        errorLabel.setWrapText(true);

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.addRow(0, new Label("Current " + what), oldField);
        grid.addRow(1, new Label("New " + what), newField);
        grid.addRow(2, new Label("Confirm new " + what), confirmField);
        grid.add(errorLabel, 0, 3, 2, 1);

        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Change " + what);
        dialog.setHeaderText(user.role() == Role.CUSTOMER ? "Your PIN must be 4 to 6 digits."
                : "Your password must be at least 6 characters.");
        dialog.getDialogPane().setContent(grid);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        boolean[] changed = {false};
        Button ok = (Button) dialog.getDialogPane().lookupButton(ButtonType.OK);
        ok.addEventFilter(ActionEvent.ACTION, event -> {
            try {
                new AuthService().changeSecret(user, oldField.getText(), newField.getText(), confirmField.getText());
                changed[0] = true;
            } catch (BankException e) {
                errorLabel.setText(e.getMessage());
                event.consume();          // keep the dialog open so the user can correct the input
            } catch (RuntimeException e) {
                LOG.log(Level.SEVERE, "Change secret failed", e);
                errorLabel.setText("Something went wrong. Please try again.");
                event.consume();
            }
        });
        dialog.showAndWait();
        if (changed[0]) {
            info("Your " + what + " was changed successfully.");
        }
    }
}
