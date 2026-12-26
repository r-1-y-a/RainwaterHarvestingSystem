# User guide

The application serves **one institution** (a college, school, office campus, ...) with all its buildings and their rainwater tanks. A fresh installation contains the demonstration institution, RNSIT, Bengaluru, with 17 of its campus buildings. Only the building names follow the campus: the roof areas, tank capacities, water demands and records are illustrative assumptions, not RNSIT's real figures (see the README). Replace them with your own institution, buildings and tanks: enter your details on the **Institution** screen and delete the demo buildings.

If you open a database from an earlier version of the application, it keeps all its buildings and records: it receives the neutral profile "My Institution" (enter your real details on the Institution screen), every building belongs to it, and each building shows "demand not configured" with a 7-day reserve period until you enter its requirement. No demo buildings are ever added to a database that already has data.

Start the application (see the README). The green sidebar on the left opens each screen; the current screen is marked with a terracotta bar. Every screen reloads its data when you open it. A good order for setting up:

1. **Institution** – enter the institution's name (required), location and, if you like, a contact person or office, e-mail and phone, then *Save profile*. The name appears on the dashboard, the planning screen and the reserve report.
2. **Buildings** – fill in name and roof area (m²), click *Add building*. Click a row to edit it (*Update selected*) or remove it (*Delete selected*, asks for confirmation). For planning, also fill in:
   - **Building use** – choose one (Academic, Library, Hostel / residential, Laboratory, ...) or type your own.
   - **Daily water requirement (L/day)** – how much water the building needs from its tanks per day. Leave it empty if it is not known yet ("not configured").
   - **Reserve period (days)** – how many days of that demand to keep in store; 7 if left empty, at most 365.
   - **Water sharing** – tick it only if a real pipe or tanker arrangement can move water to or from this building. Transfers are suggested only between such buildings.

   When you select a building, the line above the buttons shows its daily use **estimated from the withdrawal records**, or says that there is not enough data. *Use suggestion* copies the estimate into the requirement field; nothing changes until you click *Update selected*.
3. **Installations** – choose the building, enter the tank capacity in litres, the runoff coefficient (share of rain that reaches the tank, between 0 and 1, about 0.8 for most roofs) and the installation date, then *Add installation*. Set the status to INACTIVE for a tank that is out of use (rainfall cannot be recorded for it, and it does not count as available storage in planning).
4. **Rainfall** – pick the installation, the date and the rainfall in mm. The estimated collection is shown while you type. *Record rainfall* adds the water to the tank; whatever does not fit is saved as **overflow** and a message shows the split.
5. **Water Usage** – pick the installation, date, litres and purpose (choose one or type your own). The available water is shown; you cannot withdraw more than that.
6. **Storage** – shows capacity, current level, remaining capacity, a water-level gauge and the full history of changes for a tank. The gauge turns terracotta at 95 % or more: the next rain is likely to overflow.
7. **Smart Water Planning** – see below.
8. **Reports** – choose a report, optionally enter a period (From/To, `yyyy-MM-dd`) and click *Show report*; *Clear dates* shows everything again. The line above the table gives totals. For the *Building-wise Water Reserve & Optimisation* report you can choose one building or all buildings. *Export CSV...* saves the report shown as a file for Excel or LibreOffice.
9. **Dashboard** – the six totals (buildings, active installations, collected, stored, consumed, overflow); the Smart Water Planning overview (buildings below / meeting / above their reserve, daily demand, reserve required, water available, total surplus and deficit, and the reserve comparison chart); a gauge for every tank; and a chart of rainfall and collection by month (green bars: water that reached the tanks, terracotta: overflow, line: rainfall in mm on the right-hand scale). Hover over a month or a building for the exact figures.

## Smart Water Planning
For every building, using only its **active** tanks:
- **Required reserve** = daily requirement × reserve period. If the tanks are smaller than that, the reserve target becomes the tank capacity and the building is marked **capacity short**.
- **Current storage** = the water in all its active tanks now.
- **Coverage** = how many days the stored water lasts at the daily requirement.
- **Surplus** = water above the reserve target; **deficit** = water missing to reach it.
- **Tank utilisation** = how full its active tanks are.

Each building gets one status – *Low storage* (under a quarter of the target), *Below reserve*, *Reserve achieved*, *Surplus available* (at least 10 % above the target), *Demand not configured* or *No active storage* – and a recommended action in green (first line), followed by any notes in italics.

**Reading the reserve comparison chart:** each row is a building on the same litre scale. The pale track is its tank capacity, the bar is the water stored (green up to the target, sage for the surplus, terracotta when below target), the hatched part is the deficit, the dark tick is the reserve target and a dashed tick beyond the track is a reserve the tanks cannot hold. The number on the right is the coverage in days.

**Water-sharing opportunities:** when one building has a surplus and another is below its target, and both have a sharing arrangement, the screen lists a *potential opportunity* with an amount. It is only a suggestion for a person to consider: the application never moves water between buildings and does not know whether pipes, pumps or tankers are available. If a transfer is really carried out, record the water taken from the giving tank as a normal withdrawal.

**Historical estimate:** the average daily use over up to 30 days that end on the building's latest record, from at least 3 withdrawals over at least 14 days. It is marked *estimated*; the requirement you entered (*manual*) is always the one used for planning.

## Who does what
The intended responsibilities are: the **institution administrator** keeps the institution profile, buildings, installations, requirements and reserve periods up to date and reviews the planning results and reports; a **building coordinator** supplies or checks a building's demand information and follows its storage and use; **maintenance staff** record rainfall and withdrawals. The application itself has no logins: everyone using the computer can do everything.

## Finding your way around
- Required fields are marked with a terracotta `*`.
- Click a table row to load it into the form above. If a table cell is too narrow for its text, hover over it to see all of it; wide tables scroll sideways.
- In a small window the screen scrolls, so the form and at least a few table rows always stay visible.
- Messages, warnings and confirmation questions appear in small dialogs; read them before clicking.

## Rules worth knowing
- Roof area, tank capacity and withdrawals must be greater than 0; rainfall may be 0.
- The daily water requirement may be empty or 0 (not configured) but not negative; the reserve period is a whole number of days from 1 to 365.
- Dates must be written `yyyy-MM-dd`, must not be in the future, and must not be before the installation date.
- For each tank, enter records in date order (a new record cannot be older than the latest storage entry).
- Tank capacity cannot be reduced below the water currently stored.
- Deleting a building or installation also deletes its records permanently.
