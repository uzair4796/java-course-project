package com.fcc.bms.model;

import com.fcc.bms.exception.BankException;
import com.fcc.bms.util.Money;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class SavingsAccount extends BankAccount {
    private final BigDecimal interestRate;   // percent per year
    private final BigDecimal minimumBalance;

    public SavingsAccount(String accountNumber, int customerId, BigDecimal balance, AccountStatus status,
                          LocalDateTime createdAt, BigDecimal interestRate, BigDecimal minimumBalance) {
        super(accountNumber, customerId, balance, status, createdAt);
        this.interestRate = interestRate;
        this.minimumBalance = minimumBalance;
    }

    @Override public AccountType getType() { return AccountType.SAVINGS; }

    @Override protected BigDecimal calculateWithdrawalFee(BigDecimal amount) { return BigDecimal.ZERO; }

    @Override
    protected void checkWithdrawalRules(BigDecimal amount, BigDecimal fee) {
        if (getBalance().subtract(amount).compareTo(minimumBalance) < 0) {
            throw new BankException("Withdrawal denied: a savings account must keep a minimum balance of "
                    + Money.format(minimumBalance) + " (current balance: " + Money.format(getBalance()) + ").");
        }
    }

    @Override
    public String describeTerms() {
        return "Interest " + interestRate.stripTrailingZeros().toPlainString() + "% p.a., minimum balance "
                + Money.format(minimumBalance);
    }

    public BigDecimal getInterestRate() { return interestRate; }
    public BigDecimal getMinimumBalance() { return minimumBalance; }
}
