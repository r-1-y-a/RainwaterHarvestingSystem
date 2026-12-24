package com.rainwater.service;

import com.rainwater.dao.BuildingDao;
import com.rainwater.dao.InstallationDao;
import com.rainwater.model.Building;

import java.util.List;

/** Rules for buildings: required name, unique name, positive roof area. */
public class BuildingService {

    private static final double MAX_ROOF_AREA = 1_000_000;

    private final BuildingDao buildings = new BuildingDao();
    private final InstallationDao installations = new InstallationDao();

    public List<Building> getAll() throws ServiceException {
        return Db.run(buildings::findAll);
    }

    public void add(String name, String address, String roofAreaText) throws ServiceException {
        String cleanName = Validation.requireText(name, "Building name", 100);
        String cleanAddress = Validation.optionalText(address, "Address", 200);
        double roofArea = Validation.positive(roofAreaText, "Roof area (m²)", MAX_ROOF_AREA);
        Db.run(c -> {
            if (buildings.existsByName(c, cleanName, 0)) {
                throw new ServiceException("A building named '" + cleanName + "' already exists.");
            }
            buildings.insert(c, new Building(0, cleanName, cleanAddress, roofArea));
            return null;
        });
    }

    public void update(int id, String name, String address, String roofAreaText) throws ServiceException {
        String cleanName = Validation.requireText(name, "Building name", 100);
        String cleanAddress = Validation.optionalText(address, "Address", 200);
        double roofArea = Validation.positive(roofAreaText, "Roof area (m²)", MAX_ROOF_AREA);
        Db.run(c -> {
            if (buildings.existsByName(c, cleanName, id)) {
                throw new ServiceException("Another building is already named '" + cleanName + "'.");
            }
            if (buildings.update(c, new Building(id, cleanName, cleanAddress, roofArea)) == 0) {
                throw new ServiceException("This building no longer exists.");
            }
            return null;
        });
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
