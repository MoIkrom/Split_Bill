package com.AlloBank.Split_Bill.service;

import com.AlloBank.Split_Bill.domain.Expense;
import com.AlloBank.Split_Bill.domain.Payment;
import com.AlloBank.Split_Bill.domain.SplitType;
import com.AlloBank.Split_Bill.domain.Transfer;
import com.AlloBank.Split_Bill.service.SettlementCalculator.Settlement;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SettlementCalculatorTest {

    private static final List<String> TRIO = List.of("Alice", "Bob", "Carol");

    private static Expense expense(String payer, String amount, String... among) {
        BigDecimal total = new BigDecimal(amount);
        return new Expense("e", "test", payer, total, SplitType.EQUAL,
                SplitCalculator.equal(total, List.of(among)), Instant.now());
    }

    private static Payment payment(String from, String to, String amount) {
        return new Payment("p", from, to, new BigDecimal(amount), null, Instant.now());
    }

    private static void assertMoney(String expected, BigDecimal actual) {
        assertEquals(0, new BigDecimal(expected).compareTo(actual), "expected " + expected + " but was " + actual);
    }

    private static void assertTransfer(Transfer t, String from, String to, String amount) {
        assertEquals(from, t.from());
        assertEquals(to, t.to());
        assertMoney(amount, t.amount());
    }

    @Test
    void onePersonPaysForEveryone() {
        Settlement s = SettlementCalculator.calculate(TRIO, List.of(expense("Alice", "90.00", "Alice", "Bob", "Carol")), List.of());

        assertEquals(2, s.transfers().size());
        assertTransfer(s.transfers().get(0), "Bob", "Alice", "30.00");
        assertTransfer(s.transfers().get(1), "Carol", "Alice", "30.00");
        assertMoney("60.00", s.balances().get("Alice"));
        assertMoney("90.00", s.totalSpent());
    }

    @Test
    void mutualDebtsCancelOut() {
        List<String> pair = List.of("Alice", "Bob");
        Settlement s = SettlementCalculator.calculate(pair, List.of(
                expense("Alice", "50.00", "Alice", "Bob"),
                expense("Bob", "50.00", "Alice", "Bob")), List.of());

        assertTrue(s.transfers().isEmpty());
    }

    @Test
    void chainOfDebtsIsCollapsedIntoFewerTransfers() {
        // Alice paid for Bob (60), Bob paid for Carol (60): naive = 2 transfers, optimal = 1 (Carol -> Alice)
        Settlement s = SettlementCalculator.calculate(TRIO, List.of(
                expense("Alice", "60.00", "Bob"),
                expense("Bob", "60.00", "Carol")), List.of());

        assertEquals(1, s.transfers().size());
        assertTransfer(s.transfers().get(0), "Carol", "Alice", "60.00");
    }

    @Test
    void paymentsReduceWhatIsOutstanding_butNotTheTotalSpent() {
        List<Expense> expenses = List.of(expense("Alice", "90.00", "Alice", "Bob", "Carol"));

        Settlement afterBobPays = SettlementCalculator.calculate(TRIO, expenses, List.of(payment("Bob", "Alice", "30.00")));
        assertEquals(1, afterBobPays.transfers().size());
        assertTransfer(afterBobPays.transfers().get(0), "Carol", "Alice", "30.00");
        assertMoney("90.00", afterBobPays.totalSpent());

        Settlement allPaid = SettlementCalculator.calculate(TRIO, expenses,
                List.of(payment("Bob", "Alice", "30.00"), payment("Carol", "Alice", "30.00")));
        assertTrue(allPaid.transfers().isEmpty());
    }

    @Test
    void partialPaymentLeavesTheRemainder() {
        Settlement s = SettlementCalculator.calculate(TRIO, List.of(expense("Alice", "90.00", "Alice", "Bob", "Carol")),
                List.of(payment("Bob", "Alice", "12.50")));

        assertTransfer(s.transfers().get(0), "Carol", "Alice", "30.00");
        assertTransfer(s.transfers().get(1), "Bob", "Alice", "17.50");
    }

    @Test
    void randomScenarios_balancesSumToZero_transfersSettleEveryone_atMostNMinusOneTransfers() {
        Random random = new Random(7);
        for (int run = 0; run < 500; run++) {
            int n = 2 + random.nextInt(6);
            List<String> people = new ArrayList<>();
            for (int i = 0; i < n; i++) people.add("P" + i);

            List<Expense> expenses = new ArrayList<>();
            for (int i = 0; i < 1 + random.nextInt(8); i++) {
                BigDecimal total = BigDecimal.valueOf(1 + random.nextInt(2_000_000), 2);
                expenses.add(new Expense("e", "x", people.get(random.nextInt(n)), total, SplitType.EQUAL,
                        SplitCalculator.equal(total, people), Instant.now()));
            }

            Settlement s = SettlementCalculator.calculate(people, expenses, List.of());

            BigDecimal sum = s.balances().values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
            assertEquals(0, sum.signum(), "balances must sum to zero");

            Map<String, BigDecimal> remaining = new HashMap<>(s.balances());
            for (Transfer t : s.transfers()) {
                remaining.merge(t.from(), t.amount(), BigDecimal::add);
                remaining.merge(t.to(), t.amount().negate(), BigDecimal::add);
            }
            remaining.values().forEach(v -> assertEquals(0, v.signum(), "everyone must be settled"));
            assertTrue(s.transfers().size() <= n - 1, "at most n-1 transfers");
        }
    }
}
