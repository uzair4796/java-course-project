package com.fcc.bms.dao;

import com.fcc.bms.model.Customer;
import com.fcc.bms.util.DateUtil;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class CustomerDao {
    private static final String COLUMNS = "customer_id, full_name, national_id, email, phone, address, created_at";

    public int insert(Connection c, Customer cu) throws SQLException {
        String sql = "INSERT INTO customers (full_name, national_id, email, phone, address) VALUES (?,?,?,?,?)";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, cu.getFullName());
            ps.setString(2, cu.getNationalId());
            ps.setString(3, cu.getEmail());
            ps.setString(4, cu.getPhone());
            ps.setString(5, cu.getAddress());
            ps.executeUpdate();
        }
        // Same connection, same transaction, so this is the id of the row just inserted.
        try (PreparedStatement ps = c.prepareStatement("SELECT last_insert_rowid()");
             ResultSet rs = ps.executeQuery()) {
            if (rs.next()) {
                return rs.getInt(1);
            }
        }
        throw new SQLException("No customer id was generated");
    }

    public void update(Connection c, Customer cu) throws SQLException {
        String sql = "UPDATE customers SET full_name = ?, email = ?, phone = ?, address = ? WHERE customer_id = ?";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, cu.getFullName());
            ps.setString(2, cu.getEmail());
            ps.setString(3, cu.getPhone());
            ps.setString(4, cu.getAddress());
            ps.setInt(5, cu.getCustomerId());
            if (ps.executeUpdate() != 1) {
                throw new SQLException("Customer row missing");
            }
        }
    }

    public Optional<Customer> findById(Connection c, int id) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT " + COLUMNS + " FROM customers WHERE customer_id = ?")) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        }
    }

    public List<Customer> findAll(Connection c) throws SQLException {
        List<Customer> list = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT " + COLUMNS + " FROM customers ORDER BY customer_id");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(map(rs));
            }
        }
        return list;
    }

    public boolean existsByNationalId(Connection c, String nationalId, int excludeId) throws SQLException {
        return exists(c, "SELECT 1 FROM customers WHERE national_id = ? AND customer_id <> ?", nationalId, excludeId);
    }

    public boolean existsByEmail(Connection c, String email, int excludeId) throws SQLException {
        return exists(c, "SELECT 1 FROM customers WHERE email = ? AND customer_id <> ?", email, excludeId);
    }

    private boolean exists(Connection c, String sql, String value, int excludeId) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, value);
            ps.setInt(2, excludeId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    private Customer map(ResultSet rs) throws SQLException {
        return new Customer(rs.getInt("customer_id"), rs.getString("full_name"), rs.getString("national_id"),
                rs.getString("email"), rs.getString("phone"), rs.getString("address"),
                DateUtil.parse(rs.getString("created_at")));
    }
}
