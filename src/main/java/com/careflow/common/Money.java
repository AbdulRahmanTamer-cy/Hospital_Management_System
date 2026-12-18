package com.careflow.common;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/** Helpers for monetary amounts. All money in CareFlow is a {@link BigDecimal} with two decimals. */
public final class Money {

    public static final String CURRENCY = "EGP";

    private static final DecimalFormat FORMAT =
            new DecimalFormat("#,##0.00", DecimalFormatSymbols.getInstance(Locale.US));

    private Money() {
    }

    public static BigDecimal of(String amount) {
        return normalize(new BigDecimal(amount));
    }

    public static BigDecimal of(double amount) {
        return normalize(BigDecimal.valueOf(amount));
    }

    public static BigDecimal normalize(BigDecimal amount) {
        return (amount == null ? BigDecimal.ZERO : amount).setScale(2, RoundingMode.HALF_UP);
    }

    public static String format(BigDecimal amount) {
        synchronized (FORMAT) {
            return CURRENCY + " " + FORMAT.format(normalize(amount));
        }
    }

    public static boolean isPositive(BigDecimal amount) {
        return amount != null && amount.signum() > 0;
    }
}
