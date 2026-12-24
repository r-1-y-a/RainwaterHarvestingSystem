package com.rainwater.model;

import java.time.LocalDate;

/**
 * A rainwater harvesting system (roof + tank) on a building.
 * buildingName and roofAreaSqm are copied from the building so the screens can show them
 * without extra queries. They are ignored when saving.
 */
public record Installation(int id, int buildingId, String buildingName, double roofAreaSqm,
                           double tankCapacityLiters, double runoffCoefficient,
                           LocalDate installDate, String status) {

    public static final String ACTIVE = "ACTIVE";
    public static final String INACTIVE = "INACTIVE";

    public boolean isActive() {
        return ACTIVE.equals(status);
    }

    /** A readable name such as "City Library - Tank #3". */
    public String label() {
        return buildingName + " - Tank #" + id;
    }

    @Override
    public String toString() {
        return label();
    }
}
