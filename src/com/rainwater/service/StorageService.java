package com.rainwater.service;

import com.rainwater.dao.InstallationDao;
import com.rainwater.dao.StorageDao;
import com.rainwater.model.Installation;
import com.rainwater.model.StorageRecord;

import java.util.List;

/** Read-only view of tank levels. The levels change through rainfall and withdrawals. */
public class StorageService {

    private final InstallationDao installations = new InstallationDao();
    private final StorageDao storage = new StorageDao();

    /** Capacity, current level, free space and how full the tank is. */
    public record TankStatus(double capacityLiters, double storedLiters, double remainingLiters,
                             double utilisationPercent) {
    }

    public TankStatus getStatus(int installationId) throws ServiceException {
        return Db.run(c -> {
            Installation inst = installations.findById(c, installationId);
            if (inst == null) {
                throw new ServiceException("This installation no longer exists.");
            }
            double capacity = inst.tankCapacityLiters();
            double stored = storage.currentLiters(c, installationId);
            double remaining = Validation.round2(Math.max(0.0, capacity - stored));
            return new TankStatus(capacity, stored, remaining, stored * 100.0 / capacity);
        });
    }

    /** All storage snapshots of an installation, newest first. */
    public List<StorageRecord> getHistory(int installationId) throws ServiceException {
        return Db.run(c -> storage.findHistory(c, installationId));
    }
}
