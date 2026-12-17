package com.fcc.bms.controller;

import com.fcc.bms.model.*;
import com.fcc.bms.service.BankService;
import com.fcc.bms.service.Session;
import com.fcc.bms.util.*;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.*;

import java.util.List;

public class CustomerController {
    private final BankService bank = new BankService();
    private int customerId;

    @FXML private Label welcomeLabel, nameLabel, nidLabel, emailLabel, phoneLabel, addressLabel;
    @FXML private TableView<BankAccount> accountTable;

    // transactions tab
    @FXML private ComboBox<BankAccount> accountCombo;
    @FXML private TextField amountField, toAccountField, transferAmountField;

    // statements tab
    @FXML private ComboBox<BankAccount> stmtCombo;
    @FXML private DatePicker fromDate, toDate;
    @FXML private Label stmtHeader;
    @FXML private TableView<Transaction> txnTable;

    @FXML
    private void initialize() {
        User user = Session.user();
        customerId = user.customerId();
        welcomeLabel.setText("Signed in as " + user.username());

        accountTable.getColumns().add(UiUtil.<BankAccount>col("Account", BankAccount::getAccountNumber, 110));
        accountTable.getColumns().add(UiUtil.<BankAccount>col("Type", a -> a.getType().name(), 100));
        accountTable.getColumns().add(UiUtil.<BankAccount>col("Status", a -> a.getStatus().name(), 100));
        accountTable.getColumns().add(UiUtil.<BankAccount>col("Balance", a -> Money.format(a.getBalance()), 130));
        accountTable.getColumns().add(UiUtil.<BankAccount>col("Terms", BankAccount::describeTerms, 360));
        accountTable.setPlaceholder(new Label("You do not have any accounts yet. Please visit a branch."));

        UiUtil.configureStatementTable(txnTable);
        refresh();
    }

    private void refresh() {
        UiUtil.run(() -> {
            Customer me = bank.getCustomer(customerId);
            nameLabel.setText(me.getFullName());
            nidLabel.setText(me.getNationalId());
            emailLabel.setText(me.getEmail());
            phoneLabel.setText(me.getPhone());
            addressLabel.setText(me.getAddress());

            String keepTxn = accountCombo.getValue() == null ? null : accountCombo.getValue().getAccountNumber();
            String keepStmt = stmtCombo.getValue() == null ? null : stmtCombo.getValue().getAccountNumber();
            List<BankAccount> accounts = bank.accountsOf(customerId);
            accountTable.setItems(FXCollections.observableArrayList(accounts));
            accountCombo.setItems(FXCollections.observableArrayList(accounts));
            stmtCombo.setItems(FXCollections.observableArrayList(accounts));
            select(accountCombo, keepTxn);
            select(stmtCombo, keepStmt);
        });
    }

    private void select(ComboBox<BankAccount> combo, String accountNumber) {
        combo.getItems().stream().filter(a -> a.getAccountNumber().equals(accountNumber)).findFirst()
                .ifPresentOrElse(a -> combo.getSelectionModel().select(a), () -> combo.getSelectionModel().selectFirst());
    }

    private BankAccount selected(ComboBox<BankAccount> combo) {
        BankAccount a = combo.getValue();
        if (a == null) {
            throw new com.fcc.bms.exception.BankException("Please select one of your accounts first.");
        }
        return a;
    }

    // ------------------------------------------------------------ transactions

    @FXML
    private void onDeposit() {
        UiUtil.run(() -> {
            bank.deposit(selected(accountCombo).getAccountNumber(), Validator.parseAmount(amountField.getText()),
                    customerId);
            done("Deposit completed.", amountField);
        });
    }

    @FXML
    private void onWithdraw() {
        UiUtil.run(() -> {
            bank.withdraw(selected(accountCombo).getAccountNumber(), Validator.parseAmount(amountField.getText()),
                    customerId);
            done("Withdrawal completed.", amountField);
        });
    }

    @FXML
    private void onTransfer() {
        UiUtil.run(() -> {
            BankAccount from = selected(accountCombo);
            String to = Validator.accountNumber(toAccountField.getText());
            var amount = Validator.parseAmount(transferAmountField.getText());
            if (!UiUtil.confirm("Transfer " + Money.format(amount) + " from " + from.getAccountNumber()
                    + " to " + to + "?")) {
                return;
            }
            bank.transfer(from.getAccountNumber(), to, amount, customerId);
            toAccountField.clear();
            done("Transfer completed.", transferAmountField);
        });
    }

    private void done(String message, TextField fieldToClear) {
        UiUtil.info(message);
        fieldToClear.clear();
        refresh();
    }

    // ------------------------------------------------------------ statements

    @FXML private void onMiniStatement() { showStatement(true); }
    @FXML private void onFullStatement() { showStatement(false); }

    private void showStatement(boolean mini) {
        UiUtil.run(() -> {
            BankAccount account = selected(stmtCombo);
            String number = account.getAccountNumber();
            List<Transaction> rows = mini ? bank.miniStatement(number, customerId)
                    : UiUtil.filterByDate(bank.fullStatement(number, customerId), fromDate.getValue(), toDate.getValue());
            BankAccount fresh = bank.getAccount(number, customerId);
            txnTable.setItems(FXCollections.observableArrayList(rows));
            stmtHeader.setText((mini ? "Mini statement (latest 5, newest first) - " : "Full statement - ")
                    + number + " - Balance: " + Money.format(fresh.getBalance()));
        });
    }

    // ------------------------------------------------------------ header actions

    @FXML private void onRefresh() { refresh(); }
    @FXML private void onChangePin() { UiUtil.changeSecretDialog(); }

    @FXML
    private void onLogout() {
        Session.end();
        SceneManager.showLogin(Role.CUSTOMER);
    }
}
