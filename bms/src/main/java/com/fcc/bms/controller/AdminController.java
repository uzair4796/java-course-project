package com.fcc.bms.controller;

import com.fcc.bms.config.AppConfig;
import com.fcc.bms.exception.BankException;
import com.fcc.bms.model.*;
import com.fcc.bms.service.BankService;
import com.fcc.bms.service.Session;
import com.fcc.bms.util.*;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.*;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class AdminController {
    private final BankService bank = new BankService();
    private final Map<Integer, String> customerNames = new HashMap<>();

    @FXML private Label welcomeLabel;

    // customers tab
    @FXML private TableView<Customer> customerTable;
    @FXML private TextField nameField, nidField, emailField, phoneField, addressField, usernameField;
    @FXML private PasswordField pinField;

    // accounts tab
    @FXML private TableView<BankAccount> accountTable;
    @FXML private ComboBox<Customer> customerCombo;
    @FXML private ComboBox<AccountType> typeCombo;
    @FXML private TextField initialField, interestField, minBalanceField, overdraftLimitField;

    // teller tab
    @FXML private TextField tellerAccountField, tellerAmountField, tellerDestField;

    // statements tab
    @FXML private TextField stmtAccountField;
    @FXML private DatePicker fromDate, toDate;
    @FXML private Label stmtHeader;
    @FXML private TableView<Transaction> txnTable;

    @FXML
    private void initialize() {
        welcomeLabel.setText("Signed in as " + Session.user().username());

        customerTable.getColumns().add(UiUtil.<Customer>col("ID", c -> String.valueOf(c.getCustomerId()), 50));
        customerTable.getColumns().add(UiUtil.<Customer>col("Name", Customer::getFullName, 160));
        customerTable.getColumns().add(UiUtil.<Customer>col("National ID", Customer::getNationalId, 130));
        customerTable.getColumns().add(UiUtil.<Customer>col("Email", Customer::getEmail, 200));
        customerTable.getColumns().add(UiUtil.<Customer>col("Phone", Customer::getPhone, 120));
        customerTable.getColumns().add(UiUtil.<Customer>col("Address", Customer::getAddress, 220));
        customerTable.setPlaceholder(new Label("No customers yet. Create the first one below."));
        customerTable.getSelectionModel().selectedItemProperty().addListener((obs, old, sel) -> {
            boolean editing = sel != null;
            nidField.setDisable(editing);       // identity and login details are fixed after creation
            usernameField.setDisable(editing);
            pinField.setDisable(editing);
            if (editing) {
                nameField.setText(sel.getFullName());
                nidField.setText(sel.getNationalId());
                emailField.setText(sel.getEmail());
                phoneField.setText(sel.getPhone());
                addressField.setText(sel.getAddress());
                usernameField.clear();
                pinField.clear();
            }
        });

        accountTable.getColumns().add(UiUtil.<BankAccount>col("Account", BankAccount::getAccountNumber, 100));
        accountTable.getColumns().add(UiUtil.<BankAccount>col("Owner",
                a -> customerNames.getOrDefault(a.getCustomerId(), "#" + a.getCustomerId()), 160));
        accountTable.getColumns().add(UiUtil.<BankAccount>col("Type", a -> a.getType().name(), 90));
        accountTable.getColumns().add(UiUtil.<BankAccount>col("Status", a -> a.getStatus().name(), 90));
        accountTable.getColumns().add(UiUtil.<BankAccount>col("Balance", a -> Money.format(a.getBalance()), 120));
        accountTable.getColumns().add(UiUtil.<BankAccount>col("Terms", BankAccount::describeTerms, 330));
        accountTable.setPlaceholder(new Label("No accounts yet."));
        accountTable.getSelectionModel().selectedItemProperty().addListener((obs, old, sel) -> {
            if (sel != null) {
                tellerAccountField.setText(sel.getAccountNumber());
                stmtAccountField.setText(sel.getAccountNumber());
            }
        });

        typeCombo.setItems(FXCollections.observableArrayList(AccountType.values()));
        typeCombo.valueProperty().addListener((obs, old, type) -> applyTypeDefaults(type));
        typeCombo.getSelectionModel().select(AccountType.SAVINGS);
        initialField.setText("0");

        UiUtil.configureStatementTable(txnTable);
        refreshAll();
    }

    private void applyTypeDefaults(AccountType type) {
        boolean savings = type == AccountType.SAVINGS;
        interestField.setDisable(!savings);
        minBalanceField.setDisable(!savings);
        overdraftLimitField.setDisable(savings);
        interestField.setText(savings ? AppConfig.DEFAULT_INTEREST_RATE.toPlainString() : "");
        minBalanceField.setText(savings ? AppConfig.DEFAULT_MIN_BALANCE.toPlainString() : "");
        overdraftLimitField.setText(savings ? "" : AppConfig.DEFAULT_OVERDRAFT_LIMIT.toPlainString());
    }

    // ------------------------------------------------------------ refresh

    private void refreshAll() {
        UiUtil.run(() -> {
            refreshCustomers();
            refreshAccounts();
        });
    }

    private void refreshCustomers() {
        List<Customer> customers = bank.listCustomers();
        customerNames.clear();
        customers.forEach(c -> customerNames.put(c.getCustomerId(), c.getFullName()));
        customerTable.setItems(FXCollections.observableArrayList(customers));
        customerCombo.setItems(FXCollections.observableArrayList(customers));
    }

    private void refreshAccounts() {
        String selected = accountTable.getSelectionModel().getSelectedItem() == null ? null
                : accountTable.getSelectionModel().getSelectedItem().getAccountNumber();
        accountTable.setItems(FXCollections.observableArrayList(bank.allAccounts()));
        if (selected != null) {
            accountTable.getItems().stream().filter(a -> a.getAccountNumber().equals(selected))
                    .findFirst().ifPresent(a -> accountTable.getSelectionModel().select(a));
        }
        accountTable.refresh();
    }

    // ------------------------------------------------------------ customers tab

    @FXML
    private void onCreateCustomer() {
        UiUtil.run(() -> {
            if (customerTable.getSelectionModel().getSelectedItem() != null) {
                UiUtil.error("A customer is selected. Click 'Clear / New' before creating a new customer.");
                return;
            }
            Customer created = bank.createCustomer(nameField.getText(), nidField.getText(), emailField.getText(),
                    phoneField.getText(), addressField.getText(), usernameField.getText(), pinField.getText());
            UiUtil.info("Customer '" + created.getFullName() + "' created (ID " + created.getCustomerId() + ").");
            onClearCustomerForm();
            refreshCustomers();
        });
    }

    @FXML
    private void onUpdateCustomer() {
        UiUtil.run(() -> {
            Customer selected = customerTable.getSelectionModel().getSelectedItem();
            if (selected == null) {
                UiUtil.error("Select a customer in the table first.");
                return;
            }
            bank.updateCustomer(selected.getCustomerId(), nameField.getText(), emailField.getText(),
                    phoneField.getText(), addressField.getText());
            UiUtil.info("Customer details updated.");
            refreshCustomers();
            refreshAccounts();
        });
    }

    @FXML
    private void onClearCustomerForm() {
        customerTable.getSelectionModel().clearSelection();
        nameField.clear();
        nidField.clear();
        emailField.clear();
        phoneField.clear();
        addressField.clear();
        usernameField.clear();
        pinField.clear();
    }

    // ------------------------------------------------------------ accounts tab

    @FXML
    private void onOpenAccount() {
        UiUtil.run(() -> {
            Customer customer = customerCombo.getValue();
            if (customer == null) {
                UiUtil.error("Please choose a customer.");
                return;
            }
            AccountType type = typeCombo.getValue();
            BigDecimal initial = Validator.parseNonNegative("Initial deposit", initialField.getText());
            BigDecimal interest = null;
            BigDecimal minBalance = null;
            BigDecimal overdraft = null;
            if (type == AccountType.SAVINGS) {
                interest = Validator.parseRate(interestField.getText());
                minBalance = Validator.parseNonNegative("Minimum balance", minBalanceField.getText());
            } else {
                overdraft = Validator.parseNonNegative("Overdraft limit", overdraftLimitField.getText());
            }
            BankAccount account = bank.openAccount(customer.getCustomerId(), type, initial, interest,
                    minBalance, overdraft);
            UiUtil.info("Account " + account.getAccountNumber() + " opened for " + customer.getFullName() + ".");
            refreshAccounts();
        });
    }

    @FXML private void onFreeze() { changeStatus(AccountStatus.FROZEN); }
    @FXML private void onUnfreeze() { changeStatus(AccountStatus.ACTIVE); }

    @FXML
    private void onCloseAccount() {
        BankAccount selected = accountTable.getSelectionModel().getSelectedItem();
        if (selected != null && !UiUtil.confirm("Close account " + selected.getAccountNumber()
                + "? Any remaining balance will be paid out and the account cannot be reopened.")) {
            return;
        }
        changeStatus(AccountStatus.CLOSED);
    }

    private void changeStatus(AccountStatus status) {
        UiUtil.run(() -> {
            BankAccount selected = accountTable.getSelectionModel().getSelectedItem();
            if (selected == null) {
                UiUtil.error("Select an account in the table first.");
                return;
            }
            bank.changeStatus(selected.getAccountNumber(), status);
            UiUtil.info("Account " + selected.getAccountNumber() + " is now " + status + ".");
            refreshAccounts();
        });
    }

    // ------------------------------------------------------------ teller tab

    @FXML
    private void onDeposit() {
        UiUtil.run(() -> {
            bank.deposit(tellerAccountField.getText(), Validator.parseAmount(tellerAmountField.getText()), null);
            tellerDone("Deposit completed.");
        });
    }

    @FXML
    private void onWithdraw() {
        UiUtil.run(() -> {
            bank.withdraw(tellerAccountField.getText(), Validator.parseAmount(tellerAmountField.getText()), null);
            tellerDone("Withdrawal completed.");
        });
    }

    @FXML
    private void onTransfer() {
        UiUtil.run(() -> {
            bank.transfer(tellerAccountField.getText(), tellerDestField.getText(),
                    Validator.parseAmount(tellerAmountField.getText()), null);
            tellerDone("Transfer completed.");
        });
    }

    private void tellerDone(String message) {
        UiUtil.info(message);
        tellerAmountField.clear();
        refreshAccounts();
    }

    // ------------------------------------------------------------ statements tab

    @FXML private void onMiniStatement() { showStatement(true); }
    @FXML private void onFullStatement() { showStatement(false); }

    private void showStatement(boolean mini) {
        UiUtil.run(() -> {
            String number = Validator.accountNumber(stmtAccountField.getText());
            BankAccount account = bank.getAccount(number, null);
            List<Transaction> rows = mini ? bank.miniStatement(number, null)
                    : UiUtil.filterByDate(bank.fullStatement(number, null), fromDate.getValue(), toDate.getValue());
            txnTable.setItems(FXCollections.observableArrayList(rows));
            stmtHeader.setText((mini ? "Mini statement (latest 5, newest first) - " : "Full statement - ")
                    + number + " - " + customerNames.getOrDefault(account.getCustomerId(), "") + " - "
                    + account.getType() + " - " + account.getStatus()
                    + " - Balance: " + Money.format(account.getBalance()));
        });
    }

    // ------------------------------------------------------------ header actions

    @FXML private void onChangePassword() { UiUtil.changeSecretDialog(); }

    @FXML
    private void onLogout() {
        Session.end();
        SceneManager.showLogin(Role.ADMIN);
    }
}
