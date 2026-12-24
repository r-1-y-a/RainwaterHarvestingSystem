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

## Not covered by this program
The Swing screens are not part of `AppTests`. They were exercised separately with a throw-away script that filled in forms, clicked buttons and answered dialogs on the real screens. That script is not part of the repository.
