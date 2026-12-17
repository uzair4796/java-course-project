package com.fcc.bms.exception;

/** A database failure translated into a user-friendly message (the cause holds technical details). */
public class DataAccessException extends BankException {
    private static final long serialVersionUID = 1L;

    public DataAccessException(String message, Throwable cause) { super(message, cause); }
}
