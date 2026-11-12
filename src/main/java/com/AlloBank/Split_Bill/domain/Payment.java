package com.AlloBank.Split_Bill.domain;

import java.math.BigDecimal;
import java.time.Instant;

public record Payment(String id,
                      String from,
                      String to,
                      BigDecimal amount,
                      String note,
                      Instant createdAt) {
}
