package com.fcc.bms.dao;

import com.fcc.bms.model.*;
import com.fcc.bms.util.DateUtil;
import com.fcc.bms.util.Money;

import java.math.BigDecimal;
import java.sql.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class AccountDao {
    private static final String COLUMNS = "account_number, customer_id, account_type, balance_cents, status, "
            + "interest_rate, min_balance_cents, overdraft_limit_cents, overdraft_fee_cents, created_at";

    /** Next account number such as ACC-0042. Call inside the same transaction as the insert. */
    public String nextAccountNumber(Connection c) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT COALESCE(MAX(account_id), 0) + 1 FROM accounts");
             ResultSet rs = ps.executeQuery()) {
            rs.next();
            return String.format("ACC-%04d", rs.getInt(1));
        }
    }

    public void insert(Connection c, BankAccount a) throws SQLException {
        String sql = "INSERT INTO accounts (account_number, customer_id, account_type, balance_cents, status, "
                + "interest_rate, min_balance_cents, overdraft_limit_cents, overdraft_fee_cents) "
                + "VALUES (?,?,?,?,?,?,?,?,?)";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, a.getAccountNumber());
            ps.setInt(2, a.getCustomerId());
            ps.setString(3, a.getType().name());
            ps.setLong(4, Money.toCents(a.getBalance()));
            ps.setString(5, a.getStatus().name());
            if (a instanceof SavingsAccount s) {
                ps.setDouble(6, s.getInterestRate().doubleValue());
                ps.setLong(7, Money.toCents(s.getMinimumBalance()));
                ps.setNull(8, Types.INTEGER);
                ps.setNull(9, Types.INTEGER);
            } else if (a instanceof CheckingAccount k) {
                ps.setNull(6, Types.REAL);
                ps.setNull(7, Types.INTEGER);
                ps.setLong(8, Money.toCents(k.getOverdraftLimit()));
                ps.setLong(9, Money.toCents(k.getOverdraftFee()));
            }
            ps.executeUpdate();
        }
    }

    public Optional<BankAccount> findByNumber(Connection c, String accountNumber) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT " + COLUMNS + " FROM accounts WHERE account_number = ?")) {
            ps.setString(1, accountNumber);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        }
    }

    public List<BankAccount> findByCustomer(Connection c, int customerId) throws SQLException {
        List<BankAccount> list = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT " + COLUMNS + " FROM accounts WHERE customer_id = ? ORDER BY account_id")) {
            ps.setInt(1, customerId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(map(rs));
                }
            }
        }
        return list;
    }

    public List<BankAccount> findAll(Connection c) throws SQLException {
        List<BankAccount> list = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement("SELECT " + COLUMNS + " FROM accounts ORDER BY account_id");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(map(rs));
            }
        }
        return list;
    }

    public void updateBalance(Connection c, BankAccount a) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "UPDATE accounts SET balance_cents = ? WHERE account_number = ?")) {
            ps.setLong(1, Money.toCents(a.getBalance()));
            ps.setString(2, a.getAccountNumber());
            requireOneRow(ps.executeUpdate());
        }
    }

    public void updateStatus(Connection c, BankAccount a) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "UPDATE accounts SET status = ? WHERE account_number = ?")) {
            ps.setString(1, a.getStatus().name());
            ps.setString(2, a.getAccountNumber());
            requireOneRow(ps.executeUpdate());
        }
    }

    private void requireOneRow(int rows) throws SQLException {
        if (rows != 1) {
            throw new SQLException("Account row missing");
        }
    }

    /** Factory: builds the right subclass from a row. */
    private BankAccount map(ResultSet rs) throws SQLException {
        String number = rs.getString("account_number");
        int customerId = rs.getInt("customer_id");
        BigDecimal balance = Money.fromCents(rs.getLong("balance_cents"));
        AccountStatus status = AccountStatus.valueOf(rs.getString("status"));
        LocalDateTime created = DateUtil.parse(rs.getString("created_at"));
        AccountType type = AccountType.valueOf(rs.getString("account_type"));
        return switch (type) {
            case SAVINGS -> new SavingsAccount(number, customerId, balance, status, created,
                    BigDecimal.valueOf(rs.getDouble("interest_rate")),
                    Money.fromCents(rs.getLong("min_balance_cents")));
            case CHECKING -> new CheckingAccount(number, customerId, balance, status, created,
                    Money.fromCents(rs.getLong("overdraft_limit_cents")),
                    Money.fromCents(rs.getLong("overdraft_fee_cents")));
        };
    }
}
