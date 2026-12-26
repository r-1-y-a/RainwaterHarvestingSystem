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
- A consistent, earthy look on every screen (see *Look and feel*): a sidebar with drawn icons, typographic dashboard figures, water-level gauges, a monthly rainfall and collection chart with hover details, and screens that scroll instead of squeezing in a small window.

How the water balance works: every rainfall or withdrawal is saved together with a **new** storage record in one database transaction. Records are never overwritten, so the history is kept and
`collected − overflow − consumed = currently stored`.

## Project structure
```
RainwaterHarvestingSystem/
├── src/com/rainwater/
│   ├── Main.java                    Entry point: initialises the database, loads demo data on
│   │                                first launch, opens the window
│   ├── DemoDataSeeder.java          The demo records (first launch, or run by hand)
│   ├── model/                       Data classes (Building, Installation, RainfallRecord,
│   │                                StorageRecord, WaterRecord, ReportTable)
│   ├── dao/                         All SQL (JDBC, prepared statements)
│   │                                BuildingDao, InstallationDao, RainfallDao, StorageDao,
│   │                                WaterDao, ReportDao, AppStateDao (first-run marker)
│   ├── service/                     Business rules, validation, calculations, transactions
│   │                                Building/Installation/Rainfall/Storage/WaterUsage/
│   │                                Dashboard/Report/FirstRunService, Validation, Db, ServiceException
│   ├── ui/                          Swing screens (MainFrame + one panel per screen) and the
│   │                                look: Theme (palette, fonts, styled controls), Motifs and
│   │                                Icons (hand-drawn shapes), Gauge, TrendChart, PageHeader,
│   │                                PaperPanel, ScrollablePanel, Themed*UI (buttons, combo boxes,
│   │                                scroll bars), UiUtil (shared layout and table helpers)
│   └── util/                        DatabaseConnection, DatabaseInitializer
├── lib/        SQLite JDBC driver (kept in the repository)
├── test/       AppTests.java, FirstRunTests.java, ui/UiTests.java – self-checking test
│               programs (docs/testing.md)
├── bin/        Compiled classes (generated, git-ignored)
├── data/       rainwater.db (generated, git-ignored)
└── docs/       user-guide.md, testing.md
```
Flow: `ui → service → dao → model`. The UI never runs SQL; services validate input and decide when a transaction starts; DAOs only contain SQL.

## Look and feel
An earthy, organic design built only with standard Swing and Java2D – no extra libraries and no image files.
- **Palette:** forest green `#344B3B`, parchment `#E9E6D9`, sage `#A6AE8A`, terracotta `#BD765B`, sand `#D5C6A5`, charcoal `#393B32`.
- **Fonts:** Georgia (serif) for headings and figures, Segoe UI (sans) for forms, tables and body text. Both ship with Windows; other fonts are used as fallback.
- **Motifs:** small leaves and sprigs, raindrops, ripples and slightly wobbly hand-ruled lines, all drawn in code (`Motifs`, `Icons`).
- **Layout:** every screen has the same page header (serif title, italic subtitle, hand-ruled line) and a form on a sheet of lighter "paper" above its table. Screens scroll vertically when the window is too short (minimum window 1020 × 660), table columns are sized to their contents, and a cell that is still too narrow shows its full text on hover.
- **Where to change it:** colours and fonts live in `ui/Theme.java`; buttons, scroll bars and combo boxes are styled by `ThemedButtonUI`, `ThemedScrollBarUI` and `ThemedComboBoxUI`; the shared page layout and table helpers are in `UiUtil`.

## Database tables
Created automatically in `data/rainwater.db` on first start (existing data is never dropped). The first-run marker uses SQLite's built-in `user_version`, so it needs no extra table.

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

## Demo data (loaded automatically on first launch)
The first time the application starts on a computer, it creates `data/rainwater.db` and fills it with sample data, so every screen already shows meaningful content: 3 buildings (Academic Block, Library Building, Residential Block), 4 installations, 10 rainfall records, 17 storage records and 7 water withdrawals (June to November 2026). The records are ordinary application records and can be edited or deleted like any other. The same data is used by `DemoDataSeeder`.

- **Only once:** a marker in the database file (SQLite `user_version`) remembers that the first-run check was done. Later launches never add demo data again, even if you delete all the demo records.
- **Only on an empty database:** if the database already contains any data, nothing is added. Nothing is ever deleted, reset or overwritten.
- **All or nothing:** the demo data and the marker are saved in one transaction. If setup fails or the program is closed or crashes during it, nothing is saved and the next launch tries again. A failure is reported in the console and does not stop the application.
- **Not in Git:** the database file is ignored by `.gitignore` (`data/*.db`), so each person who clones the repository gets their own fresh database with the demo data.

To start again from the demo data, close the application and delete `data/rainwater.db` (this removes all your data); the next launch recreates it. You can also add any missing demo buildings to an existing database by hand, from the project folder, after compiling:
```
java -cp "bin;lib/*" com.rainwater.DemoDataSeeder
```

## Tests
`test/com/rainwater/AppTests.java` checks the business logic, `FirstRunTests.java` the automatic demo data and `ui/UiTests.java` the Swing screens (layout at the smallest and default window size, displayed figures, and complete actions such as adding, deleting, recording rainfall and withdrawals). All run against temporary databases. See [docs/testing.md](docs/testing.md) for the commands and what is covered.

## Known limitations
- Dates are typed as text (`yyyy-MM-dd`); there is no calendar picker.
- Rainfall and withdrawal records cannot be edited or deleted individually, to keep the history reliable (delete the installation to remove its records).
- Records must be entered in date order for each tank, and not before the installation date or in the future.
- Rainfall must be entered per installation; there is no weather data import and no export of reports.
- Single-user desktop application; the database is a local file.
