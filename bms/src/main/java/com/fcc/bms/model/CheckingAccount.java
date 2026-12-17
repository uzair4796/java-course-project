package com.fcc.bms.model;

import com.fcc.bms.exception.BankException;
import com.fcc.bms.util.Money;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class CheckingAccount extends BankAccount {
    private final BigDecimal overdraftLimit;
    private final BigDecimal overdraftFee;

    public CheckingAccount(String accountNumber, int customerId, BigDecimal balance, AccountStatus status,
                           LocalDateTime createdAt, BigDecimal overdraftLimit, BigDecimal overdraftFee) {
        super(accountNumber, customerId, balance, status, createdAt);
        this.overdraftLimit = overdraftLimit;
        this.overdraftFee = overdraftFee;
    }

    @Override public AccountType getType() { return AccountType.CHECKING; }

    /** The fee applies whenever the withdrawal leaves the balance below zero (overdraft used). */
    @Override
    protected BigDecimal calculateWithdrawalFee(BigDecimal amount) {
        return getBalance().subtract(amount).signum() < 0 ? overdraftFee : BigDecimal.ZERO;
    }

    @Override
    protected void checkWithdrawalRules(BigDecimal amount, BigDecimal fee) {
        BigDecimal resulting = getBalance().subtract(amount).subtract(fee);
        if (resulting.compareTo(overdraftLimit.negate()) < 0) {
            throw new BankException("Withdrawal denied: it would exceed the overdraft limit of "
                    + Money.format(overdraftLimit) + (fee.signum() > 0
                    ? " (an overdraft fee of " + Money.format(fee) + " would also apply)." : "."));
        }
    }

    @Override
    public String describeTerms() {
        return "Overdraft limit " + Money.format(overdraftLimit) + ", overdraft fee " + Money.format(overdraftFee);
    }

    public BigDecimal getOverdraftLimit() { return overdraftLimit; }
    public BigDecimal getOverdraftFee() { return overdraftFee; }
}
