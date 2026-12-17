package com.fcc.bms.dao;

import com.fcc.bms.model.Role;
import com.fcc.bms.model.User;

import java.sql.*;
import java.util.Optional;

public class UserDao {
    private static final String COLUMNS = "user_id, username, password_hash, salt, role, customer_id";

    public void insert(Connection c, String username, String hash, String salt, Role role, Integer customerId)
            throws SQLException {
        String sql = "INSERT INTO users (username, password_hash, salt, role, customer_id) VALUES (?,?,?,?,?)";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, username);
            ps.setString(2, hash);
            ps.setString(3, salt);
            ps.setString(4, role.name());
            if (customerId == null) {
                ps.setNull(5, Types.INTEGER);
            } else {
                ps.setInt(5, customerId);
            }
            ps.executeUpdate();
        }
    }

    public Optional<User> findByUsername(Connection c, String username) throws SQLException {
        return findOne(c, "SELECT " + COLUMNS + " FROM users WHERE username = ?", username);
    }

    public Optional<User> findById(Connection c, int id) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT " + COLUMNS + " FROM users WHERE user_id = ?")) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        }
    }

    public boolean existsByUsername(Connection c, String username) throws SQLException {
        return findByUsername(c, username).isPresent();
    }

    public int countByRole(Connection c, Role role) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT COUNT(*) FROM users WHERE role = ?")) {
            ps.setString(1, role.name());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    public void updateSecret(Connection c, int userId, String hash, String salt) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "UPDATE users SET password_hash = ?, salt = ? WHERE user_id = ?")) {
            ps.setString(1, hash);
            ps.setString(2, salt);
            ps.setInt(3, userId);
            if (ps.executeUpdate() != 1) {
                throw new SQLException("User row missing");
            }
        }
    }

    private Optional<User> findOne(Connection c, String sql, String param) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, param);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        }
    }

    private User map(ResultSet rs) throws SQLException {
        int cid = rs.getInt("customer_id");
        Integer customerId = rs.wasNull() ? null : cid;
        return new User(rs.getInt("user_id"), rs.getString("username"), rs.getString("password_hash"),
                rs.getString("salt"), Role.valueOf(rs.getString("role")), customerId);
    }
}
