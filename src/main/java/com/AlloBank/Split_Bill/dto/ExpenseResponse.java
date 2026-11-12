package com.AlloBank.Split_Bill.dto;

import com.AlloBank.Split_Bill.domain.Expense;
import com.AlloBank.Split_Bill.domain.SplitType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;

public record ExpenseResponse(String id, String description, String paidBy, BigDecimal amount,
                              SplitType splitType, Map<String, BigDecimal> shares, Instant createdAt) {
    public static ExpenseResponse from(Expense e) {
        return new ExpenseResponse(e.id(), e.description(), e.paidBy(), e.amount(),
                e.splitType(), e.shares(), e.createdAt());
    }
}
