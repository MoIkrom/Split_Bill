package com.AlloBank.Split_Bill.domain;

import com.AlloBank.Split_Bill.exception.BadRequestException;

import java.math.BigDecimal;
import java.math.RoundingMode;

public class Money {   public static final int SCALE = 2;
    public static final BigDecimal ZERO = BigDecimal.ZERO.setScale(SCALE);

    private Money() {}

    /** Returns the value with scale 2, or rejects it if it would need rounding (e.g. 10.005). */
    public static BigDecimal of(BigDecimal value, String field) {
        try {
            return value.setScale(SCALE, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException e) {
            throw new BadRequestException(field + " must have at most 2 decimal places: " + value.toPlainString());
        }
    }
}
