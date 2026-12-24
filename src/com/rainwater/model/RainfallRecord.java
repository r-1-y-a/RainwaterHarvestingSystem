package com.rainwater.model;

import java.time.LocalDate;

/**
 * One rainfall measurement for an installation.
 * estimatedCollectedLiters = rainfall x roof area x runoff coefficient.
 * overflowLiters = the part of that water that did not fit in the tank.
 * installationLabel is only for display.
 */
public record RainfallRecord(int id, int installationId, String installationLabel, LocalDate recordDate,
                             double rainfallMm, double estimatedCollectedLiters, double overflowLiters) {
}
