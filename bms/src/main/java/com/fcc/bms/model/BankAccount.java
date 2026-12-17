package com.fcc.bms.model;

import com.fcc.bms.exception.BankException;
import com.fcc.bms.util.Money;
import com.fcc.bms.util.Validator;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Shared behaviour of all accounts. Subclasses supply the type-specific withdrawal rules
 * (polymorphism). Status and amount rules are enforced here in the backend, not in the UI.
 */
public abstract class BankAccount {
    private final String accountNumber;
    private final int customerId;
    private BigDecimal balance;
    private AccountStatus status;
    private final LocalDateTime createdAt;

    protected BankAccount(String accountNumber, int customerId, BigDecimal balance,
                          AccountStatus status, LocalDateTime createdAt) {
        this.accountNumber = accountNumber;
        this.customerId = customerId;
        this.balance = balance;
        this.status = status;
        this.createdAt = createdAt;
    }

    public abstract AccountType getType();

    /** Fee charged in addition to the withdrawn amount (zero if none). */
    protected abstract BigDecimal calculateWithdrawalFee(BigDecimal amount);

    /** Throws BankException if the withdrawal (plus fee) violates this account type's rules. */
    protected abstract void checkWithdrawalRules(BigDecimal amount, BigDecimal fee);

    /** Human-readable summary of the account's terms. */
    public abstract String describeTerms();

    public void deposit(BigDecimal amount) {
        requireActive();
        Validator.requireValidAmount(amount);
        balance = balance.add(amount);
    }

    /** Withdraws the amount and returns the fee that was charged on top of it. */
    public BigDecimal withdraw(BigDecimal amount) {
        requireActive();
        Validator.requireValidAmount(amount);
        BigDecimal fee = calculateWithdrawalFee(amount);
        checkWithdrawalRules(amount, fee);
        balance = balance.subtract(amount).subtract(fee);
        return fee;
    }

    /** Freeze or re-activate. Closing goes through {@link #closeAccount()} because it pays out the balance. */
    public void changeStatus(AccountStatus newStatus) {
        if (status == AccountStatus.CLOSED) {
            throw new BankException("Account " + accountNumber + " is closed and cannot be changed.");
        }
        if (newStatus == AccountStatus.CLOSED) {
            throw new BankException("Use the close operation to close an account.");
        }
        if (newStatus == status) {
            throw new BankException("Account " + accountNumber + " is already " + status + ".");
        }
        status = newStatus;
    }

    /**
     * Closes the account. Any positive balance is paid out to the customer (returned to the caller so a
     * ledger entry can be written). An account that is overdrawn cannot be closed.
     */
    public BigDecimal closeAccount() {
        if (status == AccountStatus.CLOSED) {
            throw new BankException("Account " + accountNumber + " is already closed.");
        }
        if (balance.signum() < 0) {
            throw new BankException("Account " + accountNumber + " is overdrawn by "
                    + Money.format(balance.negate()) + " and cannot be closed until the overdraft is repaid.");
        }
        BigDecimal payout = balance;
        balance = BigDecimal.ZERO;
        status = AccountStatus.CLOSED;
        return payout;
    }

    public void requireActive() {
        if (status != AccountStatus.ACTIVE) {
            throw new BankException("Account " + accountNumber + " is " + status
                    + " and cannot perform transactions.");
        }
    }

    public String getAccountNumber() { return accountNumber; }
    public int getCustomerId() { return customerId; }
    public BigDecimal getBalance() { return balance; }
    public AccountStatus getStatus() { return status; }
    public LocalDateTime getCreatedAt() { return createdAt; }

    @Override public String toString() { return accountNumber + " (" + getType() + ")"; }
}
