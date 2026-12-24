# Rainwater Harvesting Management System

A Java desktop application to record rainwater harvesting installations, estimate how much water they collect, and monitor stored and used water for different buildings.

## SDG 6 – Clean Water and Sanitation
Rainwater harvesting reduces pressure on groundwater and mains supply. The application helps a school, library or housing society see how much rain its roofs can supply, how full its tanks are, how much water is **lost to overflow** (a sign that the tank is too small) and how the water is used. That makes it easier to plan tank sizes and cut wasteful use of treated water.

## Technology
- Java 21
- Java Swing (user interface)
- SQLite database with JDBC (`lib/sqlite-jdbc-3.55.0.0.jar`, included in the repository)
- VS Code, no Maven/Gradle

## Features
- **Dashboard** – buildings, active installations, total estimated collection, current storage, water consumed and overflow, plus the status of every tank.
- **Buildings** – add, view, edit and delete (name, address, roof area). Deleting asks for confirmation.
- **Installations** – register a tank on a building with capacity, runoff coefficient (0–1], installation date and status (ACTIVE/INACTIVE); edit and delete.
- **Rainfall & collection** – record rainfall for an active installation. The estimate is shown live while typing:
  `Collected (L) = Rainfall (mm) × Roof area (m²) × Runoff coefficient`
  (200 m², 50 mm, 0.8 → 8,000 L).
- **Storage monitoring** – current level, remaining capacity and a full history for each tank. Water that does not fit is counted as **overflow**; a tank never exceeds its capacity.
- **Water usage** – record withdrawals (date, litres, purpose such as Gardening, Cleaning, Toilet flushing, or your own text). A withdrawal larger than the stored water is refused.
- **Reports** (with optional From/To date filters) – building-wise collection, monthly collection, water consumption, overflow, and tank utilisation.
- Input validation with clear messages, confirmation before deleting, and confirmation messages after saving.

How the water balance works: every rainfall or withdrawal is saved together with a **new** storage record in one database transaction. Records are never overwritten, so the history is kept and
`collected − overflow − consumed = currently stored`.

## Project structure
```
RainwaterHarvestingSystem/
├── src/com/rainwater/
│   ├── Main.java                    Entry point: initialises the database, opens the window
│   ├── model/                       Data classes (Building, Installation, RainfallRecord,
│   │                                StorageRecord, WaterRecord, ReportTable)
│   ├── dao/                         All SQL (JDBC, prepared statements)
│   │                                BuildingDao, InstallationDao, RainfallDao, StorageDao,
│   │                                WaterDao, ReportDao
│   ├── service/                     Business rules, validation, calculations, transactions
│   │                                Building/Installation/Rainfall/Storage/WaterUsage/
│   │                                Dashboard/ReportService, Validation, Db, ServiceException
│   ├── ui/                          Swing screens (MainFrame + one panel per screen)
│   └── util/                        DatabaseConnection, DatabaseInitializer
├── lib/        SQLite JDBC driver (kept in the repository)
├── test/       AppTests.java – self-checking test program (see docs/testing.md)
├── bin/        Compiled classes (generated, git-ignored)
├── data/       rainwater.db (generated, git-ignored)
└── docs/       user-guide.md, testing.md
```
Flow: `ui → service → dao → model`. The UI never runs SQL; services validate input and decide when a transaction starts; DAOs only contain SQL.

## Database tables
Created automatically in `data/rainwater.db` on first start (existing data is never dropped).

| Table | Purpose |
|---|---|
| `building` | Name (unique), address, roof area (m²). |
| `installation` | Tank on a building: capacity (L), runoff coefficient, install date, status. FK → `building`. |
| `rainfall_record` | Rainfall (mm) on a date, estimated collected litres and `overflow_liters`. FK → `installation`. |
| `storage_record` | Tank level (L) after each change, with a `note`. The newest row is the current level. FK → `installation`. |
| `water_record` | A withdrawal: date, litres, purpose. FK → `installation`. |

Foreign keys are enforced and use `ON DELETE CASCADE`: deleting a building removes its installations and their records. `overflow_liters` and `note` were added in Phase 2 by a safe `ALTER TABLE … ADD COLUMN` migration that runs at startup, so databases created in Phase 1 keep all their data.

## Setup
1. Install JDK 21 (check with `java -version`) and, optionally, the VS Code "Extension Pack for Java".
2. Nothing else: the SQLite JDBC jar is already in `lib/`.

## Compile and run
Run from the project root folder (the database path `data/rainwater.db` is relative).

**PowerShell**
```powershell
New-Item -ItemType Directory -Force bin | Out-Null
javac -d bin -cp "lib/*" (Get-ChildItem -Recurse src -Filter *.java).FullName
java -cp "bin;lib/*" com.rainwater.Main
```

**Git Bash (Windows)**
```bash
mkdir -p bin
javac -d bin -cp "lib/*" $(find src -name '*.java')
java -cp "bin;lib/*" com.rainwater.Main
```
On Linux/macOS use `:` instead of `;` in the classpath. In VS Code you can also open `Main.java` and press **Run**.

## Demo data (optional)
For presentations, `com.rainwater.DemoDataSeeder` fills the local database with sample buildings (named `DEMO - ...`), installations, rainfall, storage history and water usage. It is never run automatically. From the project root, after compiling:
```
java -cp "bin;lib/*" com.rainwater.DemoDataSeeder
```
It uses the normal services, so every record follows the usual rules. It never deletes or changes anything, and running it again skips demo buildings that already exist. The database file stays git-ignored.

## Tests
`test/com/rainwater/AppTests.java` checks the business logic against a temporary database. See [docs/testing.md](docs/testing.md) for the commands and what is covered.

## Known limitations
- Dates are typed as text (`yyyy-MM-dd`); there is no calendar picker.
- Rainfall and withdrawal records cannot be edited or deleted individually, to keep the history reliable (delete the installation to remove its records).
- Records must be entered in date order for each tank, and not before the installation date or in the future.
- Rainfall must be entered per installation; there is no weather data import and no export of reports.
- Single-user desktop application; the database is a local file.
