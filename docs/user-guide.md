# User guide

Start the application (see the README), then follow the order below. The green sidebar on the left opens each screen; the current screen is marked with a terracotta bar. Every screen reloads its data when you open it.

1. **Buildings** – fill in name and roof area (m²), click *Add building*. Click a row to edit it (*Update selected*) or remove it (*Delete selected*, asks for confirmation).
2. **Installations** – choose the building, enter the tank capacity in litres, the runoff coefficient (share of rain that reaches the tank, between 0 and 1, about 0.8 for most roofs) and the installation date, then *Add installation*. Set the status to INACTIVE for a tank that is out of use (rainfall cannot be recorded for it).
3. **Rainfall** – pick the installation, the date and the rainfall in mm. The estimated collection is shown while you type. *Record rainfall* adds the water to the tank; whatever does not fit is saved as **overflow** and a message shows the split.
4. **Water Usage** – pick the installation, date, litres and purpose (choose one or type your own). The available water is shown; you cannot withdraw more than that.
5. **Storage** – shows capacity, current level, remaining capacity, a water-level gauge and the full history of changes for a tank. The gauge turns terracotta at 95 % or more: the next rain is likely to overflow.
6. **Reports** – choose a report, optionally enter a period (From/To, `yyyy-MM-dd`) and click *Show report*; *Clear dates* shows everything again. The line above the table gives totals.
7. **Dashboard** – the six totals (buildings, active installations, collected, stored, consumed, overflow), a gauge for every tank, and a chart of rainfall and collection by month: green bars are water that reached the tanks, terracotta is overflow, and the line is rainfall in mm (right-hand scale). Hover over a month for the exact figures.

Finding your way around
- Required fields are marked with a terracotta `*`.
- Click a table row to load it into the form above. If a table cell is too narrow for its text, hover over it to see all of it.
- In a small window the screen scrolls, so the form and at least a few table rows always stay visible.
- Messages, warnings and confirmation questions appear in small dialogs; read them before clicking.

Rules worth knowing
- Roof area, tank capacity and withdrawals must be greater than 0; rainfall may be 0.
- Dates must be written `yyyy-MM-dd`, must not be in the future, and must not be before the installation date.
- For each tank, enter records in date order (a new record cannot be older than the latest storage entry).
- Tank capacity cannot be reduced below the water currently stored.
- Deleting a building or installation also deletes its records permanently.
