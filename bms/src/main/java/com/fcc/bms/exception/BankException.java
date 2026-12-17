package com.fcc.bms.exception;

/** A business-rule or validation failure. The message is safe to show to end users. */
public class BankException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public BankException(String message) { super(message); }
    public BankException(String message, Throwable cause) { super(message, cause); }
}
