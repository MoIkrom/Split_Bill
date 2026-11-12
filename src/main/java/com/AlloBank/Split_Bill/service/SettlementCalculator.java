package com.AlloBank.Split_Bill.service;

import com.AlloBank.Split_Bill.domain.Expense;
import com.AlloBank.Split_Bill.domain.Money;
import com.AlloBank.Split_Bill.domain.Payment;
import com.AlloBank.Split_Bill.domain.Transfer;

import java.math.BigDecimal;
import java.util.*;

public final class SettlementCalculator {

    private SettlementCalculator() {}

    public record Settlement(Map<String, BigDecimal> balances, List<Transfer> transfers, BigDecimal totalSpent) {}

    public static Settlement calculate(List<String> participants, List<Expense> expenses, List<Payment> payments) {
        Map<String, BigDecimal> balances = new LinkedHashMap<>();
        participants.forEach(p -> balances.put(p, Money.ZERO));

        BigDecimal totalSpent = Money.ZERO;
        for (Expense expense : expenses) {
            totalSpent = totalSpent.add(expense.amount());
            balances.merge(expense.paidBy(), expense.amount(), BigDecimal::add);           // payer is owed the full amount...
            expense.shares().forEach((person, share) ->
                    balances.merge(person, share.negate(), BigDecimal::add));              // ...minus their own share
        }
        for (Payment payment : payments) {
            balances.merge(payment.from(), payment.amount(), BigDecimal::add);             // debtor owes less
            balances.merge(payment.to(), payment.amount().negate(), BigDecimal::add);      // creditor is owed less
        }

        return new Settlement(balances, minimizeTransfers(balances), totalSpent);
    }

    /**
     * Greedy matching: repeatedly let the person who owes the most pay the person who is owed the most.
     * Each step fully settles at least one person, so there are at most (n - 1) transfers.
     * Ties are broken by name so the result is deterministic.
     * (Finding the provable minimum is NP-hard; greedy is the pragmatic choice - see README.)
     */
    private static List<Transfer> minimizeTransfers(Map<String, BigDecimal> balances) {
        Comparator<Node> biggestFirst = Comparator
                .comparing((Node n) -> n.amount, Comparator.reverseOrder())
                .thenComparing(n -> n.name);
        PriorityQueue<Node> creditors = new PriorityQueue<>(biggestFirst);
        PriorityQueue<Node> debtors = new PriorityQueue<>(biggestFirst);

        balances.forEach((name, balance) -> {
            if (balance.signum() > 0) creditors.add(new Node(name, balance));
            else if (balance.signum() < 0) debtors.add(new Node(name, balance.negate()));
        });

        List<Transfer> transfers = new ArrayList<>();
        while (!creditors.isEmpty() && !debtors.isEmpty()) {
            Node creditor = creditors.poll();
            Node debtor = debtors.poll();
            BigDecimal pay = creditor.amount.min(debtor.amount);

            transfers.add(new Transfer(debtor.name, creditor.name, pay));

            creditor.amount = creditor.amount.subtract(pay);
            debtor.amount = debtor.amount.subtract(pay);
            if (creditor.amount.signum() > 0) creditors.add(creditor);
            if (debtor.amount.signum() > 0) debtors.add(debtor);
        }
        return transfers;
    }

    private static final class Node {
        final String name;
        BigDecimal amount;   // always positive: how much this person is owed / still owes

        Node(String name, BigDecimal amount) {
            this.name = name;
            this.amount = amount;
        }
    }
}
