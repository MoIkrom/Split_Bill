package com.AlloBank.Split_Bill.service;

import com.AlloBank.Split_Bill.config.AppProperties;
import com.AlloBank.Split_Bill.domain.*;
import com.AlloBank.Split_Bill.dto.CreateExpenseRequest;
import com.AlloBank.Split_Bill.dto.CreateGroupRequest;
import com.AlloBank.Split_Bill.dto.CreatePaymentRequest;
import com.AlloBank.Split_Bill.exception.BadRequestException;
import com.AlloBank.Split_Bill.exception.ConflictException;
import com.AlloBank.Split_Bill.exception.NotFoundException;
import com.AlloBank.Split_Bill.service.SettlementCalculator.Settlement;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class GroupService {

    private final Map<String, BillGroup> groups = new ConcurrentHashMap<>();
    private final Clock clock;
    private final int serviceChargePct;

    public GroupService(Clock clock, AppProperties properties) {
        this.clock = clock;
        this.serviceChargePct = ServiceCharge.percentageFor(properties.githubUsername());
    }

    // ------------------------------------------------------------ groups

    public BillGroup createGroup(CreateGroupRequest request) {
        List<String> names = new ArrayList<>();
        for (String raw : request.participants()) {
            String name = raw.trim();
            if (names.stream().anyMatch(n -> n.equalsIgnoreCase(name))) {
                throw new BadRequestException("Duplicate participant name: " + name);
            }
            names.add(name);
        }
        BillGroup group = new BillGroup(UUID.randomUUID().toString(), request.name().trim(), names, Instant.now(clock));
        groups.put(group.getId(), group);
        return group;
    }

    public BillGroup getGroup(String id) {
        BillGroup group = groups.get(id);
        if (group == null) throw new NotFoundException("Group not found: " + id);
        return group;
    }

    // ------------------------------------------------------------ expenses

    public Expense addExpense(String groupId, CreateExpenseRequest request) {
        BillGroup group = getGroup(groupId);

        String payer = resolve(group, request.paidBy());
        BigDecimal amount = Money.of(request.amount(), "amount");
        SplitType type = request.splitType() == null ? SplitType.EQUAL : request.splitType();

        Map<String, BigDecimal> shares = switch (type) {
            case EQUAL -> {
                rejectIfPresent(request.splits(), "splits", type);
                List<String> people = isEmpty(request.splitAmong())
                        ? group.getParticipants()                       // default: everyone
                        : resolveAll(group, request.splitAmong());
                yield SplitCalculator.equal(amount, people);
            }
            case PERCENTAGE -> {
                rejectIfPresent(request.splitAmong(), "split_among", type);
                yield SplitCalculator.byPercentage(amount, resolveSplits(group, request.splits(), type));
            }
            case EXACT -> {
                rejectIfPresent(request.splitAmong(), "split_among", type);
                yield SplitCalculator.exact(amount, resolveSplits(group, request.splits(), type));
            }
        };

        Expense expense = new Expense(UUID.randomUUID().toString(), request.description().trim(),
                payer, amount, type, shares, Instant.now(clock));
        synchronized (group) {
            group.getExpenses().add(expense);
        }
        return expense;
    }

    public List<Expense> listExpenses(String groupId) {
        return List.copyOf(getGroup(groupId).getExpenses());
    }

    // ------------------------------------------------------------ payments

    public Payment recordPayment(String groupId, CreatePaymentRequest request) {
        BillGroup group = getGroup(groupId);

        String from = resolve(group, request.from());
        String to = resolve(group, request.to());
        if (from.equals(to)) throw new BadRequestException("A person cannot pay themselves");
        BigDecimal amount = Money.of(request.amount(), "amount");
        String note = request.note() == null || request.note().isBlank() ? null : request.note().trim();

        synchronized (group) {   // check-then-add must not interleave with other writes
            Map<String, BigDecimal> balances = currentSettlement(group).balances();
            BigDecimal stillOwedByPayer = balances.get(from).negate();
            BigDecimal stillDueToReceiver = balances.get(to);

            if (stillOwedByPayer.signum() <= 0) throw new ConflictException(from + " does not owe anything");
            if (stillDueToReceiver.signum() <= 0) throw new ConflictException(to + " is not owed anything");
            BigDecimal max = stillOwedByPayer.min(stillDueToReceiver);
            if (amount.compareTo(max) > 0) {
                throw new ConflictException("Payment of " + amount.toPlainString() + " is too high: at most "
                        + max.toPlainString() + " can be paid from " + from + " to " + to);
            }

            Payment payment = new Payment(UUID.randomUUID().toString(), from, to, amount, note, Instant.now(clock));
            group.getPayments().add(payment);
            return payment;
        }
    }

    public List<Payment> listPayments(String groupId) {
        return List.copyOf(getGroup(groupId).getPayments());
    }


    // ------------------------------------------------------------ settlement & audit trail

    public SettlementReport settle(String groupId) {
        BillGroup group = getGroup(groupId);
        Settlement settlement;
        synchronized (group) {
            settlement = currentSettlement(group);
        }
        BigDecimal charge = ServiceCharge.amountFor(settlement.totalSpent(), serviceChargePct);
        return new SettlementReport(groupId, settlement, serviceChargePct, charge);
    }

    /** Everything that happened in the group, oldest first. */
    public List<ActivityEntry> activity(String groupId) {
        BillGroup group = getGroup(groupId);
        List<ActivityEntry> entries = new ArrayList<>();
        for (Expense e : group.getExpenses()) {
            entries.add(new ActivityEntry(ActivityType.EXPENSE_ADDED, e.createdAt(),
                    e.paidBy() + " paid " + e.amount().toPlainString() + " for \"" + e.description() + "\"", e.id()));
        }
        for (Payment p : group.getPayments()) {
            entries.add(new ActivityEntry(ActivityType.PAYMENT_RECORDED, p.createdAt(),
                    p.from() + " paid " + p.to() + " " + p.amount().toPlainString(), p.id()));
        }
        entries.sort(Comparator.comparing(ActivityEntry::at));   // stable sort keeps insertion order for equal times
        return entries;
    }
    // ------------------------------------------------------------ helpers

    private SettlementCalculator.Settlement currentSettlement(BillGroup group) {
        return  SettlementCalculator.calculate(group.getParticipants(),
                List.copyOf(group.getExpenses()), List.copyOf(group.getPayments()));
    }

    private String resolve(BillGroup group, String name) {
        return group.findParticipant(name)
                .orElseThrow(() -> new BadRequestException("'" + name + "' is not a participant of this group"));
    }

    private List<String> resolveAll(BillGroup group, List<String> names) {
        LinkedHashSet<String> unique = new LinkedHashSet<>();
        names.forEach(n -> unique.add(resolve(group, n)));
        return new ArrayList<>(unique);
    }

    private Map<String, BigDecimal> resolveSplits(BillGroup group, Map<String, BigDecimal> raw, SplitType type) {
        if (raw == null || raw.isEmpty()) {
            throw new BadRequestException("'splits' is required when split_type is " + type);
        }
        Map<String, BigDecimal> resolved = new LinkedHashMap<>();
        raw.forEach((name, value) -> {
            if (value == null) throw new BadRequestException("Missing value for " + name + " in 'splits'");
            if (resolved.put(resolve(group, name), value) != null) {
                throw new BadRequestException("Participant listed twice in 'splits': " + name);
            }
        });
        return resolved;
    }

    private void rejectIfPresent(Object field, String fieldName, SplitType type) {
        boolean present = field instanceof Map<?, ?> m ? !m.isEmpty() : field instanceof List<?> l && !l.isEmpty();
        if (present) throw new BadRequestException("'" + fieldName + "' cannot be used when split_type is " + type);
    }

    private boolean isEmpty(List<?> list) {
        return list == null || list.isEmpty();
    }

}
