package com.AlloBank.Split_Bill.dto;

import com.AlloBank.Split_Bill.domain.ActivityEntry;
import com.AlloBank.Split_Bill.domain.ActivityType;

import java.time.Instant;

public record ActivityResponse(ActivityType type, Instant at, String description, String referenceId) {
    public static ActivityResponse from(ActivityEntry a) {
        return new ActivityResponse(a.type(), a.at(), a.description(), a.referenceId());
    }
}
