package com.AlloBank.Split_Bill.service;

import com.AlloBank.Split_Bill.exception.BadRequestException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.*;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SplitCalculatorTest {

    private static BigDecimal sum(Collection<BigDecimal> values) {
        return values.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static Map<String, BigDecimal> map(Object... keyValues) {
        Map<String, BigDecimal> m = new LinkedHashMap<>();
        for (int i = 0; i < keyValues.length; i += 2) {
            m.put((String) keyValues[i], new BigDecimal(keyValues[i + 1].toString()));
        }
        return m;
    }

    @Test
    void equalSplit_leftoverCentsGoToPeopleInAlphabeticalOrder() {
        Map<String, BigDecimal> shares = SplitCalculator.equal(new BigDecimal("100.00"), List.of("C", "A", "B"));

        assertEquals("33.34", shares.get("A").toPlainString());
        assertEquals("33.33", shares.get("B").toPlainString());
        assertEquals("33.33", shares.get("C").toPlainString());
    }

    @Test
    void percentageSplit() {
        Map<String, BigDecimal> shares = SplitCalculator.byPercentage(new BigDecimal("100.00"),
                map("Alice", 50, "Bob", 30, "Carol", 20));

        assertEquals("50.00", shares.get("Alice").toPlainString());
        assertEquals("30.00", shares.get("Bob").toPlainString());
        assertEquals("20.00", shares.get("Carol").toPlainString());
    }

    @Test
    void percentageSplit_oddCentGoesToSomeoneAndTotalIsPreserved() {
        Map<String, BigDecimal> shares = SplitCalculator.byPercentage(new BigDecimal("100.01"), map("A", 50, "B", 50));

        assertEquals("50.01", shares.get("A").toPlainString());
        assertEquals("50.00", shares.get("B").toPlainString());
    }

    @Test
    void percentagesThatDoNotAddUpTo100AreRejected() {
        assertThrows(BadRequestException.class,
                () -> SplitCalculator.byPercentage(new BigDecimal("10.00"), map("A", 60, "B", 30)));
    }

    @Test
    void nonPositivePercentageIsRejected() {
        assertThrows(BadRequestException.class,
                () -> SplitCalculator.byPercentage(new BigDecimal("10.00"), map("A", 100, "B", 0)));
    }

    @Test
    void exactSplit() {
        Map<String, BigDecimal> shares = SplitCalculator.exact(new BigDecimal("100.00"), map("A", "70", "B", "30.00"));

        assertEquals("70.00", shares.get("A").toPlainString());
        assertEquals("30.00", shares.get("B").toPlainString());
    }

    @Test
    void exactSharesThatDoNotAddUpToTheTotalAreRejected() {
        assertThrows(BadRequestException.class,
                () -> SplitCalculator.exact(new BigDecimal("100.00"), map("A", "70", "B", "30.50")));
    }

    @Test
    void exactSharesWithMoreThanTwoDecimalsAreRejected() {
        assertThrows(BadRequestException.class,
                () -> SplitCalculator.exact(new BigDecimal("100.00"), map("A", "70", "B", "30.005")));
    }

    @Test
    void sharesAlwaysAddUpToExactlyTheTotal() {
        Random random = new Random(1);
        for (int run = 0; run < 2000; run++) {
            BigDecimal total = BigDecimal.valueOf(1 + random.nextInt(5_000_000), 2);
            int n = 1 + random.nextInt(9);
            List<String> people = new ArrayList<>();
            for (int i = 0; i < n; i++) people.add("P" + i);

            Map<String, BigDecimal> shares = SplitCalculator.equal(total, people);

            assertEquals(0, total.compareTo(sum(shares.values())), "total " + total + " split " + n + " ways");
        }
    }
}
