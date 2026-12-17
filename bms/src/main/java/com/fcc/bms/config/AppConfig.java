package com.fcc.bms.config;

import java.math.BigDecimal;

/** Central place for configuration values and banking-rule defaults. */
public final class AppConfig {
    private AppConfig() { }

    /** Override with -Dbms.db.url=jdbc:sqlite:/path/to/file.db if needed. */
    public static final String DB_URL = System.getProperty("bms.db.url", "jdbc:sqlite:bms.db");

    public static final BigDecimal MAX_TRANSACTION_AMOUNT = new BigDecimal("10000000.00");
    public static final BigDecimal DEFAULT_MIN_BALANCE = new BigDecimal("100.00");
    public static final BigDecimal DEFAULT_INTEREST_RATE = new BigDecimal("3.50");
    public static final BigDecimal DEFAULT_OVERDRAFT_LIMIT = new BigDecimal("500.00");
    public static final BigDecimal OVERDRAFT_FEE = new BigDecimal("5.00");

    public static final String DEFAULT_ADMIN_USERNAME = "admin";
    public static final String DEFAULT_ADMIN_PASSWORD = "admin123";
}
