package com.AlloBank.Split_Bill.dto;

import com.AlloBank.Split_Bill.domain.SplitType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

public record CreateExpenseRequest(@NotBlank String description,
                                   @NotBlank String paidBy,
                                   @NotNull @DecimalMin("0.01") @Digits(integer = 12, fraction = 2) BigDecimal amount,
                                   SplitType splitType,
                                   List<String> splitAmong,
                                   Map<String, BigDecimal> splits) {
}
