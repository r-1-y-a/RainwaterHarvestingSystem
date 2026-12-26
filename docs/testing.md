# Testing

`test/com/rainwater/AppTests.java` is a plain Java program (no framework). It prints PASS/FAIL for each check and exits with code 1 if any check fails.

It writes to `data/rainwater.db` **relative to the folder you run it from**, so always run it from an empty temporary folder, never from the project root. Your real database is then untouched.

## Commands (PowerShell, from the project root)
```powershell
$p = (Get-Location).Path
New-Item -ItemType Directory -Force "$p\bin", "$env:TEMP\rw-test-out" | Out-Null
javac -d bin -cp "lib/*" (Get-ChildItem -Recurse src -Filter *.java).FullName
javac -d "$env:TEMP\rw-test-out" -cp "bin;lib/*" test\com\rainwater\AppTests.java

$work = Join-Path $env:TEMP "rw-test-run"
Remove-Item -Recurse -Force $work -ErrorAction SilentlyContinue
New-Item -ItemType Directory $work | Out-Null
Set-Location $work
$cp = "$env:TEMP\rw-test-out;$p\bin;$p\lib\*"
java -cp $cp com.rainwater.AppTests fresh      # all logic checks on a new database
java -cp $cp com.rainwater.AppTests restart    # same database, new JVM: data survived?
Set-Location $p
```
`migrate` upgrades a copy of a Phase 1 database: put such a copy at `data/rainwater.db` inside an empty working folder first, then run `... AppTests migrate` from that folder.

## What is covered
- **fresh**: five tables and foreign keys; building, installation, rainfall, withdrawal and report rules, including invalid and boundary inputs; the 50 mm × 200 m² × 0.8 = 8,000 L example; full tank, empty tank and zero rainfall; overflow; tank never above capacity; withdrawals above storage; storage history kept; capacity edits; dashboard and report totals including date filters; foreign-key rejection and cascade deletes.
- **restart**: the data written by `fresh` is still correct after a new start of the program.
- **migrate**: a Phase 1 database (old schema with rows) is upgraded without losing data and keeps working.

## First-run demo data (`FirstRunTests`)
Same rule: run it from an empty temporary folder. Modes:
- `inproc` – injected failures leave no partial data; a retry seeds everything; a second call adds nothing; demo data is not re-added after the user deletes everything.
- `halt` – kills the whole program in the middle of the first-run seeding (a simulated crash). Afterwards `expect 0 0 0 0 0 0` must pass and the next real launch of `Main` must load the data.
- `makeuser` – prepares a database that already contains a user-made building (launching `Main` must add nothing).
- `expect b i r s w v` – checks the row counts and the `user_version` marker straight from the file. The complete demo data is `expect 3 4 10 17 7 1`.

Example (from an empty folder, after compiling; `Main` opens the window, close it to continue):
```
java -cp "<project>\bin;<project>\lib\*" com.rainwater.Main
java -cp "<tests>;<project>\bin;<project>\lib\*" com.rainwater.FirstRunTests expect 3 4 10 17 7 1
```

## Swing screens (`UiTests`)
`test/com/rainwater/ui/UiTests.java` opens the real main window for a few seconds, so it needs a desktop session (it stops with a message when run headless). Same rule: run it from an empty temporary folder. Modes:
- `demo` – loads the demo data, then:
  - opens every screen at the smallest (1020 × 660) and the default (1240 × 780) window size and checks that no button, field, combo box or label sticks out of its container or is shortened, that every table keeps room for about five rows, that each screen opens scrolled to the top, and that it paints without errors;
  - checks the dashboard figures, one gauge per tank, the chart tooltip, the row counts of every table, the narrow ID column and the storage percentage;
  - runs every report (date fields enabled/disabled as appropriate, date filter and *Clear dates*);
  - drives the forms like a user: a building without a name (warning), adding a building, selecting a row, delete with *No* and then *Yes*, the live rainfall estimate, recording rainfall with overflow, a withdrawal larger than the stored water (refused), a valid withdrawal, and the updated dashboard. Dialogs are answered automatically.
- `empty` – the same layout checks on a database without any data, plus the empty-state texts.

```powershell
javac -d "$env:TEMP\rw-test-out" -cp "bin;lib/*" test\com\rainwater\ui\UiTests.java
# from an empty folder (see above):
java -cp $cp com.rainwater.ui.UiTests demo      # 56 checks
java -cp $cp com.rainwater.ui.UiTests empty     # 23 checks
```
A run takes about 20 seconds. Avoid typing into the test window while it runs; a watchdog ends the run with FAIL if a dialog is left open.
