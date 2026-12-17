package com.fcc.bms;

import com.fcc.bms.db.Database;
import com.fcc.bms.exception.BankException;
import com.fcc.bms.model.*;
import com.fcc.bms.service.*;
import java.math.BigDecimal;
import java.util.List;

public class BackendSmokeTest {
    static int ok = 0, bad = 0;
    static void expectFail(String label, Runnable r) {
        try { r.run(); bad++; System.out.println("FAIL (no error): " + label); }
        catch (BankException e) { ok++; System.out.println("ok  - " + label + " -> " + e.getMessage()); }
    }
    static void check(String label, boolean cond) { if (cond) { ok++; System.out.println("ok  - " + label); } else { bad++; System.out.println("FAIL: " + label); } }
    static BigDecimal d(String s) { return new BigDecimal(s); }

    /** Runs the business rules against a throw-away database file (your real bms.db is not touched). */
    public static void main(String[] a) throws Exception {
        java.nio.file.Path tmp = java.nio.file.Files.createTempFile("bms-test", ".db");
        System.setProperty("bms.db.url", "jdbc:sqlite:" + tmp);   // must be set before AppConfig loads
        Database.initialize();
        Database.initialize(); // idempotent
        AuthService auth = new AuthService();
        BankService bank = new BankService();
        check("admin login", auth.login("admin", "admin123", Role.ADMIN).role() == Role.ADMIN);
        expectFail("admin wrong password", () -> auth.login("admin", "nope", Role.ADMIN));
        expectFail("admin login on customer role", () -> auth.login("admin", "admin123", Role.CUSTOMER));

        Customer c1 = bank.createCustomer("Ali Khan", "35202-1234567-1", "ali@example.com", "0300 1234567", "12 Mall Road Lahore", "alikhan", "1234");
        Customer c2 = bank.createCustomer("Sara Ahmed", "3520212345672", "sara@example.com", "+923001234568", "5 Canal View Lahore", "sara_a", "4321");
        expectFail("duplicate NID", () -> bank.createCustomer("Ali Two", "3520212345671", "x@example.com", "03001234567", "Somewhere 1", "alitwo", "1234"));
        expectFail("duplicate email", () -> bank.createCustomer("Ali Two", "3520212345679", "ALI@example.com", "03001234567", "Somewhere 1", "alitwo", "1234"));
        expectFail("duplicate username", () -> bank.createCustomer("Ali Two", "3520212345679", "x@example.com", "03001234567", "Somewhere 1", "ALIKHAN", "1234"));
        expectFail("blank name", () -> bank.createCustomer("   ", "3520212345679", "x@example.com", "03001234567", "Somewhere 1", "abcd", "1234"));
        expectFail("bad PIN", () -> bank.createCustomer("Bob Bee", "3520212345679", "x@example.com", "03001234567", "Somewhere 1", "abcd", "12ab"));
        check("customer login", auth.login("alikhan", "1234", Role.CUSTOMER).customerId() == c1.getCustomerId());

        BankAccount sav = bank.openAccount(c1.getCustomerId(), AccountType.SAVINGS, d("1000"), d("3.5"), d("100"), null);
        BankAccount chk = bank.openAccount(c1.getCustomerId(), AccountType.CHECKING, d("50"), null, null, d("500"));
        BankAccount other = bank.openAccount(c2.getCustomerId(), AccountType.SAVINGS, d("500"), d("3.5"), d("100"), null);
        check("account numbers", sav.getAccountNumber().equals("ACC-0001") && chk.getAccountNumber().equals("ACC-0002"));
        expectFail("savings opening below min", () -> bank.openAccount(c1.getCustomerId(), AccountType.SAVINGS, d("10"), d("3"), d("100"), null));

        String S = sav.getAccountNumber(), C = chk.getAccountNumber(), O = other.getAccountNumber();
        bank.deposit(S, d("250.50"), c1.getCustomerId());
        check("deposit balance 1250.50", bank.getAccount(S, null).getBalance().compareTo(d("1250.50")) == 0);
        expectFail("deposit zero", () -> bank.deposit(S, BigDecimal.ZERO, null));
        expectFail("deposit negative", () -> bank.deposit(S, d("-5"), null));
        expectFail("deposit 3 decimals", () -> bank.deposit(S, d("1.234"), null));
        expectFail("deposit too large", () -> bank.deposit(S, d("99999999"), null));
        expectFail("customer touching someone else's account", () -> bank.deposit(O, d("5"), c1.getCustomerId()));

        expectFail("savings breaches min balance", () -> bank.withdraw(S, d("1200"), null));
        bank.withdraw(S, d("1150.50"), null);
        check("savings at exactly min balance 100", bank.getAccount(S, null).getBalance().compareTo(d("100")) == 0);

        bank.withdraw(C, d("100"), null); // 50 -> -50 uses overdraft, fee 5 -> -55
        check("overdraft fee applied (-55.00)", bank.getAccount(C, null).getBalance().compareTo(d("-55")) == 0);
        expectFail("overdraft limit exceeded", () -> bank.withdraw(C, d("450"), null));
        check("balance unchanged after rejected withdrawal", bank.getAccount(C, null).getBalance().compareTo(d("-55")) == 0);

        // transfers
        BigDecimal beforeS = bank.getAccount(S, null).getBalance(), beforeO = bank.getAccount(O, null).getBalance();
        expectFail("transfer same account", () -> bank.transfer(S, S, d("1"), null));
        expectFail("transfer to missing account", () -> bank.transfer(S, "ACC-9999", d("1"), null));
        expectFail("transfer breaking min balance (rolled back)", () -> bank.transfer(S, O, d("50"), null));
        check("no partial update after failed transfer", bank.getAccount(S, null).getBalance().compareTo(beforeS) == 0
                && bank.getAccount(O, null).getBalance().compareTo(beforeO) == 0);
        bank.deposit(S, d("400"), null);
        bank.transfer(S, O, d("300"), c1.getCustomerId());
        check("transfer debit 200", bank.getAccount(S, null).getBalance().compareTo(d("200")) == 0);
        check("transfer credit 800", bank.getAccount(O, null).getBalance().compareTo(d("800")) == 0);
        expectFail("customer transferring from someone else's account", () -> bank.transfer(O, S, d("1"), c1.getCustomerId()));

        // statuses
        bank.changeStatus(O, AccountStatus.FROZEN);
        expectFail("deposit to frozen", () -> bank.deposit(O, d("1"), null));
        expectFail("withdraw from frozen", () -> bank.withdraw(O, d("1"), null));
        expectFail("transfer into frozen (rolled back)", () -> bank.transfer(S, O, d("10"), null));
        check("source unchanged after rejected transfer into frozen", bank.getAccount(S, null).getBalance().compareTo(d("200")) == 0);
        bank.changeStatus(O, AccountStatus.ACTIVE);
        bank.changeStatus(O, AccountStatus.FROZEN);
        bank.changeStatus(O, AccountStatus.ACTIVE);
        expectFail("already active", () -> bank.changeStatus(O, AccountStatus.ACTIVE));
        expectFail("overdrawn account cannot close", () -> bank.changeStatus(C, AccountStatus.CLOSED));
        bank.changeStatus(O, AccountStatus.CLOSED);
        check("closed -> balance zero", bank.getAccount(O, null).getBalance().signum() == 0 && bank.getAccount(O, null).getStatus() == AccountStatus.CLOSED);
        expectFail("deposit to closed", () -> bank.deposit(O, d("1"), null));
        expectFail("reopen closed", () -> bank.changeStatus(O, AccountStatus.ACTIVE));

        // statements
        List<Transaction> mini = bank.miniStatement(S, c1.getCustomerId());
        check("mini statement has <=5 rows, newest first", mini.size() == 5 && mini.get(0).getId() > mini.get(1).getId());
        List<Transaction> full = bank.fullStatement(S, null);
        System.out.println("full statement of " + S + ":");
        for (Transaction t : full) System.out.println("   " + t.getDisplayId() + " " + t.getType() + " " + t.getAmount() + " -> " + t.getBalanceAfter() + " " + t.getDescription());
        check("last running balance matches account balance", full.get(full.size()-1).getBalanceAfter().compareTo(bank.getAccount(S, null).getBalance()) == 0);
        List<Transaction> fc = bank.fullStatement(C, null);
        check("checking statement includes fee row", fc.stream().anyMatch(t -> t.getType() == TransactionType.OVERDRAFT_FEE));

        // PIN change
        User u = auth.login("alikhan", "1234", Role.CUSTOMER);
        expectFail("wrong old PIN", () -> auth.changeSecret(u, "0000", "5555", "5555"));
        expectFail("mismatch confirm", () -> auth.changeSecret(u, "1234", "5555", "5556"));
        expectFail("bad new PIN", () -> auth.changeSecret(u, "1234", "abcd", "abcd"));
        auth.changeSecret(u, "1234", "5555", "5555");
        expectFail("old PIN no longer works", () -> auth.login("alikhan", "1234", Role.CUSTOMER));
        check("new PIN works", auth.login("alikhan", "5555", Role.CUSTOMER) != null);

        // persistence: close and reopen DB is implicit (each op opens a new connection); reload list
        check("customers persisted", bank.listCustomers().size() == 2);
        System.out.println("\nRESULT: " + ok + " passed, " + bad + " failed");
        java.nio.file.Files.deleteIfExists(tmp);
        if (bad > 0) System.exit(1);
    }
}
