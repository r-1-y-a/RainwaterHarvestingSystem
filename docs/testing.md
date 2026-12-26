# Testing

The tests are plain Java programs (no framework) in `test/`. Each prints PASS/FAIL for every check and exits with code 1 if any check fails.

They write to `data/rainwater.db` **relative to the folder you run them from**, so always run each one from an **empty temporary folder**, never from the project root. Your real database is then untouched.

| Program | Modes | Checks |
|---|---|---|
| `AppTests` | `fresh`, `restart`, `migrate` | 113, 6, 7 |
| `FirstRunTests` | `inproc`, `halt`, `makeuser`, `expect …` | 9, (crash), 1, 1 |
| `PlanningTests` | `fresh`, `migrate`, `demo` | 116, 15, 72 |
| `PlanningTests` (Phase 1 fixture) | `phase1`, `migrate-fail`, `migrate-crash` + `migrate-after-crash` | 27, 7, (crash) + 3 |
| `ui/UiTests` | `demo`, `empty` | 98, 30 |

## Commands (PowerShell, from the project root)
```powershell
$p = (Get-Location).Path
New-Item -ItemType Directory -Force "$p\bin", "$env:TEMP\rw-test-out" | Out-Null
javac -d bin -cp "lib/*" (Get-ChildItem -Recurse src -Filter *.java).FullName
javac -d "$env:TEMP\rw-test-out" -cp "bin;lib/*" (Get-ChildItem -Recurse test -Filter *.java).FullName
$cp = "$env:TEMP\rw-test-out;$p\bin;$p\lib\*"

# a fresh, empty working folder for each run:
function New-TestFolder($name) {
    $w = Join-Path $env:TEMP $name
    Remove-Item -Recurse -Force $w -ErrorAction SilentlyContinue
    New-Item -ItemType Directory $w | Out-Null
    Set-Location $w
}
New-TestFolder rw-app;      java -cp $cp com.rainwater.AppTests fresh; java -cp $cp com.rainwater.AppTests restart
New-TestFolder rw-first;    java -cp $cp com.rainwater.FirstRunTests inproc
New-TestFolder rw-plan;     java -cp $cp com.rainwater.PlanningTests fresh
New-TestFolder rw-plan-mig; java -cp $cp com.rainwater.PlanningTests migrate
New-TestFolder rw-plan-demo; java -cp $cp com.rainwater.PlanningTests demo
$fx = "$p\test\fixtures\phase1-database.sql"   # the genuine Phase 1 fixture
New-TestFolder rw-phase1;   java -cp $cp com.rainwater.PlanningTests phase1 $fx
New-TestFolder rw-mig-fail; java -cp $cp com.rainwater.PlanningTests migrate-fail $fx
New-TestFolder rw-mig-crash; java -cp $cp com.rainwater.PlanningTests migrate-crash $fx; java -cp $cp com.rainwater.PlanningTests migrate-after-crash $fx
New-TestFolder rw-ui;       java -cp $cp com.rainwater.ui.UiTests demo
New-TestFolder rw-ui-empty; java -cp $cp com.rainwater.ui.UiTests empty
Set-Location $p
```

## Business logic (`AppTests`)
- **fresh**: five data tables and foreign keys; building, installation, rainfall, withdrawal and report rules, including invalid and boundary inputs; the 50 mm × 200 m² × 0.8 = 8,000 L example; full tank, empty tank and zero rainfall; overflow; tank never above capacity; withdrawals above storage; storage history kept; capacity edits; dashboard and report totals including date filters; foreign-key rejection and cascade deletes.
- **restart**: the data written by `fresh` is still correct after a new start of the program.
- **migrate**: a Phase 1 database (old schema with rows) is upgraded without losing data and keeps working. Put a copy of a Phase 1 database at `data/rainwater.db` inside an empty working folder first, then run `... AppTests migrate` from that folder. (A Phase 1 database can be made by running the `DatabaseInitializer` of commit `e05bb83` in an empty folder.)

## First-run demo data (`FirstRunTests`)
- `inproc` – injected failures leave no partial data; a retry seeds everything; a second call adds nothing; demo data is not re-added after the user deletes everything.
- `halt` – kills the whole program in the middle of the first-run seeding (a simulated crash). Afterwards `expect 0 0 0 0 0 0` must pass and the next real launch of `Main` must load the data.
- `makeuser` – prepares a database that already contains a user-made building (launching `Main` must add nothing: `expect 1 0 0 0 0 1`).
- `expect b i r s w v` – checks the row counts (building, installation, rainfall, storage, water) and the `user_version` marker straight from the file. The complete demo data is `expect 17 18 340 521 248 1`.

Example (from an empty folder, after compiling; `Main` opens the window, close it to continue):
```
java -cp "<project>\bin;<project>\lib\*" com.rainwater.Main
java -cp "<tests>;<project>\bin;<project>\lib\*" com.rainwater.FirstRunTests expect 17 18 340 521 248 1
```

## Institution, demand and Smart Water Planning (`PlanningTests`)
- **fresh**
  - *Institution:* placeholder profile on a new database; required name, e-mail and phone checks, length limit; saving and changing the profile; a second institution row is rejected.
  - *Demand:* building without demand (not configured, 7-day default); manual requirement, reserve period, use and sharing saved; editing name/address keeps the demand; changing requirement and period; zero demand; negative, text and absurd requirements and reserve periods of 0, 366, −3, 2.5 and text are rejected; every building belongs to the institution.
  - *Reserve calculations* with real tanks and records (1 mm = 100 L): below reserve; reserve exactly achieved; surplus; reserve larger than the tank (effective reserve = capacity, shortfall, full tank = 100 %); empty tank (low storage, 0 days); two active tanks added up and an inactive tank (holding water) excluded; demand not configured; no tank (no division by zero); no contradictory advice.
  - *Institution-wide analysis:* totals of demand, required and effective reserve, storage, surplus and deficit; counts per status; one sharing opportunity with the right amount and wording; no transfer for a building without a sharing arrangement, with an explanatory note; **the analysis changes no record and no tank level**.
  - *Pure rules:* the 25 % low-storage and 10 % surplus boundaries; no active tank; review note when recorded use differs by more than 30 %; the configured demand is never replaced.
  - *Historical estimate:* 3 withdrawals over 14 days is enough; 10 days or 2 withdrawals is not (no average shown); with real records the 30-day window ends at the latest record, an older withdrawal is excluded and 9,000 L / 30 days = 300 L/day.
  - *Reserve report:* all 14 columns and the values of one building row, "capacity short", words for not configured / no tank, institutional totals in the summary, the building filter, no change to the data; *CSV:* layout, quoting, plain numbers, the written file (UTF-8 with byte order mark) and a clear error for an impossible location.
- **migrate**: builds a database exactly as the previous version created it (with rows and the first-run marker), upgrades it twice and checks that every record and tank level is unchanged, the new columns have safe defaults, a placeholder institution was created and linked, there are no foreign-key violations, planning works before and after entering demand, an old inactive tank is not counted, new withdrawals still work, and the first-run logic neither adds demo data nor replaces the institution.
- **demo**: on a new database the first run creates RNSIT, Bengaluru with the 17 campus buildings (no generic names, no sister institution, no duplicate or Mini Auditorium record, 3 boys' hostels and 1 girls' hostel) and 18 installations (one inactive); different demands and reserve periods; the status of every building (5 below reserve, 5 achieved, 5 surplus, 2 low storage), the two capacity-short buildings, deficits, surplus and coverage; the institutional totals; historical estimates (2 buildings with too few withdrawals, 15 with an estimate, 3 flagged for review); 5 sharing opportunities only between buildings with an arrangement, never offering more than a surplus, and 3 notes; the water balance and totals; no storage above capacity, records in date order and not before installation; storage = the latest record of every active tank, counted once; the inactive tank excluded; a too-large withdrawal and rain on the inactive tank are refused; planning changes nothing; the first run is not repeated, and a manual seeder run adds nothing and keeps the user's institution profile, demand and sharing settings.

### Migration of a genuine Phase 1 database (fixture)
`test/fixtures/phase1-database.sql` holds the `CREATE TABLE` statements copied verbatim from a database made by the Phase 1 version (commit `e05bb83`) and rows written the Phase 1 way (3 buildings, 4 installations including an inactive tank holding water, 5 rainfall, 7 storage and 2 withdrawal records). Each mode builds `data/rainwater.db` from it in the empty working folder:
- **phase1** – after the upgrade: exactly one institution, the placeholder "My Institution" with id 1; every building has `institution_id = 1`, none NULL or invalid; defaults 0 L/day, 7 days, no use, no sharing; every original value of every table unchanged; overflow 0 and no note on old rows; `foreign_key_check` empty and `integrity_check` ok; planning works (inactive water not counted); running the upgrade twice more changes nothing; the first run skips the demo data and keeps the placeholder; a later start keeps the user's profile and demand; a reference to a missing institution is repaired.
- **migrate-fail** – a failure is injected after each of the six upgrade steps in turn (through `DatabaseInitializer.setStepListener`, used only by tests); every time the database afterwards has exactly the Phase 1 schema and every Phase 1 value, and a normal start then upgrades it.
- **migrate-crash** then **migrate-after-crash** – the program is killed (`Runtime.halt`) after the buildings were linked but before the upgrade finished; the next run finds the untouched Phase 1 database, upgrades it completely and has lost nothing.

## Swing screens (`UiTests`)
`test/com/rainwater/ui/UiTests.java` opens the real main window for a few seconds, so it needs a desktop session (it stops with a message when run headless). Modes:
- `demo` – loads the demo data, then:
  - opens all nine screens at the smallest (1020 × 660) and the default (1240 × 780) window size and checks that no button, field, check box, combo box or label sticks out of its container or is shortened, that every table keeps room for about five rows, that each screen opens scrolled to the top, and that it paints without errors;
  - checks the dashboard figures and its planning overview (counts and totals), the institution name, one gauge per tank, both chart tooltips, the row counts of every table, the narrow ID column and the storage percentage;
  - checks the Smart Water Planning screen: totals, the status of each building, recommendations, the sharing opportunity and the note, and that every wrapped text has room for all its lines;
  - the Buildings screen: the historical suggestion (Civil Engineering Block), *Use suggestion* fills the field without saving, "not enough data" for the MCA Department Building;
  - runs every report (date and building filters enabled only where they apply), the date filter, *Clear dates*, the reserve report (14 columns, totals, one building) and a CSV export;
  - drives the forms like a user: a building without a name and one with a negative requirement (warnings), adding a building with demand and checking its table row, delete with *No* and then *Yes*, an invalid e-mail and a new institution profile (shown on the planning screen and in the report), the live rainfall estimate, recording rainfall with overflow, a withdrawal larger than the stored water (refused), a valid withdrawal, and the updated dashboard and planning status. Dialogs are answered automatically.
- `empty` – the same layout checks on a database without any data, plus the empty-state texts (dashboard, planning, institution placeholder).

A run takes about 30 seconds. Avoid typing into the test window while it runs; a watchdog ends the run with FAIL if a dialog is left open.

## Visual inspection
The layout checks above are automatic. In addition, the screens were captured from the real window (demo data and empty database, at 1020 × 660 and 1240 × 720, including the scrolled parts of the long screens) and looked at, and `Main` was started from an empty folder to confirm that the first launch loads the demonstration data.
