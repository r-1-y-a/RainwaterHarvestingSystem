package com.rainwater.service;

import com.rainwater.dao.InstallationDao;
import com.rainwater.dao.StorageDao;
import com.rainwater.dao.WaterDao;
import com.rainwater.model.Installation;
import com.rainwater.model.StorageRecord;
import com.rainwater.model.WaterRecord;

import java.time.LocalDate;
import java.util.List;

/** Records water withdrawals and keeps the tank level consistent. */
public class WaterUsageService {

    private static final double MAX_WITHDRAWAL = 100_000_000;

    /** Purposes offered in the UI (the user may also type another one). */
    public static final String[] COMMON_PURPOSES = {"Gardening", "Cleaning", "Toilet flushing", "Laundry",
            "Washing vehicles", "Drinking (after treatment)", "Other"};

    private final InstallationDao installations = new InstallationDao();
    private final StorageDao storage = new StorageDao();
    private final WaterDao water = new WaterDao();

    public List<WaterRecord> getAll() throws ServiceException {
        return Db.run(water::findAll);
    }

    /**
     * Saves a withdrawal and a new storage snapshot in ONE transaction.
     * Fails if more water is requested than the tank currently holds.
     */
    public void withdraw(int installationId, String dateText, String quantityText, String purposeText)
            throws ServiceException {
        LocalDate date = Validation.parseDate(dateText, "Withdrawal date");
        double quantity = Validation.positive(quantityText, "Quantity (L)", MAX_WITHDRAWAL);
        String purpose = Validation.requireText(purposeText, "Purpose", 60);

        Db.inTransaction(c -> {
            Installation inst = installations.findById(c, installationId);
            if (inst == null) {
                throw new ServiceException("Select an existing installation.");
            }
            Validation.checkRecordDate(date, inst.installDate(), "Withdrawal date");

            StorageRecord latest = storage.findCurrent(c, installationId);
            double stored = latest == null ? 0.0 : latest.storedLiters();
            if (latest != null && date.isBefore(latest.recordDate())) {
                throw new ServiceException("Withdrawal date is earlier than the latest storage entry ("
                        + latest.recordDate() + "). Please enter records in date order.");
            }
            if (quantity > stored) {
                throw new ServiceException("Not enough stored water. Requested " + Validation.format(quantity)
                        + " L but only " + Validation.format(stored) + " L is available.");
            }

            double newStored = Validation.round2(stored - quantity);
            water.insert(c, new WaterRecord(0, installationId, null, date, quantity, purpose));
            String note = "Withdrawal -" + Validation.format(quantity) + " L (" + purpose + ")";
            storage.insert(c, new StorageRecord(0, installationId, null, date, newStored, note));
            return null;
        });
    }
}
