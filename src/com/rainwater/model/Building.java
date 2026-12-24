package com.rainwater.model;

/**
 * A building that can own harvesting installations.
 * A record is a short way to write an immutable data class (fields + getters like name()).
 * id = 0 means "not saved in the database yet".
 */
public record Building(int id, String name, String address, double roofAreaSqm) {

    /** Used by combo boxes, which show the result of toString(). */
    @Override
    public String toString() {
        return name;
    }
}
