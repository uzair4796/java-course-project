package com.fcc.bms.model;

public enum TransactionType {
    DEPOSIT("Deposit", true),
    WITHDRAWAL("Withdrawal", false),
    TRANSFER_OUT("Transfer Out", false),
    TRANSFER_IN("Transfer In", true),
    OVERDRAFT_FEE("Overdraft Fee", false);

    private final String label;
    private final boolean credit;

    TransactionType(String label, boolean credit) { this.label = label; this.credit = credit; }

    public String getLabel() { return label; }
    /** True if the transaction increases the account balance. */
    public boolean isCredit() { return credit; }
}
