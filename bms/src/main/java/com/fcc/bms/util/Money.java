package com.fcc.bms.util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;

/** Conversions between BigDecimal money values and the integer cents stored in the database. */
public final class Money {
    private Money() { }

    public static long toCents(BigDecimal value) {
        return value.setScale(2, RoundingMode.UNNECESSARY).movePointRight(2).longValueExact();
    }

    public static BigDecimal fromCents(long cents) {
        return BigDecimal.valueOf(cents, 2);
    }

    public static String format(BigDecimal value) {
        return String.format(Locale.US, "%,.2f", value);
    }
}
