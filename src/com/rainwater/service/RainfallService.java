package com.rainwater.service;

import com.rainwater.dao.InstallationDao;
import com.rainwater.dao.RainfallDao;
import com.rainwater.dao.StorageDao;
import com.rainwater.model.Installation;
import com.rainwater.model.RainfallRecord;
import com.rainwater.model.StorageRecord;

import java.time.LocalDate;
import java.util.List;

/** Records rainfall, estimates the collected water and fills the tank (with overflow). */
public class RainfallService {

    private static final double MAX_RAINFALL_MM = 2000;

    private final InstallationDao installations = new InstallationDao();
    private final RainfallDao rainfall = new RainfallDao();
    private final StorageDao storage = new StorageDao();

    /** What happened to the water from one rainfall entry. */
    public record Result(double collectedLiters, double addedToTankLiters, double overflowLiters,
                         double newStoredLiters) {
    }

    /** Collected Water (L) = Rainfall (mm) x Roof Area (m²) x Runoff Coefficient (1 mm on 1 m² = 1 L). */
    public static double calculateCollection(double rainfallMm, double roofAreaSqm, double runoffCoefficient) {
        return Validation.round2(rainfallMm * roofAreaSqm * runoffCoefficient);
    }

    public List<RainfallRecord> getAll() throws ServiceException {
        return Db.run(rainfall::findAll);
    }

    /**
     * Saves the rainfall record and updates the tank in ONE transaction:
     * 1. estimate the collected water, 2. add what fits into the free space of the tank,
     * 3. the rest is overflow, 4. save the rainfall record and a new storage snapshot.
     */
    public Result record(int installationId, String dateText, String rainfallText) throws ServiceException {
        LocalDate date = Validation.parseDate(dateText, "Rainfall date");
        double mm = Validation.nonNegative(rainfallText, "Rainfall (mm)", MAX_RAINFALL_MM);

        return Db.inTransaction(c -> {
            Installation inst = installations.findById(c, installationId);
            if (inst == null) {
                throw new ServiceException("Select an existing installation.");
            }
            if (!inst.isActive()) {
                throw new ServiceException("This installation is INACTIVE. Set it to ACTIVE to record rainfall.");
            }
            Validation.checkRecordDate(date, inst.installDate(), "Rainfall date");

            StorageRecord latest = storage.findCurrent(c, installationId);
            double stored = latest == null ? 0.0 : latest.storedLiters();
            if (latest != null && date.isBefore(latest.recordDate())) {
                throw new ServiceException("Rainfall date is earlier than the latest storage entry ("
                        + latest.recordDate() + "). Please enter records in date order.");
            }

            double collected = calculateCollection(mm, inst.roofAreaSqm(), inst.runoffCoefficient());
            double freeSpace = Math.max(0.0, inst.tankCapacityLiters() - stored);
            double added = Math.min(collected, freeSpace);
            double overflow = Validation.round2(collected - added);
            double newStored = Math.min(inst.tankCapacityLiters(), Validation.round2(stored + added));

            rainfall.insert(c, new RainfallRecord(0, installationId, null, date, mm, collected, overflow));
            if (added > 0) {
                String note = "Rainfall +" + Validation.format(added) + " L";
                storage.insert(c, new StorageRecord(0, installationId, null, date, newStored, note));
            }
            return new Result(collected, added, overflow, newStored);
        });
    }
}
