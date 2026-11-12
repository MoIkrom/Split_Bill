package com.AlloBank.Split_Bill.domain;

import java.time.Instant;

/** One line of the audit trail. */
public record ActivityEntry(ActivityType type, Instant at, String description, String referenceId) {
}
