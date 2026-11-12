package com.AlloBank.Split_Bill.service;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ServiceChargeTest {

    @Test
    void percentageIsSumOfCharacterValuesModuloTen() {
        assertEquals(0, ServiceCharge.percentageFor("johndoe47"));   // example from the assignment: 850 % 10
        assertEquals(6, ServiceCharge.percentageFor("moikrom"));     // 766 % 10
    }

    @Test
    void usernameIsLowercasedFirst() {
        assertEquals(ServiceCharge.percentageFor("moikrom"), ServiceCharge.percentageFor("MoiKrom"));
    }

    @Test
    void amountIsPercentageOfTotalRoundedHalfUp() {
        assertEquals("5.40", ServiceCharge.amountFor(new BigDecimal("90.00"), 6).toPlainString());
        assertEquals("1.67", ServiceCharge.amountFor(new BigDecimal("33.33"), 5).toPlainString());   // 1.6665 -> 1.67
        assertEquals("0.00", ServiceCharge.amountFor(new BigDecimal("90.00"), 0).toPlainString());
    }
}
