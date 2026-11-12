package com.AlloBank.Split_Bill.dto;

import com.AlloBank.Split_Bill.domain.BillGroup;

import java.time.Instant;
import java.util.List;

public record GroupResponse(String id, String name, List<String> participants, Instant createdAt) {
    public static GroupResponse from(BillGroup g) {
        return new GroupResponse(g.getId(), g.getName(), g.getParticipants(), g.getCreatedAt());
    }
}
