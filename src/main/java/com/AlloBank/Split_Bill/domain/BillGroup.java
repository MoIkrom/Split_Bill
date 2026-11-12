package com.AlloBank.Split_Bill.domain;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;

public class BillGroup {  private final String id;
    private final String name;
    private final List<String> participants;
    private final Instant createdAt;
    private final List<Expense> expenses = new CopyOnWriteArrayList<>();
    private final List<Payment> payments = new CopyOnWriteArrayList<>();

    public BillGroup(String id, String name, List<String> participants, Instant createdAt) {
        this.id = id;
        this.name = name;
        this.participants = List.copyOf(participants);
        this.createdAt = createdAt;
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public List<String> getParticipants() { return participants; }
    public Instant getCreatedAt() { return createdAt; }
    public List<Expense> getExpenses() { return expenses; }
    public List<Payment> getPayments() { return payments; }

    /** Case-insensitive lookup that returns the canonical participant name. */
    public Optional<String> findParticipant(String name) {
        if (name == null) return Optional.empty();
        String needle = name.trim();
        return participants.stream().filter(p -> p.equalsIgnoreCase(needle)).findFirst();
    }
}
