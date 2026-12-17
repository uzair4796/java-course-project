package com.fcc.bms.dao;

import com.fcc.bms.model.Transaction;
import com.fcc.bms.model.TransactionType;
import com.fcc.bms.util.DateUtil;
import com.fcc.bms.util.Money;

import java.math.BigDecimal;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class TransactionDao {
    private static final String COLUMNS = "txn_id, account_number, txn_type, amount_cents, "
            + "balance_after_cents, related_account, description, created_at";

    public void insert(Connection c, String accountNumber, TransactionType type, BigDecimal amount,
                       BigDecimal balanceAfter, String relatedAccount, String description) throws SQLException {
        String sql = "INSERT INTO transactions (account_number, txn_type, amount_cents, balance_after_cents, "
                + "related_account, description) VALUES (?,?,?,?,?,?)";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, accountNumber);
            ps.setString(2, type.name());
            ps.setLong(3, Money.toCents(amount));
            ps.setLong(4, Money.toCents(balanceAfter));
            ps.setString(5, relatedAccount);
            ps.setString(6, description);
            ps.executeUpdate();
        }
    }

    /** Newest first, at most {@code limit} rows. */
    public List<Transaction> findLatest(Connection c, String accountNumber, int limit) throws SQLException {
        String sql = "SELECT " + COLUMNS + " FROM transactions WHERE account_number = ? "
                + "ORDER BY txn_id DESC LIMIT ?";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, accountNumber);
            ps.setInt(2, limit);
            return readAll(ps);
        }
    }

    /** Oldest first so the running balance reads naturally. */
    public List<Transaction> findAll(Connection c, String accountNumber) throws SQLException {
        String sql = "SELECT " + COLUMNS + " FROM transactions WHERE account_number = ? ORDER BY txn_id ASC";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, accountNumber);
            return readAll(ps);
        }
    }

    private List<Transaction> readAll(PreparedStatement ps) throws SQLException {
        List<Transaction> list = new ArrayList<>();
        try (ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(new Transaction(rs.getLong("txn_id"), rs.getString("account_number"),
                        TransactionType.valueOf(rs.getString("txn_type")),
                        Money.fromCents(rs.getLong("amount_cents")),
                        Money.fromCents(rs.getLong("balance_after_cents")),
                        rs.getString("related_account"), rs.getString("description"),
                        DateUtil.parse(rs.getString("created_at"))));
            }
        }
        return list;
    }
}
