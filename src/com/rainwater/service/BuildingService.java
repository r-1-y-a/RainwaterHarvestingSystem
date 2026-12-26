package com.rainwater.service;

import com.rainwater.dao.BuildingDao;
import com.rainwater.dao.InstallationDao;
import com.rainwater.model.Building;

import java.util.List;

/**
 * Rules for buildings: required name, unique name, positive roof area, and the optional water
 * demand (daily requirement of 0 or more litres, 0 = not configured; reserve period 1-365 days).
 */
public class BuildingService {

    private static final double MAX_ROOF_AREA = 1_000_000;
    private static final double MAX_DAILY_DEMAND = 10_000_000;
    public static final int MAX_RESERVE_DAYS = 365;

    /** Building uses offered in the UI (the user may also type another one). */
    public static final String[] COMMON_USES = {"Academic", "Library", "Hostel / residential", "Laboratory",
            "Administrative", "Canteen", "Sports", "Other"};

    private final BuildingDao buildings = new BuildingDao();
    private final InstallationDao installations = new InstallationDao();

    public List<Building> getAll() throws ServiceException {
        return Db.run(buildings::findAll);
    }

    public Building get(int id) throws ServiceException {
        Building b = Db.run(c -> buildings.findById(c, id));
        if (b == null) {
            throw new ServiceException("This building no longer exists.");
        }
        return b;
    }

    /** Adds a building without demand information (it can be configured later). */
    public void add(String name, String address, String roofAreaText) throws ServiceException {
        add(name, address, roofAreaText, "", String.valueOf(Building.DEFAULT_RESERVE_DAYS), "", false);
    }

    /**
     * Adds a building with its water demand. An empty daily requirement means "not configured";
     * an empty reserve period means the default of 7 days.
     */
    public void add(String name, String address, String roofAreaText, String dailyDemandText,
                    String reserveDaysText, String demandContext, boolean sharingAvailable) throws ServiceException {
        Building b = validate(0, name, address, roofAreaText, dailyDemandText, reserveDaysText, demandContext,
                sharingAvailable);
        Db.run(c -> {
            if (buildings.existsByName(c, b.name(), 0)) {
                throw new ServiceException("A building named '" + b.name() + "' already exists.");
            }
            buildings.insert(c, b);
            return null;
        });
    }

    /** Changes name, address and roof area; the water demand settings are kept as they are. */
    public void update(int id, String name, String address, String roofAreaText) throws ServiceException {
        Building old = get(id);
        update(id, name, address, roofAreaText, old.hasDemand() ? String.valueOf(old.dailyDemandLiters()) : "",
                String.valueOf(old.reserveDays()), old.demandContext(), old.sharingAvailable());
    }

    public void update(int id, String name, String address, String roofAreaText, String dailyDemandText,
                       String reserveDaysText, String demandContext, boolean sharingAvailable) throws ServiceException {
        Building b = validate(id, name, address, roofAreaText, dailyDemandText, reserveDaysText, demandContext,
                sharingAvailable);
        Db.run(c -> {
            if (buildings.existsByName(c, b.name(), id)) {
                throw new ServiceException("Another building is already named '" + b.name() + "'.");
            }
            if (buildings.update(c, b) == 0) {
                throw new ServiceException("This building no longer exists.");
            }
            return null;
        });
    }

    private Building validate(int id, String name, String address, String roofAreaText, String dailyDemandText,
                              String reserveDaysText, String demandContext, boolean sharingAvailable)
            throws ServiceException {
        String cleanName = Validation.requireText(name, "Building name", 100);
        String cleanAddress = Validation.optionalText(address, "Address", 200);
        double roofArea = Validation.positive(roofAreaText, "Roof area (m²)", MAX_ROOF_AREA);
        double demand = dailyDemandText == null || dailyDemandText.isBlank() ? 0
                : Validation.nonNegative(dailyDemandText, "Daily water requirement (L/day)", MAX_DAILY_DEMAND);
        int days = reserveDaysText == null || reserveDaysText.isBlank() ? Building.DEFAULT_RESERVE_DAYS
                : Validation.wholeNumber(reserveDaysText, "Reserve period (days)", 1, MAX_RESERVE_DAYS);
        String context = Validation.optionalText(demandContext, "Building use", 60);
        return new Building(id, cleanName, cleanAddress, roofArea, demand, days, context, sharingAvailable);
    }

    /** Deletes the building together with its installations and all their records. */
    public void delete(int id) throws ServiceException {
        Db.run(c -> {
            if (buildings.delete(c, id) == 0) {
                throw new ServiceException("This building no longer exists.");
            }
            return null;
        });
    }

    /** Used to warn the user before deleting a building. */
    public int countInstallations(int buildingId) throws ServiceException {
        return Db.run(c -> installations.countByBuilding(c, buildingId));
    }
}
