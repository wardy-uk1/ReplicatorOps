# Replicator Ops

**[Download the latest APK](../../releases/latest)** · **[Try the Beta](../../releases?q=beta&expanded=true)**

> **Replicator Ops Beta** gets new features first. It installs as a separate app next to the normal one, and updates itself from inside the app with Starbase Uplink. Download the newest `ReplicatorOps-Beta-….apk` from the top of the Beta list.

An open-source, LCARS-styled Android app for controlling QIDI (and other Klipper/Moonraker) 3D printers. It's a clean-room alternative to QIDI Maker: it talks straight to the printer's **Moonraker** API over your LAN or Tailscale, with no account or cloud needed.

> The app includes CuraEngine and Cura's printer definitions by Ultimaker B.V., used under the GNU Affero General Public License v3.0 and LGPL-3.0; their source is linked above and the exact versions are pinned in `native/curaengine/build.sh`.

The Holo Viewer reads STEP and IGES with [occt-import-js](https://github.com/kovacsv/occt-import-js) 0.0.23 (Open CASCADE Technology compiled to WebAssembly), LGPL-2.1; its licences are in `app/src/main/assets/holo`.

Not affiliated with QIDI Tech, Ultimaker or Paramount. "LCARS" styling is an original fan interpretation.

## Screens

Design mockups with example data. See [all screens](docs/mockups/png), or open the HTML versions in [`docs/mockups`](docs/mockups).

| Status | Control | Replicator stores | Mission log |
|---|---|---|---|
| <img src="docs/mockups/png/status.png" width="190" alt="Status screen"> | <img src="docs/mockups/png/control.png" width="190" alt="Control screen"> | <img src="docs/mockups/png/replicator-stores.png" width="190" alt="Replicator stores screen"> | <img src="docs/mockups/png/mission-log.png" width="190" alt="Mission log screen"> |

| Files | File details | Status · 25th Century | Config · 25th Century |
|---|---|---|---|
| <img src="docs/mockups/png/files.png" width="190" alt="Files screen"> | <img src="docs/mockups/png/file-details.png" width="190" alt="File details"> | <img src="docs/mockups/png/status-25th-century.png" width="190" alt="Status screen in 25th Century style"> | <img src="docs/mockups/png/config-25th-century.png" width="190" alt="Config screen in 25th Century style"> |

## Features

- **Status:** LCARS line drawing of the Q2C with nozzle, bed and chamber temperatures beside it, fan speeds, current print (thumbnail, %, layer, time left), a 30-minute temperature graph, and a Camera button
- **Control:** pause/resume/cancel, heater targets and presets, fan, speed and flow, moving the axes, G-code console, emergency stop
- **Filament bay (QIDI Box):** four slots with colour, type and grams left, plus the Box temperature and humidity. **Edit slot** sets each slot's type and colour, or links it to a spool. Load, Unload, Eject and Read tag buttons
- **Replicator stores** (from Control): your spool list with search, add/edit/delete, colour, type, brand, weight, Box slot and "in use". Grams come off automatically when a print ends
- **Files:** thumbnail grid, details, start print, delete. **Load pattern** uploads sliced files (also via Share → Replicator Ops); **Retrieve pattern** saves a printer file to the phone
- **Slicer:** slice STL and 3MF files on the phone with CuraEngine (plates and settings from OrcaSlicer / QIDI Studio / Bambu Studio 3MFs, 3D viewscreen, seam, ironing, organic tree supports), then send to the printer. "Slice it here" from Load pattern
- **Mission log** (from Files): print history from Moonraker with Day/Week/Month/Year/All, success rate, print time, filament by type and recent prints
- **Config:** 24th/25th Century styles, chirps, address/API key, diagnostics, plus raw QIDI Box data
- **Red Alert:** a background link to the printer (Config > Red Alert). Notifies you when a print finishes, fails, is cancelled or pauses (for example filament runout), and keeps a live "Replicating 42% · 51m left" notification with Pause/Resume buttons. Starts again after a reboot or an update. For the most reliable alerts, set the app's battery use to Unrestricted (there's a button for it)
- **Target lock** (Status, during a print): cancels one object on a multi-part plate with Klipper's `EXCLUDE_OBJECT`. A top-down bed map shows each object's outline; tap one, or pick it from the list, then Fire. Needs "Label objects" on in the slicer and `[exclude_object]` in Klipper
- **Ship systems:** the printer's own settings: case light (`SET_PIN PIN=caselight`), spaghetti detection on/off and its sensitivity (`enable_noodle_detection`, `noodle_sensitivity_level`), and the pre-print foreign-object scan (`enable_pre_print_model_check`)
- **Home screen widget:** resizable LCARS widget with status, progress, time left and file name
- **Timelapse archive:** lists the videos in Moonraker's `timelapse` root (moonraker-timelapse). Watch, save, share or delete
- **Sensor sweep:** printer discovery by SSDP (`urn:qiditech-com:device:3dprinter:1`, as QIDI Maker uses) plus a scan of the local /24 for Moonraker on port 7125
- **Live camera:** MJPEG stream with full screen and pinch to zoom; snapshot polling as a fallback
- **Subroutines:** Klipper macros (from `gcode_macro` objects) with favourites, on Ship systems
- **First-layer watch:** a notification with a camera snapshot when layer 2 starts (part of Red Alert)
- **Replication queue:** queue files, then start the next one after clearing the plate (from the app or the Red Alert notification)
- **Bed mesh:** 3D view of Klipper's `bed_mesh` with variance and a calibrate button
- **Fleet registry:** several printers; tap the title bar to switch
- **Print costs:** per-print and total filament cost in the Mission log, from spool prices or a default price per kg
- **"Computer," voice commands:** combadge button in the title bar, Android speech recognition, spoken replies; launcher shortcuts for Status report, Computer and Pause
- **Holo Viewer:** look at STL, 3MF (with parts, colours and painting), OBJ (with its .mtl in a .zip), STEP, IGES and G-code / .gcode.3mf files in their colours, from the phone or the printer; hide parts, measure, send to the Slicer
- **Font:** [Antonio](https://fonts.google.com/specimen/Antonio) (SIL Open Font License, bundled in `res/font`, licence in `assets/licenses`)
- **Captain's Log:** a "what's new" panel shown once after each upgrade, and from Config. It reads [`app/src/main/assets/CHANGELOG.md`](app/src/main/assets/CHANGELOG.md), which is also used for the GitHub release notes
- **Starbase Uplink:** checks GitHub Releases when the app opens (alert chirp if a newer build exists) or on demand, then downloads it with a progress bar and opens Android's installer

### QIDI Box on the Q2C

Mapped from the Q2C's own config and Box firmware modules (`box_extras`, `box_stepper`):
- **Reads (checked live on a Q2C):** `box_extras.boxes[0]` → `aht20_temp`, `aht20_humidity`, `box_target_temp`, `box_inserted_N`, and `filament_info[N]` (`filament_type`, `filament_str`, `color_rgb_str`, `vendor_str`); `box_extras.loaded_slot`. Falls back to `save_variables` (`slotN`, `color_slotN`, `filament_slotN`). Dryer = `heater_generic heater_box1`. Filament ID `QFA00` = QIDI PLA Basic.
- **Part fan:** QIDI uses `fan_generic cooling_fan`, so the slider sends `SET_FAN_SPEED FAN=cooling_fan`.
- **Commands:** Load = `M109` to print temperature then `EXTRUDER_LOAD SLOT=slotN`; Unload = `M603 S<temp>` (the printer's own unload: clears the nozzle, spool stays in its slot); Eject = `M109` then `EXTRUDER_UNLOAD SLOT=slotN` (runs the filament out of the Box); Read tag = `SLOT_RFID_READ SLOT=slotN` (N = 0–3). Load, Eject, Read tag and Edit slot colour write-back are tested on a Q2C with a QIDI Box.
- **Edit slot:** the colour is written to the printer with `SAVE_VARIABLE VARIABLE=color_slotN VALUE="['RRGGBB']"`, which is where the Box firmware reads it. The type stays on the phone, because the printer stores QIDI filament codes and the code list isn't on the printer.
- Config → Diagnostics shows every Box field the printer reports.

## Build

1. Open the project in Android Studio (Ladybug or newer).
2. **Use JDK 17:** Settings → Build, Execution, Deployment → Build Tools → Gradle → Gradle JDK → `jbr-17`. Kotlin 2.0.21 can't build with Android Studio's bundled Java 25.
3. Let it sync (Gradle 8.11.1, AGP 8.7.3, Kotlin 2.0.21), then run on a phone with Android 8.0 or later.

From the command line: `JAVA_HOME=<path to JDK 17> ./gradlew assembleRelease` gives `app/build/outputs/apk/release/app-release.apk` (signed if the key is set up; see below). `assembleDebug` gives a debug build for development.

**Signing:** every build is signed with one fixed key so Starbase Uplink can install updates over the top. CI reads it from the `SIGNING_KEYSTORE_B64`, `SIGNING_STORE_PASSWORD`, `SIGNING_KEY_ALIAS` and `SIGNING_KEY_PASSWORD` secrets; local builds can use a git-ignored `keystore.properties` (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`). Without the key, CI still builds but won't publish a release.

**Automatic builds:** GitHub Actions runs the unit tests and builds the signed release APK on every push (download it from the run's *Artifacts*). A separate Screenshots workflow renders the main screens on nine screen sizes and publishes them to the `screenshots` branch.

**Releasing:** add a `## <version>` entry with `- ` bullets to [`CHANGELOG.md`](app/src/main/assets/CHANGELOG.md), raise `versionName`/`versionCode` in `app/build.gradle.kts`, and push to `main`. GitHub stamps the entry with the release date as a stardate (yyyyDD.MM), then builds, signs and publishes the release with that entry as its notes; the app shows the same entry as its Captain's Log after updating. A version with no log entry won't be released.

## Connecting

- At home: enter the printer's IP, e.g. `192.168.1.50`.
- Remotely: enter its Tailscale name, e.g. `qidi-q2.tail985254.ts.net`.
- With no port, the app uses port 80 (QIDI's nginx, which forwards to Moonraker). If that fails, try `:7125`.
- **Tailscale on the Q2C:** the stock `moonraker.conf` only trusts home-network ranges, so add `100.64.0.0/10` under `[authorization] trusted_clients` (then restart Moonraker), or use an API key.
- **IPv6:** type the address as is (`fd7a:115c:a1e0::4646:226a`) or with a port in brackets (`[fd7a:115c:a1e0::4646:226a]:7125`). Link-local `fe80::` addresses aren't supported. Tested over Tailscale IPv6 on a Q2C. The stock Q2C only listens on IPv4, so on the printer:
  1. In `moonraker.conf` under `[server]`, change `host: 0.0.0.0` to `host: all` (IPv4 + IPv6), and add `fd7a:115c:a1e0::/48` (Tailscale IPv6) and your home IPv6 range (e.g. `fd00::/8`) to `trusted_clients`. Restart Moonraker. Port 7125 then works over IPv6.
  2. Optional, for port 80 (no `:7125`): add `listen [::]:80;` next to `listen 80;` in `/etc/nginx/sites-enabled/fluidd`, then `sudo systemctl reload nginx`.
- If you get "Unauthorised", either add an API key (Fluidd → Settings → Authentication) or add your network to `[authorization] trusted_clients` in `moonraker.conf`. For Tailscale, that's `100.64.0.0/10`.

## Project layout

```
app/src/main/java/dev/vantara/replicatorops/
  data/          Moonraker client, printer state, prefs, file upload/download,
                 G-code outlines (Target lock), Sensor sweep, Starbase Uplink
  alert/         Red Alert background service, notifications, boot receiver
  widget/        Home screen widget
  ui/lcars/      LCARS styles, frame/elbows, buttons, chirps
  ui/screens/    Status, Control, Systems, Files, Timelapse, Config, dialogs
docs/qidi-maker-inspection.md   Notes from inspecting QIDI Maker 1.1.3
```

## On-phone slicer

The Slicer screen slices STL and 3MF files on the phone with [CuraEngine](https://github.com/Ultimaker/CuraEngine) (Ultimaker, AGPL-3.0) and sends the G-code to the printer. The `beta` branch builds **Replicator Ops Beta**, a separate app for trying new features first.

- `native/curaengine/build.sh` builds CuraEngine without Conan, for Android (arm64, packaged as `libcuraengine.so`) and for the CI machine.
- `native/curaengine/tools/compile_defs.py` turns Cura's setting definitions into the app's settings table; the app evaluates Cura's setting formulas itself (`CuraSettings.kt`). CI checks the results match Cura's formulas run in Python (`resolve.py`) and slices test models with the app's settings.

## Ideas for later

Slicing station (OrcaSlicer on a home server), quick settings tile, Wear OS.

## License

Replicator Ops is free software under the [GNU General Public License v3.0](LICENSE). You can use, study, change and share it; anything you distribute that is based on it must also be released under GPL-3.0 with its source code.

The app includes CuraEngine and Cura's printer definitions by Ultimaker B.V., used under the GNU Affero General Public License v3.0 and LGPL-3.0; their source is linked above and the exact versions are pinned in `native/curaengine/build.sh`.

The Holo Viewer reads STEP and IGES with [occt-import-js](https://github.com/kovacsv/occt-import-js) 0.0.23 (Open CASCADE Technology compiled to WebAssembly), LGPL-2.1; its licences are in `app/src/main/assets/holo`.

Not affiliated with QIDI Tech, Ultimaker or Paramount.
