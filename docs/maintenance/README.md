# Vanta3D Maintenance for Replicator Ops

Status: design baseline
Target branch: `feature/vanta3d-maintenance`
Base: `main`

## Goal

Add printer-hour-based maintenance tracking to Replicator Ops, reusing its existing Moonraker connection, fleet registry, LCARS UI, and notification infrastructure. The first supported printer is the QIDI Q2C; the design should be extensible to other Klipper/Moonraker printers.

This is an additive feature. Do not change the existing main branch or replace existing Red Alert, Mission Log, or printer-control behaviour.

## Product requirements

- Track accumulated print time independently for each saved printer.
- Persist totals and maintenance records across app restarts, Android reboots, and printer restarts.
- Track live print time as well as completed, cancelled, and failed jobs; avoid double-counting when switching between live state and Moonraker history.
- Allow each maintenance task to have an enabled/disabled state, interval in print-hours, optional warning threshold, instructions, and last-completed record.
- Notify when tasks are approaching due, due, and overdue using the existing notification channel/service where practical.
- Provide an LCARS Maintenance screen with due/overdue tasks, a task checklist, completion confirmation, notes, and service history.
- Support multiple printers without sharing their counters or completion history.
- Make all intervals editable. Initial intervals are defaults, not asserted manufacturer service intervals.
- Never automatically run potentially hazardous maintenance or printer macros. Maintenance completion is a user-confirmed action.

## Existing app integration points

- `data/MoonrakerClient.kt`: existing JSON-RPC/WebSocket client and live printer state.
- `data/PrinterState.kt`: live print state and `HistoryJob` model.
- `data/Prefs.kt`: fleet profiles and active-printer identity.
- `alert/RedAlertService.kt` and related alert classes: existing background printer monitoring and notifications.
- `ui/AppViewModel.kt`: screen state, fleet state, and app-level flows.
- `MainActivity.kt`, `ui/Screen`, and `SIDEBAR_SCREENS`: LCARS navigation.
- Existing Mission Log: Moonraker print-history retrieval and aggregation should be reused where possible rather than creating a second history pipeline.

Before implementation, trace the exact Mission Log history query and Red Alert service lifecycle so the maintenance counter remains reliable when the app is backgrounded.

## Proposed module boundaries

- `data/maintenance/MaintenanceModels.kt`: serializable task definitions, per-printer counters, completion records, and due-state calculation.
- `data/maintenance/MaintenanceRepository.kt`: durable local persistence and migration/version handling.
- `data/maintenance/PrintTimeTracker.kt`: idempotent reconciliation of live print time and Moonraker job history.
- `alert/MaintenanceNotifications.kt` (or an extension of the existing notification layer): due-soon/due/overdue notifications without duplicating Red Alert monitoring.
- `ui/screens/MaintenanceScreen.kt`: LCARS dashboard, checklist, task detail, and service log.
- App configuration import/export: a versioned, validated setup bundle with safe defaults.

Names are provisional and should follow the repository's conventions after implementation review.

## Print-hour accounting rules

1. Use printer identity (fleet profile ID) as the local key, not just the host name.
2. Treat Moonraker history as the durable source for completed jobs where its job identifiers/timestamps are available.
3. Reconcile active-print elapsed time separately and checkpoint it so process death does not erase already elapsed hours.
4. Deduplicate history records and reconcile the active job when it transitions to a terminal state.
5. Handle reconnects, printer reboots, app force-stop, paused prints, cancelled jobs, and a switch between printers.
6. Never add a job's completed duration if that same duration has already been checkpointed as live time.
7. If the app cannot establish a trustworthy counter after a long offline gap, show the counter as uncertain and provide a correction/reconciliation path rather than silently inventing time.

Paused time policy must be explicit in the UI. Recommended default: count actual Klipper print duration, not time spent paused or waiting.

## Initial editable maintenance templates

These are conservative starter suggestions for the user to review and customise. They are not official QIDI intervals and should be labelled as configurable guidance.

| Task | Suggested interval |
|---|---:|
| Clean build plate | 10 print hours |
| Inspect nozzle | 25 print hours |
| Inspect belts and tension | 100 print hours |
| Inspect hotend and extruder | 150 print hours |
| Check Z-axis and lubricate rails as specified by the printer maker | 200 print hours |
| Inspect fans and air paths | 250 print hours |
| General inspection | 500 print hours |

Do not prescribe lubrication products or procedures in the generic template; link to model-specific manufacturer instructions where available.

## On-printer display strategy

Replicator Ops is an Android app. The QIDI Q2C's built-in display runs QIDI's own interface, so an Android Compose screen cannot simply be installed on that display.

First deliver the maintenance screen in Replicator Ops. Separately investigate safe, supported options for a printer-side display, such as a Fluidd/Moonraker panel or a browser-accessible local dashboard. Do not overwrite QIDI firmware, LVGL assets, or system UI as part of the initial feature.

## Shareable setup package

Proposed extension: `.v3dsetup` (a ZIP container with a manifest and JSON payloads).

Initial package should contain only portable, non-secret settings:
- schema and package version;
- supported printer model/family and compatibility notes;
- maintenance task templates and intervals;
- optional, explicitly selected dashboard preferences;
- optional macro definitions only after a separate safety review.

Never export by default:
- printer hostnames/IP addresses, API keys, Wi-Fi credentials, or Tailscale credentials;
- printer.cfg, calibration values, mesh data, offsets, or other machine-specific tuning;
- private print history or maintenance notes.

Import must validate schema/version, show a preview, require confirmation, preserve local settings, and support rollback. Unknown fields should be safely ignored only where schema rules permit.

## Delivery sequence

1. **Audit and design:** trace Mission Log, Red Alert, fleet switching, persistence patterns, navigation, and test conventions.
2. **Core data and accounting:** models, repository, idempotent print-hour tracker, unit tests.
3. **Maintenance UI:** due states, editable intervals, completion checklist, notes, and per-printer history.
4. **Notifications:** due-soon/due/overdue alerts integrated with existing Android notification behaviour.
5. **Setup bundles:** versioned export/import with validation, preview, and security tests.
6. **Printer-side view:** investigate Fluidd/local dashboard integration without modifying stock QIDI firmware.
7. **Release:** compatibility documentation, migration notes, tests, and staged beta rollout.

## Acceptance criteria

- A print contributes its actual print duration once, including across reconnects and app restarts.
- Two printers maintain independent counters and maintenance records.
- Completing one task resets only that task's interval.
- Due notifications do not repeatedly spam the user.
- A setup package cannot overwrite secrets or machine-specific calibration.
- Importing an incompatible or malformed package fails safely without changing current settings.
- Existing Replicator Ops features and tests continue to work.
