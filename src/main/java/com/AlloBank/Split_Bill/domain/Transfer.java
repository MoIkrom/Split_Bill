package com.AlloBank.Split_Bill.domain;

import java.math.BigDecimal;

/** A suggested payment: {@code from} should pay {@code to} this amount. */
public record Transfer(String from, String to, BigDecimal amount) {
}
