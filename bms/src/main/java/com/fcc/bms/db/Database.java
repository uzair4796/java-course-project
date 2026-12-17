package com.fcc.bms.db;

import com.fcc.bms.config.AppConfig;
import com.fcc.bms.dao.UserDao;
import com.fcc.bms.exception.DataAccessException;
import com.fcc.bms.model.Role;
import com.fcc.bms.util.PasswordHasher;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

/** The only place that knows how to connect to the database and create the schema. */
public final class Database {
    private Database() { }

    public static Connection getConnection() throws SQLException {
        Connection c = DriverManager.getConnection(AppConfig.DB_URL);
        try (Statement st = c.createStatement()) {
            st.execute("PRAGMA foreign_keys = ON");
            st.execute("PRAGMA busy_timeout = 5000");
        } catch (SQLException e) {
            c.close();
            throw e;
        }
        return c;
    }

    /** Creates tables if missing and seeds the default administrator on first run. */
    public static void initialize() {
        try (Connection c = getConnection(); Statement st = c.createStatement()) {
            for (String sql : readSchema().split(";")) {
                if (!sql.isBlank()) {
                    st.execute(sql);
                }
            }
            UserDao users = new UserDao();
            if (users.countByRole(c, Role.ADMIN) == 0) {
                String salt = PasswordHasher.newSalt();
                users.insert(c, AppConfig.DEFAULT_ADMIN_USERNAME,
                        PasswordHasher.hash(AppConfig.DEFAULT_ADMIN_PASSWORD, salt), salt, Role.ADMIN, null);
            }
        } catch (SQLException | IOException e) {
            throw new DataAccessException("The database could not be opened or initialised. "
                    + "Check that the application folder is writable and restart.", e);
        }
    }

    private static String readSchema() throws IOException {
        try (InputStream in = Database.class.getResourceAsStream("/db/schema.sql")) {
            if (in == null) {
                throw new IOException("schema.sql was not found on the classpath");
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
