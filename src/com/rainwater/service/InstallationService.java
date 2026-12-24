package com.rainwater.service;

import com.rainwater.dao.BuildingDao;
import com.rainwater.dao.InstallationDao;
import com.rainwater.dao.StorageDao;
import com.rainwater.model.Installation;

import java.time.LocalDate;
import java.util.List;

/** Rules for installations: existing building, capacity above 0, runoff coefficient in (0, 1]. */
public class InstallationService {

    private static final double MAX_CAPACITY = 100_000_000;

    private final InstallationDao installations = new InstallationDao();
    private final BuildingDao buildings = new BuildingDao();
    private final StorageDao storage = new StorageDao();

    public List<Installation> getAll() throws ServiceException {
        return Db.run(installations::findAll);
    }

    public void add(int buildingId, String capacityText, String coefficientText, String dateText,
                    String status) throws ServiceException {
        double capacity = Validation.positive(capacityText, "Tank capacity (L)", MAX_CAPACITY);
        double coefficient = parseCoefficient(coefficientText);
        LocalDate date = parseInstallDate(dateText);
        String cleanStatus = checkStatus(status);
        Db.run(c -> {
            if (buildings.findById(c, buildingId) == null) {
                throw new ServiceException("Select an existing building.");
            }
            installations.insert(c, new Installation(0, buildingId, null, 0, capacity, coefficient, date,
                    cleanStatus));
            return null;
        });
    }

    public void update(int id, int buildingId, String capacityText, String coefficientText, String dateText,
                       String status) throws ServiceException {
        double capacity = Validation.positive(capacityText, "Tank capacity (L)", MAX_CAPACITY);
        double coefficient = parseCoefficient(coefficientText);
        LocalDate date = parseInstallDate(dateText);
        String cleanStatus = checkStatus(status);
        Db.inTransaction(c -> {
            if (installations.findById(c, id) == null) {
                throw new ServiceException("This installation no longer exists.");
            }
            if (buildings.findById(c, buildingId) == null) {
                throw new ServiceException("Select an existing building.");
            }
            // The tank must still be able to hold the water that is in it now.
            double stored = storage.currentLiters(c, id);
            if (capacity < stored) {
                throw new ServiceException("Tank capacity cannot be lower than the water currently stored ("
                        + Validation.format(stored) + " L).");
            }
            // Existing records must not end up older than the installation itself.
            LocalDate earliest = installations.earliestRecordDate(c, id);
            if (earliest != null && date.isAfter(earliest)) {
                throw new ServiceException("Installation date cannot be after the first record of this "
                        + "installation (" + earliest + ").");
            }
            installations.update(c, new Installation(id, buildingId, null, 0, capacity, coefficient, date,
                    cleanStatus));
            return null;
        });
    }

    /** Deletes the installation together with its rainfall, storage and water records. */
    public void delete(int id) throws ServiceException {
        Db.run(c -> {
            if (installations.delete(c, id) == 0) {
                throw new ServiceException("This installation no longer exists.");
            }
            return null;
        });
    }

    private double parseCoefficient(String text) throws ServiceException {
        double value = Validation.parseNumber(text, "Runoff coefficient");
        if (value <= 0 || value > 1) {
            throw new ServiceException("Runoff coefficient must be greater than 0 and at most 1 (for example 0.8).");
        }
        return value;
    }

    private LocalDate parseInstallDate(String text) throws ServiceException {
        LocalDate date = Validation.parseDate(text, "Installation date");
        if (date.isAfter(LocalDate.now())) {
            throw new ServiceException("Installation date cannot be in the future.");
        }
        return date;
    }

    private String checkStatus(String status) throws ServiceException {
        if (Installation.ACTIVE.equals(status) || Installation.INACTIVE.equals(status)) {
            return status;
        }
        throw new ServiceException("Status must be ACTIVE or INACTIVE.");
    }
}
