package com.fcc.bms.util;

import com.fcc.bms.config.AppConfig;
import com.fcc.bms.exception.BankException;
import com.fcc.bms.model.Role;

import java.math.BigDecimal;
import java.util.regex.Pattern;

/** Input validation used by both the UI (early feedback) and the services (authoritative check). */
public final class Validator {
    private Validator() { }

    private static final Pattern NAME = Pattern.compile("^\\p{L}[\\p{L} .'-]{1,59}$");
    private static final Pattern EMAIL = Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");
    private static final Pattern USERNAME = Pattern.compile("^[A-Za-z][A-Za-z0-9_]{3,19}$");
    private static final Pattern ACCOUNT_NO = Pattern.compile("^ACC-\\d{4,}$");
    private static final Pattern MONEY = Pattern.compile("^\\d{1,10}(\\.\\d{1,2})?$");
    private static final Pattern RATE = Pattern.compile("^\\d{1,3}(\\.\\d{1,2})?$");

    private static String clean(String field, String value) {
        if (value == null || value.isBlank()) {
            throw new BankException(field + " is required.");
        }
        return value.trim();
    }

    public static String name(String value) {
        String v = clean("Full name", value);
        if (!NAME.matcher(v).matches()) {
            throw new BankException("Full name must be 2-60 characters and contain only letters, spaces, . ' or -.");
        }
        return v;
    }

    /** National ID (CNIC): exactly 13 digits, dashes allowed. Returns the digits only. */
    public static String nationalId(String value) {
        String v = clean("National ID", value).replace("-", "");
        if (!v.matches("\\d{13}")) {
            throw new BankException("National ID must be exactly 13 digits (dashes are optional).");
        }
        return v;
    }

    public static String email(String value) {
        String v = clean("Email", value);
        if (v.length() > 80 || !EMAIL.matcher(v).matches()) {
            throw new BankException("Please enter a valid email address.");
        }
        return v.toLowerCase();
    }

    public static String phone(String value) {
        String v = clean("Phone", value).replaceAll("[\\s-]", "");
        if (!v.matches("\\+?\\d{10,15}")) {
            throw new BankException("Phone must contain 10-15 digits (an optional leading + is allowed).");
        }
        return v;
    }

    public static String address(String value) {
        String v = clean("Address", value);
        if (v.length() < 5 || v.length() > 120) {
            throw new BankException("Address must be between 5 and 120 characters.");
        }
        return v;
    }

    public static String username(String value) {
        String v = clean("Username", value);
        if (!USERNAME.matcher(v).matches()) {
            throw new BankException("Username must be 4-20 characters, start with a letter and use only "
                    + "letters, digits or underscores.");
        }
        return v;
    }

    /** Customers use a 4-6 digit PIN. Administrators use a password of at least 6 characters. */
    public static void secret(Role role, String value) {
        if (value == null || value.isBlank()) {
            throw new BankException(role == Role.CUSTOMER ? "PIN is required." : "Password is required.");
        }
        if (role == Role.CUSTOMER) {
            if (!value.matches("\\d{4,6}")) {
                throw new BankException("PIN must be 4 to 6 digits (numbers only).");
            }
        } else if (value.length() < 6 || value.length() > 40 || value.contains(" ")) {
            throw new BankException("Password must be 6-40 characters with no spaces.");
        }
    }

    public static String accountNumber(String value) {
        if (value == null || value.isBlank()) {
            throw new BankException("Account number is required.");
        }
        String v = value.trim().toUpperCase();
        if (!ACCOUNT_NO.matcher(v).matches()) {
            throw new BankException("Account number must look like ACC-0042.");
        }
        return v;
    }

    /** Parses a positive monetary amount typed by the user. */
    public static BigDecimal parseAmount(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new BankException("Please enter an amount.");
        }
        String v = raw.trim();
        if (!MONEY.matcher(v).matches()) {
            throw new BankException("Amount must be a plain number such as 250 or 250.75 "
                    + "(no letters, symbols, negatives or more than 2 decimals).");
        }
        BigDecimal amount = new BigDecimal(v);
        requireValidAmount(amount);
        return amount;
    }

    /** Parses an optional-zero money value such as an initial deposit or an overdraft limit. */
    public static BigDecimal parseNonNegative(String field, String raw) {
        if (raw == null || raw.isBlank()) {
            throw new BankException(field + " is required (use 0 for none).");
        }
        String v = raw.trim();
        if (!MONEY.matcher(v).matches()) {
            throw new BankException(field + " must be a plain number such as 100 or 100.50.");
        }
        BigDecimal value = new BigDecimal(v);
        if (value.compareTo(AppConfig.MAX_TRANSACTION_AMOUNT) > 0) {
            throw new BankException(field + " is too large.");
        }
        return value;
    }

    public static BigDecimal parseRate(String raw) {
        if (raw == null || !RATE.matcher(raw.trim()).matches()) {
            throw new BankException("Interest rate must be a number between 0 and 100.");
        }
        BigDecimal rate = new BigDecimal(raw.trim());
        if (rate.compareTo(new BigDecimal("100")) > 0) {
            throw new BankException("Interest rate must be a number between 0 and 100.");
        }
        return rate;
    }

    /** Backend check applied to every deposit, withdrawal and transfer amount. */
    public static void requireValidAmount(BigDecimal amount) {
        if (amount == null) {
            throw new BankException("Please enter an amount.");
        }
        if (amount.signum() <= 0) {
            throw new BankException("Amount must be greater than zero.");
        }
        if (amount.scale() > 2) {
            throw new BankException("Amount cannot have more than 2 decimal places.");
        }
        if (amount.compareTo(AppConfig.MAX_TRANSACTION_AMOUNT) > 0) {
            throw new BankException("Amount exceeds the maximum allowed per transaction ("
                    + Money.format(AppConfig.MAX_TRANSACTION_AMOUNT) + ").");
        }
    }
}
