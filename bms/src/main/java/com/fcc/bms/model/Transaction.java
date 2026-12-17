package com.fcc.bms.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** An immutable record of one persisted ledger entry. */
public class Transaction {
    private final long id;
    private final String accountNumber;
    private final TransactionType type;
    private final BigDecimal amount;
    private final BigDecimal balanceAfter;
    private final String relatedAccount;
    private final String description;
    private final LocalDateTime timestamp;

    public Transaction(long id, String accountNumber, TransactionType type, BigDecimal amount,
                       BigDecimal balanceAfter, String relatedAccount, String description,
                       LocalDateTime timestamp) {
        this.id = id;
        this.accountNumber = accountNumber;
        this.type = type;
        this.amount = amount;
        this.balanceAfter = balanceAfter;
        this.relatedAccount = relatedAccount;
        this.description = description;
        this.timestamp = timestamp;
    }

    public long getId() { return id; }
    public String getDisplayId() { return String.format("TXN-%06d", id); }
    public String getAccountNumber() { return accountNumber; }
    public TransactionType getType() { return type; }
    public BigDecimal getAmount() { return amount; }
    public BigDecimal getBalanceAfter() { return balanceAfter; }
    public String getRelatedAccount() { return relatedAccount; }
    public String getDescription() { return description; }
    public LocalDateTime getTimestamp() { return timestamp; }
}
