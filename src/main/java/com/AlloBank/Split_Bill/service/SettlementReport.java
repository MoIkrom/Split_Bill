package com.AlloBank.Split_Bill.service;

import com.AlloBank.Split_Bill.service.SettlementCalculator.Settlement;

import java.math.BigDecimal;

/** Settlement plus the personalised service charge. */
public record SettlementReport(String groupId,
                               Settlement settlement,
                               int serviceChargePct,
                               BigDecimal serviceChargeAmount) {
}
