-- Genuine Phase 1 database fixture for the migration tests (PlanningTests phase1 / migrate-fail /
-- migrate-crash). The CREATE TABLE statements below were copied verbatim from the sqlite_master
-- table of a database created by the Phase 1 version of the application (commit e05bb83,
-- DatabaseInitializer). Phase 1 had no institution table, no overflow/note columns, no demand
-- columns and never set user_version (0). The rows are written exactly as Phase 1 stored them
-- (explicit ids so the tests can check that every value survives the upgrade unchanged).
-- Water balance per tank: collected - withdrawn = latest storage level (Phase 1 had no overflow).

CREATE TABLE building (
    id            INTEGER PRIMARY KEY AUTOINCREMENT,
    name          TEXT    NOT NULL UNIQUE,
    address       TEXT,
    roof_area_sqm REAL    NOT NULL CHECK (roof_area_sqm > 0)
);

CREATE TABLE installation (
    id                    INTEGER PRIMARY KEY AUTOINCREMENT,
    building_id           INTEGER NOT NULL,
    tank_capacity_liters  REAL    NOT NULL CHECK (tank_capacity_liters > 0),
    runoff_coefficient    REAL    NOT NULL DEFAULT 0.8
                          CHECK (runoff_coefficient > 0 AND runoff_coefficient <= 1),
    install_date          TEXT    NOT NULL,
    status                TEXT    NOT NULL DEFAULT 'ACTIVE'
                          CHECK (status IN ('ACTIVE', 'INACTIVE')),
    FOREIGN KEY (building_id) REFERENCES building(id) ON DELETE CASCADE
);

CREATE TABLE rainfall_record (
    id                       INTEGER PRIMARY KEY AUTOINCREMENT,
    installation_id          INTEGER NOT NULL,
    record_date              TEXT    NOT NULL,
    rainfall_mm              REAL    NOT NULL CHECK (rainfall_mm >= 0),
    estimated_collected_liters REAL  NOT NULL CHECK (estimated_collected_liters >= 0),
    FOREIGN KEY (installation_id) REFERENCES installation(id) ON DELETE CASCADE
);

CREATE TABLE storage_record (
    id               INTEGER PRIMARY KEY AUTOINCREMENT,
    installation_id  INTEGER NOT NULL,
    record_date      TEXT    NOT NULL,
    stored_liters    REAL    NOT NULL CHECK (stored_liters >= 0),
    FOREIGN KEY (installation_id) REFERENCES installation(id) ON DELETE CASCADE
);

CREATE TABLE water_record (
    id               INTEGER PRIMARY KEY AUTOINCREMENT,
    installation_id  INTEGER NOT NULL,
    withdrawal_date  TEXT    NOT NULL,
    quantity_liters  REAL    NOT NULL CHECK (quantity_liters > 0),
    purpose          TEXT    NOT NULL,
    FOREIGN KEY (installation_id) REFERENCES installation(id) ON DELETE CASCADE
);

INSERT INTO building (id, name, address, roof_area_sqm) VALUES (1, 'Science Hall', '12 College Road', 350.5);
INSERT INTO building (id, name, address, roof_area_sqm) VALUES (2, 'Old Gymnasium', '', 220);
INSERT INTO building (id, name, address, roof_area_sqm) VALUES (3, 'Staff Quarters', 'East Lane', 410);

INSERT INTO installation (id, building_id, tank_capacity_liters, runoff_coefficient, install_date, status) VALUES (1, 1, 8000, 0.8, '2025-11-01', 'ACTIVE');
INSERT INTO installation (id, building_id, tank_capacity_liters, runoff_coefficient, install_date, status) VALUES (2, 2, 5000, 0.75, '2025-11-15', 'ACTIVE');
INSERT INTO installation (id, building_id, tank_capacity_liters, runoff_coefficient, install_date, status) VALUES (3, 3, 6000, 0.85, '2025-12-01', 'INACTIVE');
INSERT INTO installation (id, building_id, tank_capacity_liters, runoff_coefficient, install_date, status) VALUES (4, 1, 3000, 0.9, '2026-01-10', 'ACTIVE');

INSERT INTO rainfall_record (id, installation_id, record_date, rainfall_mm, estimated_collected_liters) VALUES (1, 1, '2026-01-05', 10, 2804);
INSERT INTO rainfall_record (id, installation_id, record_date, rainfall_mm, estimated_collected_liters) VALUES (2, 2, '2026-01-06', 12, 1980);
INSERT INTO rainfall_record (id, installation_id, record_date, rainfall_mm, estimated_collected_liters) VALUES (3, 3, '2026-01-07', 8, 2788);
INSERT INTO rainfall_record (id, installation_id, record_date, rainfall_mm, estimated_collected_liters) VALUES (4, 1, '2026-02-10', 5, 1402);
INSERT INTO rainfall_record (id, installation_id, record_date, rainfall_mm, estimated_collected_liters) VALUES (5, 4, '2026-02-12', 4, 1261.8);

INSERT INTO storage_record (id, installation_id, record_date, stored_liters) VALUES (1, 1, '2026-01-05', 2804);
INSERT INTO storage_record (id, installation_id, record_date, stored_liters) VALUES (2, 2, '2026-01-06', 1980);
INSERT INTO storage_record (id, installation_id, record_date, stored_liters) VALUES (3, 3, '2026-01-07', 2788);
INSERT INTO storage_record (id, installation_id, record_date, stored_liters) VALUES (4, 1, '2026-01-20', 2304);
INSERT INTO storage_record (id, installation_id, record_date, stored_liters) VALUES (5, 1, '2026-02-10', 3706);
INSERT INTO storage_record (id, installation_id, record_date, stored_liters) VALUES (6, 4, '2026-02-12', 1261.8);
INSERT INTO storage_record (id, installation_id, record_date, stored_liters) VALUES (7, 2, '2026-02-15', 1480);

INSERT INTO water_record (id, installation_id, withdrawal_date, quantity_liters, purpose) VALUES (1, 1, '2026-01-20', 500, 'Gardening');
INSERT INTO water_record (id, installation_id, withdrawal_date, quantity_liters, purpose) VALUES (2, 2, '2026-02-15', 500, 'Cleaning');
