package com.AlloBank.Split_Bill.dto;

import com.AlloBank.Split_Bill.domain.Transfer;
import com.AlloBank.Split_Bill.service.SettlementReport;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;


public record SettlementResponse(String groupId,
                                 BigDecimal totalSpent,
                                 @JsonProperty("service_charge_pct") int serviceChargePct,
                                 @JsonProperty("service_charge_amount") BigDecimal serviceChargeAmount,
                                 Map<String, BigDecimal> balances,
                                 List<Transfer> transfers,
                                 List<String> summary) {

    public static SettlementResponse from(SettlementReport report) {
        var settlement = report.settlement();
        List<String> summary = settlement.transfers().stream()
                .map(t -> t.from() + " owes " + t.to() + " " + t.amount().toPlainString())
                .toList();
        return new SettlementResponse(report.groupId(), settlement.totalSpent(),
                report.serviceChargePct(), report.serviceChargeAmount(),
                settlement.balances(), settlement.transfers(), summary);
    }
}
