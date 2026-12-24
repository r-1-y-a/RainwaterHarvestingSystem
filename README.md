# Rainwater Harvesting Management System

A desktop application to record rainwater harvesting installations, estimate water collection, and monitor stored water for different buildings.
It supports **SDG 6 – Clean Water and Sanitation**.

## Current status: Phase 1 (database setup)

Implemented:
- SQLite database connection with foreign-key enforcement.
- Automatic creation of five database tables.
- A `Main` class that initialises the database and prints a check (tables found, foreign keys on).

Not implemented yet: the Swing interface, DAOs, services and all application features.

## Technology
- Java 21
- Swing (planned for the user interface, not built yet)
- SQLite with JDBC (driver: `lib/sqlite-jdbc-3.55.0.0.jar`)
- VS Code, no Maven/Gradle

## Project structure
```
RainwaterHarvestingSystem/
├── src/com/rainwater/
│   ├── Main.java                  Entry point; initialises the database
│   ├── model/                     Data classes (empty for now)
│   ├── dao/                       Database access code (empty for now)
│   ├── service/                   Business logic (empty for now)
│   ├── ui/                        Swing windows (empty for now)
│   └── util/
│       ├── DatabaseConnection.java    Opens connections, turns on foreign keys
│       └── DatabaseInitializer.java   Creates the tables
├── lib/        SQLite JDBC driver jar (kept in the repository)
├── bin/        Compiled .class files (generated, git-ignored)
├── data/       SQLite database file (generated, git-ignored)
├── docs/       Notes and report material
└── .vscode/    VS Code Java settings
```

## Database tables
The database file `data/rainwater.db` is **created automatically** the first time the application runs. The `data/` folder is created too if it is missing.

| Table | Purpose |
|---|---|
| `building` | A building with its name, address and roof area (m²). |
| `installation` | A harvesting system on a building: tank capacity, runoff coefficient, install date and status (`ACTIVE`/`INACTIVE`). |
| `rainfall_record` | Rainfall (mm) on a date for an installation, and the estimated litres collected. |
| `storage_record` | A reading of the litres stored in the tank on a date. Each reading is a new row, so history is kept. |
| `water_record` | A withdrawal of water from the tank: date, litres used and purpose. Rows are only added, so history is kept. |

`installation` refers to `building`; the other three tables refer to `installation`. Foreign keys are enforced, and deleting a parent row also deletes its child rows.

## Compile and run
Run these commands from the project root folder (the path to `data/` is relative).

PowerShell:
```powershell
javac -d bin -cp "lib/*" (Get-ChildItem -Recurse src -Filter *.java).FullName
java -cp "bin;lib/*" com.rainwater.Main
```

Git Bash on Windows (same `;` separator):
```bash
javac -d bin -cp "lib/*" $(find src -name '*.java')
java -cp "bin;lib/*" com.rainwater.Main
```
On Linux/macOS, use `:` instead of `;` in the classpath.

Expected output:
```
Database initialised.
Foreign keys enabled: true
Tables:
  - building
  - installation
  - rainfall_record
  - storage_record
  - water_record
```
Running it again is safe: existing tables and data are kept.
