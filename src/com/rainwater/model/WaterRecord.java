package com.rainwater.model;

import java.time.LocalDate;

/** One withdrawal of water from a tank, and what the water was used for. */
public record WaterRecord(int id, int installationId, String installationLabel, LocalDate withdrawalDate,
                          double quantityLiters, String purpose) {
}
