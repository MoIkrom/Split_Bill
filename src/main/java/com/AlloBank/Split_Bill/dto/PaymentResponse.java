package com.AlloBank.Split_Bill.dto;

import com.AlloBank.Split_Bill.domain.Payment;

import java.math.BigDecimal;
import java.time.Instant;

public record PaymentResponse(String id, String from, String to, BigDecimal amount, String note, Instant createdAt) {
    public static PaymentResponse from(Payment p) {
        return new PaymentResponse(p.id(), p.from(), p.to(), p.amount(), p.note(), p.createdAt());
    }
}
