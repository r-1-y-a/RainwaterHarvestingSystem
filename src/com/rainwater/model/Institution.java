package com.rainwater.model;

/**
 * The institution (college, school, office campus, ...) that uses this installation of the
 * application. There is exactly one per database; all buildings belong to it.
 * Optional fields are empty strings when not filled in.
 */
public record Institution(String name, String location, String contactPerson, String contactEmail,
                          String contactPhone) {

    /** The only institution row in the database has this id. */
    public static final int ID = 1;
}
