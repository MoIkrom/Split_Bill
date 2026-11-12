package com.AlloBank.Split_Bill.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;

public record Expense(String id,
                      String description,
                      String paidBy,
                      BigDecimal amount,
                      SplitType splitType,
                      Map<String, BigDecimal> shares,
                      Instant createdAt) {
}
