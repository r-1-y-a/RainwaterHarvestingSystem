package com.rainwater.model;

/**
 * A building of the institution that can own harvesting installations.
 * A record is a short way to write an immutable data class (fields + getters like name()).
 * id = 0 means "not saved in the database yet".
 *
 * Water demand (used by Smart Water Planning):
 * - dailyDemandLiters: the administrator's estimate of the water the building needs per day
 *   from its tanks; 0 means "not configured yet".
 * - reserveDays: how many days of that demand should be kept in reserve.
 * - demandContext: what the building is used for (academic, hostel, laboratory, ...).
 * - sharingAvailable: true if an existing pipe or tanker arrangement can move water to or from
 *   this building. Transfers are only ever suggested between such buildings, never carried out.
 */
public record Building(int id, String name, String address, double roofAreaSqm,
                       double dailyDemandLiters, int reserveDays, String demandContext,
                       boolean sharingAvailable) {

    public static final int DEFAULT_RESERVE_DAYS = 7;

    /** A building without demand information (demand not configured, default reserve period). */
    public Building(int id, String name, String address, double roofAreaSqm) {
        this(id, name, address, roofAreaSqm, 0, DEFAULT_RESERVE_DAYS, "", false);
    }

    /** True when the administrator has entered a daily water requirement. */
    public boolean hasDemand() {
        return dailyDemandLiters > 0;
    }

    /** Used by combo boxes, which show the result of toString(). */
    @Override
    public String toString() {
        return name;
    }
}
