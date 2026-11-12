package com.AlloBank.Split_Bill.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;

public final class ServiceCharge {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private ServiceCharge() {}

    /** Sum of the code points of the lowercase username, modulo 10 (a value from 0 to 9). */
    public static int percentageFor(String githubUsername) {
        int sum = githubUsername.toLowerCase(Locale.ROOT).codePoints().sum();
        return sum % 10;
    }

    /** {@code pct}% of {@code total}, rounded half-up to 2 decimals. */
    public static BigDecimal amountFor(BigDecimal total, int pct) {
        return total.multiply(BigDecimal.valueOf(pct)).divide(HUNDRED, 2, RoundingMode.HALF_UP);
    }
}
