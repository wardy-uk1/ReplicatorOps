# Printer maintenance — V3 Beta

## Current implementation

The maintenance feature is being developed on `feature/v3-maintenance` and reviewed through PR #1 into `beta`. Stable `main` is not changed.

- `data/maintenance/MaintenanceModels.kt`: serializable task, service record, per-printer state and due-state calculations.
- `data/maintenance/MaintenanceRepository.kt`: persists by fleet profile ID, reconciles Moonraker history idempotently and stores the active print segment.
- `ui/screens/MaintenanceScreen.kt`: LCARS checklist, editable interval/warning values, completion confirmation, notes and service history.
- `alert/MaintenanceNotifications.kt`: one Android reminder when a task enters a new due state.
- `alert/RedAlertService.kt`: keeps the hour meter and reminders updated while the existing background printer watcher is running.
- `ui/AppViewModel.kt` and `MainActivity.kt`: expose maintenance state and navigation.

## Print-time policy

The meter uses Moonraker job `print_duration` from terminal history records and the current printer's live `printDuration`. Paused time is not added because Klipper reports actual print duration separately from total elapsed duration.

History reconciliation replaces the durable total rather than incrementing it, and deduplicates records by filename, start time and print duration. This avoids double-counting when the same history is fetched repeatedly.

The app's active segment is stored separately from the durable history total. On completion, cancellation or error, the service attempts a fresh history sync before clearing the live segment.

## Default intervals

These are editable starting suggestions, not official QIDI service intervals:

| Task | Interval |
| --- | ---: |
| Clean build plate | 10 print hours |
| Inspect nozzle | 25 print hours |
| Inspect belts and tension | 100 print hours |
| Inspect hotend and extruder | 150 print hours |
| Check Z-axis and lubrication | 200 print hours |
| Inspect fans and air paths | 250 print hours |
| General printer inspection | 500 print hours |

Follow the manufacturer's model-specific instructions for procedures and lubrication.

## Notifications

The app posts reminders when a task changes between OK, due soon, due and overdue. Android 13+ notification permission is respected. When Red Alert is enabled, its foreground service also keeps the meter and reminder state updated while the app is not open. If Red Alert is disabled, reminders are refreshed while the app is open.

## Still required before V3 beta release

- Run Android unit tests and build the Beta release APK in GitHub Actions.
- Validate print-hour accounting against a live QIDI Q2C, including reconnects, app/service restarts, paused/cancelled/failed jobs and fleet switching.
- Verify notification permission and channel behavior on target Android versions.
- Add setup-package export/import with compatibility preview and sensitive-setting exclusions.
- Investigate safe printer-side display options. Do not replace QIDI's native LVGL interface or alter stock firmware.
- Review and test before merging the draft PR into `beta`.

No maintenance macro is executed automatically.
