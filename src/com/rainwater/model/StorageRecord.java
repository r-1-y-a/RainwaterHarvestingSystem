package com.rainwater.model;

import java.time.LocalDate;

/**
 * A snapshot of how much water a tank held right after something changed
 * (rainfall added water, or a withdrawal removed it). Snapshots are never overwritten,
 * so the list of them is the storage history. The newest one is the current level.
 */
public record StorageRecord(int id, int installationId, String installationLabel, LocalDate recordDate,
                            double storedLiters, String note) {
}
