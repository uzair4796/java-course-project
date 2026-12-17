package com.fcc.bms.service;

import com.fcc.bms.config.AppConfig;
import com.fcc.bms.dao.AccountDao;
import com.fcc.bms.dao.CustomerDao;
import com.fcc.bms.dao.TransactionDao;
import com.fcc.bms.dao.UserDao;
import com.fcc.bms.exception.BankException;
import com.fcc.bms.model.*;
import com.fcc.bms.util.PasswordHasher;
import com.fcc.bms.util.Validator;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;

/**
 * All banking operations and business rules. Each public method is one JDBC transaction.
 * Methods that take {@code ownerId}: pass the customer's id to restrict access to that customer's
 * own accounts, or null for administrator access.
 */
public class BankService {
    private final CustomerDao customerDao = new CustomerDao();
    private final UserDao userDao = new UserDao();
    private final AccountDao accountDao = new AccountDao();
    private final TransactionDao txnDao = new TransactionDao();

    // ------------------------------------------------------------------ customers

    public Customer createCustomer(String name, String nationalId, String email, String phone,
                                   String address, String username, String pin) {
        final String n = Validator.name(name);
        final String nid = Validator.nationalId(nationalId);
        final String mail = Validator.email(email);
        final String ph = Validator.phone(phone);
        final String addr = Validator.address(address);
        final String user = Validator.username(username);
        Validator.secret(Role.CUSTOMER, pin);

        return Tx.run(c -> {
            if (customerDao.existsByNationalId(c, nid, -1)) {
                throw new BankException("A customer with this National ID already exists.");
            }
            if (customerDao.existsByEmail(c, mail, -1)) {
                throw new BankException("A customer with this email address already exists.");
            }
            if (userDao.existsByUsername(c, user)) {
                throw new BankException("The username '" + user + "' is already taken.");
            }
            int id = customerDao.insert(c, new Customer(0, n, nid, mail, ph, addr, LocalDateTime.now()));
            String salt = PasswordHasher.newSalt();
            userDao.insert(c, user, PasswordHasher.hash(pin, salt), salt, Role.CUSTOMER, id);
            return customerDao.findById(c, id).orElseThrow(() -> new BankException("Customer was not saved."));
        });
    }

    public Customer updateCustomer(int customerId, String name, String email, String phone, String address) {
        final String n = Validator.name(name);
        final String mail = Validator.email(email);
        final String ph = Validator.phone(phone);
        final String addr = Validator.address(address);

        return Tx.run(c -> {
            Customer cu = customerDao.findById(c, customerId)
                    .orElseThrow(() -> new BankException("Customer not found."));
            if (customerDao.existsByEmail(c, mail, customerId)) {
                throw new BankException("Another customer already uses this email address.");
            }
            cu.setFullName(n);
            cu.setEmail(mail);
            cu.setPhone(ph);
            cu.setAddress(addr);
            customerDao.update(c, cu);
            return cu;
        });
    }

    public List<Customer> listCustomers() {
        return Tx.run(customerDao::findAll);
    }

    public Customer getCustomer(int customerId) {
        return Tx.run(c -> customerDao.findById(c, customerId)
                .orElseThrow(() -> new BankException("Customer not found.")));
    }

    // ------------------------------------------------------------------ accounts

    public BankAccount openAccount(int customerId, AccountType type, BigDecimal initialDeposit,
                                   BigDecimal interestRate, BigDecimal minBalance, BigDecimal overdraftLimit) {
        if (type == null) {
            throw new BankException("Please choose an account type.");
        }
        if (initialDeposit == null || initialDeposit.signum() < 0) {
            throw new BankException("Initial deposit cannot be negative.");
        }
        if (initialDeposit.signum() > 0) {
            Validator.requireValidAmount(initialDeposit);
        }
        return Tx.run(c -> {
            customerDao.findById(c, customerId).orElseThrow(() -> new BankException("Customer not found."));
            String number = accountDao.nextAccountNumber(c);
            LocalDateTime now = LocalDateTime.now();
            BankAccount account;
            if (type == AccountType.SAVINGS) {
                if (interestRate == null || minBalance == null) {
                    throw new BankException("Interest rate and minimum balance are required for savings.");
                }
                if (initialDeposit.compareTo(minBalance) < 0) {
                    throw new BankException("A savings account needs an opening deposit of at least the "
                            + "minimum balance (" + com.fcc.bms.util.Money.format(minBalance) + ").");
                }
                account = new SavingsAccount(number, customerId, BigDecimal.ZERO, AccountStatus.ACTIVE, now,
                        interestRate, minBalance);
            } else {
                if (overdraftLimit == null) {
                    throw new BankException("An overdraft limit is required for checking accounts.");
                }
                account = new CheckingAccount(number, customerId, BigDecimal.ZERO, AccountStatus.ACTIVE, now,
                        overdraftLimit, AppConfig.OVERDRAFT_FEE);
            }
            accountDao.insert(c, account);
            if (initialDeposit.signum() > 0) {
                credit(c, account, initialDeposit, TransactionType.DEPOSIT, null, "Opening deposit");
            }
            return account;
        });
    }

    public void changeStatus(String accountNumber, AccountStatus newStatus) {
        final String no = Validator.accountNumber(accountNumber);
        Tx.run(c -> {
            BankAccount a = load(c, no, null);
            if (newStatus == AccountStatus.CLOSED) {
                BigDecimal payout = a.closeAccount();
                accountDao.updateBalance(c, a);
                accountDao.updateStatus(c, a);
                if (payout.signum() > 0) {
                    txnDao.insert(c, no, TransactionType.WITHDRAWAL, payout, a.getBalance(), null,
                            "Account closure - balance paid out");
                }
            } else {
                a.changeStatus(newStatus);
                accountDao.updateStatus(c, a);
            }
            return null;
        });
    }

    public List<BankAccount> allAccounts() {
        return Tx.run(accountDao::findAll);
    }

    public List<BankAccount> accountsOf(int customerId) {
        return Tx.run(c -> accountDao.findByCustomer(c, customerId));
    }

    public BankAccount getAccount(String accountNumber, Integer ownerId) {
        final String no = Validator.accountNumber(accountNumber);
        return Tx.run(c -> load(c, no, ownerId));
    }

    // ------------------------------------------------------------------ money movement

    public void deposit(String accountNumber, BigDecimal amount, Integer ownerId) {
        final String no = Validator.accountNumber(accountNumber);
        Validator.requireValidAmount(amount);
        Tx.run(c -> {
            BankAccount a = load(c, no, ownerId);
            credit(c, a, amount, TransactionType.DEPOSIT, null, "Deposit");
            return null;
        });
    }

    public void withdraw(String accountNumber, BigDecimal amount, Integer ownerId) {
        final String no = Validator.accountNumber(accountNumber);
        Validator.requireValidAmount(amount);
        Tx.run(c -> {
            BankAccount a = load(c, no, ownerId);
            debit(c, a, amount, TransactionType.WITHDRAWAL, null, "Withdrawal");
            return null;
        });
    }

    /**
     * Atomic transfer: the debit, the credit and both ledger entries are committed together,
     * or everything is rolled back (see {@link Tx#run}).
     */
    public void transfer(String fromNumber, String toNumber, BigDecimal amount, Integer ownerId) {
        final String from = Validator.accountNumber(fromNumber);
        final String to = Validator.accountNumber(toNumber);
        Validator.requireValidAmount(amount);
        if (from.equals(to)) {
            throw new BankException("You cannot transfer money to the same account.");
        }
        Tx.run(c -> {
            BankAccount source = load(c, from, ownerId);
            BankAccount target = accountDao.findByNumber(c, to)
                    .orElseThrow(() -> new BankException("Destination account " + to + " does not exist."));
            debit(c, source, amount, TransactionType.TRANSFER_OUT, to, "Transfer to " + to);
            credit(c, target, amount, TransactionType.TRANSFER_IN, from, "Transfer from " + from);
            return null;
        });
    }

    // ------------------------------------------------------------------ statements

    /** The latest five transactions, newest first. */
    public List<Transaction> miniStatement(String accountNumber, Integer ownerId) {
        final String no = Validator.accountNumber(accountNumber);
        return Tx.run(c -> {
            load(c, no, ownerId);
            return txnDao.findLatest(c, no, 5);
        });
    }

    /** Full history, oldest first, each row carrying the persisted running balance. */
    public List<Transaction> fullStatement(String accountNumber, Integer ownerId) {
        final String no = Validator.accountNumber(accountNumber);
        return Tx.run(c -> {
            load(c, no, ownerId);
            return txnDao.findAll(c, no);
        });
    }

    // ------------------------------------------------------------------ helpers

    private BankAccount load(Connection c, String number, Integer ownerId) throws SQLException {
        BankAccount a = accountDao.findByNumber(c, number)
                .orElseThrow(() -> new BankException("Account " + number + " was not found."));
        if (ownerId != null && a.getCustomerId() != ownerId) {
            throw new BankException("Account " + number + " was not found.");
        }
        return a;
    }

    private void credit(Connection c, BankAccount a, BigDecimal amount, TransactionType type,
                        String related, String description) throws SQLException {
        a.deposit(amount);
        accountDao.updateBalance(c, a);
        txnDao.insert(c, a.getAccountNumber(), type, amount, a.getBalance(), related, description);
    }

    private void debit(Connection c, BankAccount a, BigDecimal amount, TransactionType type,
                       String related, String description) throws SQLException {
        BigDecimal fee = a.withdraw(amount);
        BigDecimal balanceBeforeFee = a.getBalance().add(fee);
        accountDao.updateBalance(c, a);
        txnDao.insert(c, a.getAccountNumber(), type, amount, balanceBeforeFee, related, description);
        if (fee.signum() > 0) {
            txnDao.insert(c, a.getAccountNumber(), TransactionType.OVERDRAFT_FEE, fee, a.getBalance(),
                    null, "Overdraft fee");
        }
    }
}
