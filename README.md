# Rainwater Harvesting Management System

The Rainwater Harvesting Management System is a reusable institution-level application designed to monitor and optimise rainwater utilisation across multiple buildings within a single institution. It analyses individual building water requirements, estimates reserve needs, identifies surplus and deficit availability, and generates recommendations for efficient water management. RNSIT, Bengaluru, is used as the demonstration institution.

It is a Java desktop application: it records harvesting installations, estimates how much water each roof collects, monitors stored and used water, and plans each building's water reserve.

## SDG 6 – Clean Water and Sanitation
Rainwater harvesting reduces pressure on groundwater and mains supply. The application shows an institution how much rain its roofs can supply, how full its tanks are, how much water is **lost to overflow** (a sign that a tank is too small), how the water is used, and whether every building holds enough water for the days ahead. That makes it easier to size tanks, share water sensibly and cut wasteful use of treated water.

## Scope: one institution, many buildings
- **One institution per installation** of the application (one local database). The institution's name, location and contact are entered on the **Institution** screen, so the same software can be used by any college, university, school, office campus or other multi-building institution. RNSIT, Bengaluru, is only the demonstration data loaded on a fresh installation.
- **Many buildings** in that institution, each with **one or more harvesting installations (tanks)**.
- **One central view** for the whole institution: the dashboard, Smart Water Planning and the reports.
- Not included: city-wide management, several institutions in one database, or cloud hosting.

## Technology
- Java 21
- Java Swing and Java2D (user interface, charts and drawings)
- SQLite database with JDBC (`lib/sqlite-jdbc-3.55.0.0.jar`, included in the repository)
- VS Code, no Maven/Gradle, no other libraries

## Features
- **Dashboard** – buildings, active installations, total estimated collection, current storage, water consumed and overflow; a **Smart Water Planning overview** (buildings below / meeting / above their reserve, total daily demand, reserve requirement, water available, total surplus and deficit, and a building-wise chart of stored water against each reserve target); the level of every tank; monthly rainfall and collection.
- **Smart Water Planning** (new) – institution-wide reserve figures, a building-wise reserve comparison chart, the analysis and recommendation for every building, and potential water-sharing opportunities. See *Smart Water Planning* below.
- **Buildings** – add, view, edit and delete (name, address, roof area) and each building's **water demand**: building use, daily water requirement (litres per day), reserve period (days, default 7) and whether a pipe or tanker **sharing arrangement** exists. The table shows the required reserve and the reserve status. For the selected building, the daily use **estimated from its withdrawal records** is offered as a suggestion that is copied into the form only on request.
- **Installations** – register a tank on a building with capacity, runoff coefficient (0–1], installation date and status (ACTIVE/INACTIVE); edit and delete.
- **Rainfall & collection** – record rainfall for an active installation. The estimate is shown live while typing:
  `Collected (L) = Rainfall (mm) × Roof area (m²) × Runoff coefficient`
  (200 m², 50 mm, 0.8 → 8,000 L).
- **Storage monitoring** – current level, remaining capacity and a full history for each tank. Water that does not fit is counted as **overflow**; a tank never exceeds its capacity.
- **Water usage** – record withdrawals (date, litres, purpose such as Gardening, Cleaning, Toilet flushing, or your own text). A withdrawal larger than the stored water is refused.
- **Reports** – building-wise collection, monthly collection, water consumption, overflow, tank utilisation and the new **Building-wise Water Reserve & Optimisation Report**; optional From/To date filters, a building filter for the reserve report, and **CSV export** of any report.
- **Institution** (new) – the institution profile (name, location, contact person or office, e-mail, phone), the scope of the installation and the intended responsibilities.
- Input validation with clear messages, confirmation before deleting, and confirmation messages after saving.
- A consistent, earthy look on every screen (see *Look and feel*).

How the water balance works: every rainfall or withdrawal is saved together with a **new** storage record in one database transaction. Records are never overwritten, so the history is kept and
`collected − overflow − consumed = currently stored`.

## Smart Water Planning
Every building has its own **daily water requirement** (litres per day it needs from its tanks) and **reserve period** (how many days of that demand should be kept in store). Different building types – academic blocks, libraries, hostels, laboratories, administrative buildings – can have completely different values. The planning module then calculates, for each building, using only its **active** tanks:

| Figure | Rule |
|---|---|
| Required reserve | daily requirement × reserve period |
| Effective reserve | MIN(required reserve, total active tank capacity) – a reserve the tanks cannot hold is flagged as *insufficient capacity* |
| Current storage | sum of the current level of every active tank (the newest storage record of each tank, counted once) |
| Reserve coverage | current storage ÷ daily requirement, in days ("Demand not configured" when there is no requirement) |
| Surplus | MAX(0, current storage − effective reserve) |
| Deficit | MAX(0, effective reserve − current storage) |
| Tank utilisation | current storage ÷ total active capacity × 100 ("No active tank" when there is none) |

**Status and recommendation** (one status per building, simple documented rules):
- *Demand not configured* – no daily requirement: asks for one (and mentions the historical estimate, if there is one).
- *No active storage* – a requirement but no active tank: register or reactivate a tank.
- *Low storage* – less than 25 % of the effective reserve: conserve water now and review usage and harvesting capacity.
- *Below reserve* – some water but less than the effective reserve: conserve until the reserve is rebuilt (shows the deficit and coverage).
- *Reserve achieved* – at or slightly above the target (surplus under 10 % of it): maintain the reserve.
- *Surplus available* – at least 10 % above the target: keep the surplus for future demand; it is potentially available for an authorised alternative use or for sharing.

Additional notes are added when they apply: the reserve exceeds the tank capacity (review tank capacity or reserve period), water is held in inactive tanks (not counted), or the recorded use differs from the configured requirement by more than 30 % (review the requirement). The rules never give contradictory advice (for example "conserve" together with "surplus").

**Historical demand estimate.** Average daily consumption = withdrawals in the observation period ÷ days in the period. The period covers up to 30 days ending on the building's newest rainfall or withdrawal record (days after the last record are unknown, so they are not counted as zero use) and never starts before its first installation. At least 3 withdrawals over at least 14 days are needed; otherwise the application says "not enough data" instead of showing a misleading average. The estimate is only shown as a suggestion, labelled *estimated*; the administrator's *manual* requirement is always the one used for planning and is never replaced automatically.

**Institution-wide analysis and water sharing.** The totals (demand, required reserve, storage, surplus, deficit) and the number of buildings below, meeting and above their reserve are shown for the whole institution. When a building with a surplus and a building below its target both have a recorded sharing arrangement, a **potential opportunity** is listed, for example: *"Dr. R.N. Shetty Auditorium has 19,000.00 L above its reserve target, while Boys' Hostel Block 2 is 7,960.00 L below its target. Consider an authorised transfer of up to 7,960.00 L if suitable physical infrastructure and arrangements are available."* A building's surplus is never offered more than once in total. If one of them has no arrangement, a note explains that no transfer is suggested.

> **Suggested opportunities are not transfers.** The application never moves, subtracts or adds water because of a recommendation, and it does not assume that tanks are connected or that pumping or tankers exist. A transfer happens only in the real world, with human approval. Afterwards, the water taken from the giving building's tank can be recorded as an ordinary withdrawal; filling the receiving tank other than by rainfall cannot be recorded in this version (see *Limitations*).

The planning module uses **rule-based calculations on the recorded data and the configured demand only**. It does not use artificial intelligence or machine learning, live weather forecasts, IoT sensors or automated water transfers.

## Intended responsibilities
The real-world operation is meant to be shared like this:
- **Institution administrator** – keeps the institution profile up to date, registers buildings and installations, sets each building's daily requirement and reserve period, and reviews the planning results, reports and recommendations.
- **Building coordinator** – supplies or checks the demand information of a building and follows its storage and consumption.
- **Maintenance staff** – records rainfall, withdrawals and tank-related changes.

This version is a **single-user desktop application without logins, user accounts or permissions**: the roles describe how the work should be organised, not access control.

## Project structure
```
RainwaterHarvestingSystem/
├── src/com/rainwater/
│   ├── Main.java                    Entry point: initialises the database, loads demo data on
│   │                                first launch, opens the window
│   ├── DemoDataSeeder.java          The demo institution and records (first launch, or by hand)
│   ├── model/                       Data classes (Institution, Building, Installation,
│   │                                RainfallRecord, StorageRecord, WaterRecord, ReportTable)
│   ├── dao/                         All SQL (JDBC, prepared statements)
│   │                                InstitutionDao, BuildingDao, InstallationDao, RainfallDao,
│   │                                StorageDao, WaterDao, ReportDao, PlanningDao,
│   │                                AppStateDao (first-run marker)
│   ├── service/                     Business rules, validation, calculations, transactions
│   │                                Institution/Building/Installation/Rainfall/Storage/
│   │                                WaterUsage/Dashboard/Report/Planning/FirstRunService,
│   │                                ReportExporter (CSV), Validation, Db, ServiceException
│   ├── ui/                          Swing screens (MainFrame + one panel per screen:
│   │                                Dashboard, Planning, Building, Installation, Rainfall,
│   │                                Storage, WaterUsage, Reports, Institution) and the look:
│   │                                Theme, Motifs, Icons, Gauge, TrendChart, ReserveChart,
│   │                                FigureBand, PageHeader, PaperPanel, ScrollablePanel,
│   │                                FitTable, FitLabel, WrapText, Themed*UI, UiUtil
│   └── util/                        DatabaseConnection, DatabaseInitializer (schema + migrations)
├── lib/        SQLite JDBC driver (kept in the repository)
├── test/       AppTests, FirstRunTests, PlanningTests, ui/UiTests – self-checking test
│               programs (docs/testing.md); fixtures/phase1-database.sql – a genuine Phase 1
│               database (schema copied from the Phase 1 version) for the migration tests
├── bin/        Compiled classes (generated, git-ignored)
├── data/       rainwater.db (generated, git-ignored)
└── docs/       user-guide.md, testing.md
```
Flow: `ui → service → dao → model`. The UI never runs SQL; services validate input, calculate and decide when a transaction starts; DAOs only contain SQL.

## Look and feel
An earthy, organic design built only with standard Swing and Java2D – no extra libraries and no image files.
- **Palette:** forest green `#344B3B`, parchment `#E9E6D9`, sage `#A6AE8A`, terracotta `#BD765B`, sand `#D5C6A5`, charcoal `#393B32`.
- **Fonts:** Georgia (serif) for headings and figures, Segoe UI (sans) for forms, tables and body text. Both ship with Windows; other fonts are used as fallback.
- **Motifs:** small leaves and sprigs, raindrops, ripples and slightly wobbly hand-ruled lines, all drawn in code (`Motifs`, `Icons`).
- **Planning colours:** forest green = stored water up to the target, sage = surplus above it, terracotta = below target, hatched terracotta = the deficit, a dark tick = the reserve target and a dashed terracotta tick = a wanted reserve beyond the tank capacity.
- **Layout:** every screen has the same page header (serif title, italic subtitle, hand-ruled line). Screens scroll vertically when the window is too short (minimum window 1020 × 660); tables size their columns to their contents and scroll sideways when they have more columns than fit; a cell that is still too narrow shows its full text on hover; recommendations and long summaries wrap instead of being cut off.
- **Where to change it:** colours and fonts live in `ui/Theme.java`; buttons, scroll bars and combo boxes are styled by `ThemedButtonUI`, `ThemedScrollBarUI` and `ThemedComboBoxUI`; the shared page layout and table helpers are in `UiUtil`.

## Database tables
Created automatically in `data/rainwater.db` on first start (existing data is never dropped). The first-run marker uses SQLite's built-in `user_version`, so it needs no extra table.

| Table | Purpose |
|---|---|
| `institution` | The single institution of this database (`id` is always 1): name, location, contact person, e-mail, phone. |
| `building` | Name (unique), address, roof area (m²), `institution_id` (FK → `institution`), `daily_demand_liters` (0 = not configured), `reserve_days` (1–365, default 7), `demand_context` (building use), `sharing_available` (0/1). |
| `installation` | Tank on a building: capacity (L), runoff coefficient, install date, status. FK → `building`. |
| `rainfall_record` | Rainfall (mm) on a date, estimated collected litres and `overflow_liters`. FK → `installation`. |
| `storage_record` | Tank level (L) after each change, with a `note`. The newest row is the current level. FK → `installation`. |
| `water_record` | A withdrawal: date, litres, purpose. FK → `installation`. |

Foreign keys are enforced and use `ON DELETE CASCADE`: deleting a building removes its installations and their records.

**Migrations (existing databases).** At every start, table creation and all upgrades run inside **one transaction**: `overflow_liters` and `note` (Phase 2), then the `institution` table with a neutral placeholder profile ("My Institution", id 1) and the five new building columns, added with `ALTER TABLE … ADD COLUMN` and safe defaults. Every pre-existing building is linked to that institution (`institution_id = 1`); a building whose reference is missing or points to an institution that does not exist is linked again at the next start. Existing buildings start with "demand not configured" (0 L/day), a 7-day reserve period, no building use and no sharing arrangement. No table is ever dropped or recreated and no row is changed apart from this linking, so databases made by any earlier version keep all their buildings, installations, rainfall, storage and withdrawal records. Every step first checks whether it is still needed, so running it again changes nothing; if the upgrade fails or the program is stopped in the middle, the transaction is rolled back and the database is exactly as before (tested with a genuine Phase 1 database, injected failures after every step and a killed process). Only a brand-new, empty database receives the RNSIT demonstration profile and buildings.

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

**Using it for another institution:** start with an empty `data` folder (or delete `data/rainwater.db`), open the **Institution** screen and replace the RNSIT demonstration profile, delete the demo buildings, then register your own buildings with their daily requirements and reserve periods, and their tanks. An existing database from an earlier version is upgraded instead: it keeps its buildings and records, gets the neutral "My Institution" profile to fill in, and never receives demo buildings.

## Demo data (loaded automatically on first launch)
The first time the application starts on a computer with an empty database, it creates `data/rainwater.db` and fills it with the demonstration institution **RNS Institute of Technology (RNSIT), Bengaluru**: 17 campus buildings, 18 installations (one active tank per building and one inactive tank), 340 rainfall records, 521 storage records and 248 water withdrawals (June to December 2026). Every record is created through the normal services, so every rule applies and every balance is consistent (`collected − overflow − consumed = stored`, no tank above its capacity, records in date order).

> **RNSIT is demonstration data only.** The building **names** follow the RNSIT campus. The **building uses, roof areas, tank capacities, daily water demands, reserve periods, sharing arrangements, rainfall and withdrawals are illustrative assumptions** chosen to demonstrate the planning features. They are **not** measurements or official figures of RNSIT's real infrastructure, and the building list is not an official RNSIT inventory.

**RNSIT and its sister institutions.** RNS First Grade College, RNS PU College and RNS International School share the larger campus but are separate institutions, so they are **not** included as RNSIT buildings. (Each could use its own installation of the application.)

**Which facilities are separate buildings (assumptions).** Only distinct physical buildings are modelled, one record each, using the campus facilities supplied for the demonstration:
- Each academic and departmental building in that list is treated as its own building: Computer Science & IT Block, Computer Science New Block, ECE Block, EEE Block, Mechanical Engineering Block, Civil Engineering Block, MBA and Research Centre, MCA Department Building and RNS School of Architecture.
- RNSIT Admin Block, Central Library, Dr. R.N. Shetty Auditorium and the Food Court and Cafeteria are treated as separate buildings; the food court and cafeteria are one facility.
- The three boys' hostel blocks are separate buildings; their numbers 1–3 are labels chosen for the demo. The girls' hostel is one block.
- **RNSIT Mini Auditorium is not modelled separately**: the information available did not establish whether it is a building of its own or a hall inside another building, so no separate record was invented for it.

All 17 buildings have one active tank with a runoff coefficient of 0.85 (hostels and the food court 0.80), installed on 15 January 2026, and record the same campus rainfall (20 rain days, June–December 2026). Illustrative figures, and what Smart Water Planning makes of them:

| Building | Use (assumed) | Roof (m²) | Tank (L) | Demand (L/day) × reserve | Stored now | Planning result |
|---|---|---|---|---|---|---|
| Computer Science & IT Block | Academic | 1,200 | 25,000 | 2,000 × 7 d | 8,400 L | Below reserve |
| Computer Science New Block | Academic | 1,000 | 20,000 | 1,500 × 7 d | 11,200 L | Reserve achieved |
| ECE Block | Academic and laboratories | 1,100 | 20,000 | 1,600 × 7 d | 16,000 L | Surplus; recorded use much lower than configured (review) |
| EEE Block | Academic and laboratories | 900 | 15,000 | 1,200 × 7 d | 5,000 L | Below reserve (no sharing arrangement) |
| Mechanical Engineering Block | Laboratory and workshops | 1,400 | 18,000 | 3,000 × 7 d | 13,500 L | Below reserve; **insufficient capacity** (21,000 L wanted); review |
| Civil Engineering Block | Laboratory | 1,000 | 20,000 | 1,800 × 7 d | 13,000 L | Reserve achieved |
| MBA and Research Centre | Academic | 700 | 12,000 | 600 × 7 d | 9,000 L | Surplus |
| MCA Department Building | Academic | 500 | 8,000 | 500 × 7 d | 2,600 L | Below reserve; **too few withdrawals for an estimate** |
| RNS School of Architecture | Academic and studios | 900 | 15,000 | 900 × 7 d | 6,800 L | Reserve achieved |
| RNSIT Admin Block | Administrative | 900 | 15,000 | 700 × 7 d | 9,500 L | Surplus |
| Central Library | Library | 800 | 10,000 | 400 × 10 d | 4,200 L | Reserve achieved; review |
| Dr. R.N. Shetty Auditorium | Auditorium | 1,800 | 30,000 | 500 × 14 d | 26,000 L | Surplus; **too few withdrawals for an estimate** |
| Food Court and Cafeteria | Canteen | 600 | 10,000 | 2,500 × 3 d | 1,200 L | **Low storage** |
| Boys' Hostel Block 1 | Hostel / residential | 1,200 | 50,000 (+10,000 inactive) | 4,000 × 5 d | 34,000 L | Surplus; inactive tank not counted |
| Boys' Hostel Block 2 | Hostel / residential | 1,100 | 40,000 | 3,800 × 5 d | 11,040 L | Below reserve |
| Boys' Hostel Block 3 | Hostel / residential | 1,000 | 25,000 | 3,600 × 7 d | 5,000 L | **Low storage** and **insufficient capacity** (no sharing arrangement) |
| Girls' Hostel Block | Hostel / residential | 1,300 | 50,000 | 3,500 × 5 d | 19,000 L | Reserve achieved |

Institution totals: 32,100 L/day demand, 196,800 L required reserve, 195,440 L stored, 50,500 L surplus, 48,660 L deficit; 7 buildings below, 5 meeting and 5 above their reserve. Buildings marked with a sharing arrangement give five potential opportunities (for example the auditorium's surplus towards Boys' Hostel Block 2); notes explain why no transfer is suggested for EEE Block, MCA Department Building and Boys' Hostel Block 3. The demands follow simple reasoning – hostels and the food court use the most water per day, laboratories and workshops more than lecture buildings, the library, admin block and auditorium the least (the auditorium keeps a longer reserve for events, the food court a short one) – but they remain assumptions.

- **Only once:** a marker in the database file (SQLite `user_version`) remembers that the first-run check was done. Later launches never add demo data again, even if you delete all the demo records.
- **Only on an empty database:** if the database already contains any data, nothing is added: existing buildings are not renamed, no demo buildings are added, and the institution profile, demands and sharing settings are not changed. Nothing is ever deleted, reset or overwritten.
- **All or nothing:** the demo data, the demonstration profile and the marker are saved in one transaction. If setup fails or the program is closed or crashes during it, nothing is saved and the next launch tries again. A failure is reported in the console and does not stop the application.
- **Not in Git:** the database file is ignored by `.gitignore` (`data/*.db`), so each person who clones the repository gets their own fresh database with the demo data.

To start again from the demo data, close the application and delete `data/rainwater.db` (this removes all your data); the next launch recreates it. You can also add any missing demo buildings to an existing database by hand, from the project folder, after compiling (an institution profile you entered is kept):
```
java -cp "bin;lib/*" com.rainwater.DemoDataSeeder
```

## Tests
`test/com/rainwater/AppTests.java` checks the business logic, `FirstRunTests.java` the automatic demo data, `PlanningTests.java` the institution profile, building demand, reserve calculations, recommendations, institution-wide analysis, the reserve report, CSV export, the RNSIT demonstration data and the upgrade of earlier databases (including a genuine Phase 1 fixture, failures injected at every step and a killed process), and `ui/UiTests.java` the Swing screens (layout at the smallest and default window size, displayed figures, and complete user actions). All run against temporary databases. See [docs/testing.md](docs/testing.md) for the commands and what is covered.

## Limitations and future scope
- **Single user, no access control:** one local database file, no logins or role-based permissions (the roles above are organisational only). Future scope: user accounts with administrator, coordinator and maintenance roles.
- **Planning uses recorded data only:** no weather forecasts, sensors or automatic readings; demand is entered by the administrator and the historical estimate depends on how completely withdrawals are recorded. Future scope: rainfall forecasts and tank-level sensors.
- **Transfers are suggestions:** the application does not record a transfer between buildings as one operation, and filling a tank other than by rainfall (for example from a tanker) cannot be recorded. Future scope: a transfer record with approval, and manual tank readings.
- **One institution per database:** another institution uses its own installation (database); there is no multi-institution or city-wide view.
- Dates are typed as text (`yyyy-MM-dd`); there is no calendar picker.
- Rainfall and withdrawal records cannot be edited or deleted individually, to keep the history reliable (delete the installation to remove its records).
- Records must be entered in date order for each tank, and not before the installation date or in the future.
- Rainfall must be entered per installation; there is no weather data import.
