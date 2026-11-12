package com.AlloBank.Split_Bill.service;

import com.AlloBank.Split_Bill.domain.Money;
import com.AlloBank.Split_Bill.exception.BadRequestException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

public final class SplitCalculator {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private SplitCalculator() {}

    public static Map<String, BigDecimal> equal(BigDecimal total, Collection<String> people) {
        Map<String, BigDecimal> weights = new LinkedHashMap<>();
        people.forEach(p -> weights.put(p, BigDecimal.ONE));
        return allocate(total, weights);
    }

    public static Map<String, BigDecimal> byPercentage(BigDecimal total, Map<String, BigDecimal> percentages) {
        BigDecimal sum = BigDecimal.ZERO;
        for (Map.Entry<String, BigDecimal> e : percentages.entrySet()) {
            if (e.getValue().signum() <= 0) {
                throw new BadRequestException("Percentage for " + e.getKey() + " must be positive");
            }
            sum = sum.add(e.getValue());
        }
        if (sum.compareTo(HUNDRED) != 0) {
            throw new BadRequestException("Percentages must add up to 100 but add up to " + sum.stripTrailingZeros().toPlainString());
        }
        return allocate(total, percentages);
    }

    public static Map<String, BigDecimal> exact(BigDecimal total, Map<String, BigDecimal> amounts) {
        Map<String, BigDecimal> shares = new LinkedHashMap<>();
        BigDecimal sum = Money.ZERO;
        for (Map.Entry<String, BigDecimal> e : amounts.entrySet()) {
            BigDecimal share = Money.of(e.getValue(), "Share for " + e.getKey());
            if (share.signum() <= 0) {
                throw new BadRequestException("Share for " + e.getKey() + " must be positive");
            }
            shares.put(e.getKey(), share);
            sum = sum.add(share);
        }
        if (sum.compareTo(total) != 0) {
            throw new BadRequestException("Exact shares add up to " + sum.toPlainString()
                    + " but the expense amount is " + total.toPlainString());
        }
        return shares;
    }


    static Map<String, BigDecimal> allocate(BigDecimal total, Map<String, BigDecimal> weights) {
        BigDecimal totalCents = total.setScale(Money.SCALE, RoundingMode.UNNECESSARY).movePointRight(Money.SCALE);
        BigDecimal weightSum = weights.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);

        Map<String, BigDecimal> cents = new LinkedHashMap<>();
        Map<String, BigDecimal> fractions = new LinkedHashMap<>();
        BigDecimal allocated = BigDecimal.ZERO;

        for (Map.Entry<String, BigDecimal> e : weights.entrySet()) {
            BigDecimal raw = totalCents.multiply(e.getValue());                       // exact, may have many digits
            BigDecimal whole = raw.divideToIntegralValue(weightSum).setScale(0, RoundingMode.UNNECESSARY);
            cents.put(e.getKey(), whole);
            fractions.put(e.getKey(), raw.remainder(weightSum));                      // what we rounded away (scaled)
            allocated = allocated.add(whole);
        }

        int leftover = totalCents.subtract(allocated).intValueExact();                // 0 .. (number of people - 1)
        List<String> byBiggestFraction = new ArrayList<>(weights.keySet());
        byBiggestFraction.sort(Comparator.comparing((String n) -> fractions.get(n), Comparator.reverseOrder())
                .thenComparing(Comparator.naturalOrder()));
        for (int i = 0; i < leftover; i++) {
            cents.merge(byBiggestFraction.get(i), BigDecimal.ONE, BigDecimal::add);
        }

        Map<String, BigDecimal> shares = new LinkedHashMap<>();
        cents.forEach((name, c) -> shares.put(name, c.movePointLeft(Money.SCALE)));
        return shares;
    }
}
