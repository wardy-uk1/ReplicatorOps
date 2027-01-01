# Replicator Ops – Captain's Log

Each entry is shown once in the app after updating, and becomes the GitHub release notes.
Add a new entry as `## <version>` followed by `- ` bullet lines. The stardate (release date, yyyyDD.MM)
is stamped automatically when GitHub publishes the release.

## 2.2.0-beta.38 · Stardate 202701.01
- Holo Viewer and Slicer: long file names on the loading screen now wrap inside the view instead of running off both sides

## 2.2.0-beta.37 · Stardate 202701.01
- The app now says "device" instead of "phone" everywhere (Slicer, Config, Filaments, Red Alert), as it also runs on tablets

## 2.2.0-beta.36
- Holo Viewer: the "Phone" button is now called "Device", since it opens files from whatever device you're using

## 2.2.0-beta.35 · Stardate 202631.12
- Timelapse: videos now play with proper controls (play/pause, seek bar and a full-screen button). If a video can't be played, it says why instead of staying blank

## 2.2.0-beta.34 · Stardate 202630.12
- Removed the Display Matrix tab (LCARS wallpapers). The app no longer asks to set wallpapers

## 2.2.0-beta.33
- The part fan is now called the Cooling fan (Status, Control and the Slicer), so it's clearer which fan it is: it cools the plastic as it's printed

## 2.2.0-beta.32 · Stardate 202630.12
- Status: the fan row now shows the Hotend fan (and the board fan, if the printer has one). The second "Part" fan, which was a duplicate that always read 0%, is gone. Fans that don't fit in one row go onto a second row instead of being left out

## 2.2.0-beta.31 · Stardate 202630.12
- Filament swaps: during a print with several filaments, Status shows when the printer is changing filament, from which slot to which ("Slot 1 PLA White → Slot 3 PLA Red", with colour dots), and the step it's on: Cut, Unload, Load, Purge
- Shows which swap it is ("swap 12 of 48"), and between swaps how many are done and the layer of the next one
- The print notification and the home screen widget say what the swap is doing too
- Works with files from QIDI Studio and from the app's own slicer (the app reads the file once when the print starts)

## 2.2.0-beta.30 · Stardate 202624.12
- Control: Klipper restart and Firmware restart buttons, above Emergency stop (they're still in Config too). During a print they ask first

## 2.2.0-beta.29 · Stardate 202623.12
- Speed modes: Quiet (50%), Normal (100%), Fast (124%) and Speedy (166%) buttons on Status (during a print) and Control. The printer's current mode is lit, also when you change it on the printer's screen
- Time left and the new finish time ("Finishes 21:40") change as soon as you switch mode
- The print notification shows the mode and has Slower and Faster buttons
- Voice: "Computer, quiet mode", "fast mode", "speedy mode" or "normal mode"

## 2.2.0-beta.28 · Stardate 202623.12
- Camera: sharper picture when you zoom in. The image is now enlarged smoothly instead of going blocky, JPEG blocks and speckle are smoothed away while edges stay crisp, and fine detail is lightly sharpened (Android 13 and newer)

## 2.2.0-beta.27 · Stardate 202623.12
- New Holo Viewer tab: look at STL, 3MF, OBJ, STEP, IGES and G-code / .gcode.3mf files in 3D, in their colours (3MF parts, filaments and painting, OBJ materials or vertex colours, CAD part colours, sliced files by filament)
- Open from the phone or from the printer (also "Holo view" on a file in Files)
- Drag to turn, two fingers to move and zoom, double-tap to reset; sliced files have a layer slider
- Shows the size (W × D × H) and triangles; tap a part or filament to hide it; Send to Slicer
- OBJ colours: put the .obj and its .mtl in a .zip to keep the materials' colours

## 2.2.0-beta.26 · Stardate 202623.12
- Slicer: the 3D preview now shows each part and painted colour in its filament's colour (and the picture sent to the printer matches)
- Painted colours on thin walls now stop under half-way through the wall, so they don't show through on the other side

## 2.2.0-beta.25 · Stardate 202619.12
- Slicer: parts inside one object can each have their own filament. Tap an object for its parts list, or tap a part in the 3D view to find it in the list
- Slicer: colours painted on a model in Bambu Studio, OrcaSlicer, QIDI Studio or PrusaSlicer now print in their colours. Each painted colour shows in the parts list, where you can send it to a different filament or Box slot
- Multi-colour prints no longer make an extra filament change on the first layer just for the skirt

## 2.2.0-beta.24 · Stardate 202612.12
- Releases now include nozzle_clear.cfg, the printer macro that Conduit flush needs, next to the APK

## 2.2.0-beta.23 · Stardate 202612.12
- New Conduit flush on the Control screen: pushes filament through the nozzle to make sure it's clear. Choose Set amount (50–300 mm), Until stop (with a big Stop flush button) or Pulse (push 15 mm, pull back 5 mm)
- The head parks over the middle of the bed first, and the temperature follows the material in the active Box slot, or pick one yourself
- Needs nozzle_clear.cfg on the printer (in docs/klipper in the repo); it shows live progress while it runs

## 2.2.0-beta.22 · Stardate 202607.12
- Filament check (when you start a print): new Sync Box button, so filament 1 comes from slot 1, filament 2 from slot 2 and so on, like QIDI Studio

## 2.2.0-beta.21 · Stardate 202607.12
- Slicer: Sync Box, as in QIDI Studio: the QIDI Box slots become the model's filaments (1A is filament 1, 1B is 2 …) with their type and colour, each filament is fed from its own slot, and the temperatures follow the filament type (e.g. PETG temperatures if 1A is PETG)
- Sync Box also runs by itself when you load a model

## 2.2.0-beta.20 · Stardate 202607.12
- Fixed: a file sent again under the same name kept showing its old picture (the app reused the saved copy). Files now always show the newest picture

## 2.2.0-beta.19 · Stardate 202607.12
- Pictures of phone-sliced files no longer sit in a black square: the background is now see-through, like QIDI Studio's, on the printer's screen and in Files

## 2.2.0-beta.18 · Stardate 202607.12
- Slicer: Auto orient: tap an object, then Auto orient to turn it to the best way up for printing, balancing less support, a good flat base on the bed and less height (a standing lid gets laid flat)
- Slicer: Lay on face: tap Lay on face, then tap the face of the model in the 3D view that should sit on the bed

## 2.2.0-beta.17 · Stardate 202606.12
- Removed the custom filament colour option and the spool-colour preview from the Slicer. The 3D preview is back to a single colour, and filaments come from the Box slots as before

## 2.2.0-beta.16 · Stardate 202606.12
- Fixed: "time left" could be double the real time early in a print. It came from how far through the file the printer was, and the first layers take much longer per line than later ones. Time left now starts from the slicer's estimate and leans on the printer's actual pace as the print goes on (Status, notification, widget and voice)
- Phone-sliced files now tell the printer their progress by time (M73 at every layer), so the percentage and time left run evenly
- Phone-sliced multi-colour prints now include the Box's filament changes in the time estimate (about 2 minutes each, as QIDI Studio counts them)

## 2.2.0-beta.15 · Stardate 202630.11
- PADD mode: removed the home-screen launcher option. PADD mode now keeps the screen on and pins the app (hold Back + Overview to unpin)

## 2.2.0-beta.14 · Stardate 202630.11
- PADD mode: the app now checks its home-screen entry every time it opens and switches it back on if Android has turned it off
- PADD mode: new readouts (Home entry, Home apps found) to help track down home-screen problems

## 2.2.0-beta.13
- New Display Matrix screen in the menu: LCARS wallpaper and lock screen art, drawn to fit your exact screen (phones, tablets either way up, and foldables)
- Pick 24th or 25th Century, and switch the number grids, temperature readouts and your printer's name on or off. Previews update as you go
- Set home, Set lock, Set both, or Save to gallery (Pictures › Replicator Ops). On Xiaomi phones, if the lock screen doesn't change, save to the gallery and set it from there

## 2.2.0-beta.12 · Stardate 202630.11
- Fixed: switching PADD mode on pinned the app straight away, which stopped "Set as home screen" from opening. It now pins only once Replicator Ops is the home screen

## 2.2.0-beta.11 · Stardate 202630.11
- New PADD mode (Config): turns a spare tablet into a dedicated Replicator console. Replicator Ops becomes the home screen so it opens when the tablet boots, the screen stays on, and the app pins itself (hold Back + Overview to unpin)
- Starbase Uplink unpins the app before installing an update, then it pins itself again when it restarts

## 2.2.0-beta.10 · Stardate 202630.11
- Slicer: the 3D preview now shows each filament in the colour of the Box slot you pick (or your custom colour), and the picture sent to the printer matches
- Slicer: custom filament: tap + next to the Box slots to pick a colour (swatches or a #hex code) and type for a spool you haven't loaded yet. Slice and upload now; the printer's Match filament screen pairs it with the spool when you start the print

## 2.2.0-beta.9 · Stardate 202630.11
- Fill plate: bigger − and + in the middle of their buttons, and "Make" is now "Replicate ×N"
- Filaments & Box slots: the Box slots now sit under the filament's name, so nothing overlaps on narrower phones

## 2.2.0-beta.8 · Stardate 202630.11
- Slicer: new Resize panel for the selected object: type a percentage, drag a slider (10–400%), or type exact width, depth and height in mm
- Resize keeps the shape by default; unlock it to stretch just one axis (taller, wider or deeper). Reset puts it back, and "Same size for all" copies the size to every object
- Slicer: Fill plate: fill the bed with as many copies of the selected object as fit, or pick how many you want (it tells you if they won't all fit)
- The object's printed size in mm now shows under its name

## 2.2.0-beta.7 · Stardate 202624.11
- Fixed: the app closed as soon as you opened the Slicer (the calibration line under it had a bad number format)
- Fixed: an object with a "%" in its name could close the app when selected on the Arrange panel

## 2.2.0-beta.6
- If the app ever closes unexpectedly, it now shows a malfunction report the next time you open it, with a Share button so the problem can be fixed

## 2.2.0-beta.5 · Stardate 202624.11
- Prints sliced on the phone now end the way QIDI Studio's do (print-end status and PRINT_END), so the printer's screen says the print finished instead of "print cancelled"
- At the end of a multi-colour print, the filament in use is the one unloaded

## 2.2.0-beta.4 · Stardate 202624.11
- Files sliced on the phone are now sent as a QIDI ".gcode.3mf", the way QIDI Studio sends them, so the printer's own screen shows the picture, print time and weight
- The printer's "Match filament" screen now sees each filament's type and colour and matches it to the Box, instead of saying "external filament"
- When you pick a Box slot on the Slicer screen, the file carries that slot's filament so the printer matches the same slot
- The live print view can read ".gcode.3mf" print files

## 2.2.0-beta.3 · Stardate 202624.11
- The standing-by notification now says "Monitoring subspace link to" your printer

## 2.2.0-beta.2
- The ongoing notification now reads "Replicator standing by" instead of mentioning Red Alert when the printer is idle

## 2.2.0-beta.1 · Stardate 202624.11
- Fixed: the app closed straight after opening (or updating) while the printer was printing

## 2.1.1 · Stardate 202624.11
- Fixed: the app closed straight after opening (or updating) while the printer was printing

## 2.1.0 · Stardate 202624.11
- Alert conditions: the whole app turns yellow or red, with a banner saying why and an Acknowledge button. Yellow: you paused, a heater is slow, the Box is damp. Red: the print failed or paused itself, or the printer reported an error. Double red: Klipper shut down (e.g. a heater fault) or the printer was lost mid-print. The app flashes and sounds a klaxon, which can sound through Do Not Disturb (Config → Red Alert)
- Failure spotter: checks the camera during prints, on the phone, and raises Red Alert with the photo and a Pause button if it looks like spaghetti or a loose part
- Ship's computer on the Slicer: checks each model and suggests how to print it stronger or more detailed (turn it, supports, brim, thicker walls, finer layers, smoothing)
- Arrange on the bed: move, turn, scale, copy and auto-arrange models
- Multi-colour slicing with the QIDI Box, matched to your Box slots, using QIDI's own filament change routine
- Slicer presets, calibration prints (flow, pressure advance, retraction), seam, ironing, fuzzy skin, adaptive layers and thicker thin parts
- Layer preview after slicing, and a live print view on Status that fills in as the printer goes
- Computer voice: choose the voice, pitch, pace and chirp for spoken replies
- Choose the notification symbol (Replicator, Engineering, LCARS or Isolinear)
- Thermal log keeps an hour and scrolls; bed mesh profiles; tap the print picture to enlarge it
- No more "Couldn't list files" message after sending a print; the screen stays on while the camera is showing

## 2.1.0-beta.9 · Stardate 202624.11
- Computer voice (Config): choose which of your phone's voices speaks the computer's replies, set a lower "computer" pitch and a measured pace, and a short chirp before each reply. Tap a voice to hear it
- Failure spotter: while Red Alert is on, the camera is checked every 20 seconds during a print, on the phone. If the picture suddenly looks like spaghetti or a part come loose, you get a Red Alert with the photo and a Pause button. Choose Low, Medium or High sensitivity in Config → Red Alert

## 2.1.0-beta.8 · Stardate 202624.11
- Alert conditions: the whole app turns yellow or red, with a banner saying why and an Acknowledge button
  - Yellow alert: you paused the print, a heater is struggling to reach temperature, or the QIDI Box is damp
  - Red alert: the print failed or paused itself (e.g. filament runout), or the printer reported an error
  - Double red alert: Klipper shut down (e.g. a heater fault or thermal runaway) or the printer was lost mid-print. The app flashes and sounds a klaxon, which can sound through Do Not Disturb on the alarm volume (Config → Red Alert, with a Test button)
- Calibration prints in the Slicer: flow, pressure advance and retraction tests for the filament in your settings. Print one, tap the best result, and it goes into the settings (save a preset to keep it per filament)
- Live print view and layer preview no longer count the purge lines as a layer

## 2.1.0-beta.7 · Stardate 202624.11
- Layer preview: after slicing, tap Layers to step through the print layer by layer, coloured by type (walls, infill, support…) or by filament, before you send it
- Live print view on Status: the layer being printed, seen from above, fills in as the printer goes, with the nozzle marked. Tap it to look through every layer; "Now" jumps back to the current one. Works for files from any slicer

## 2.1.0-beta.6 · Stardate 202624.11
- Arrange on the bed: a top-down view of the Q2C's bed in the Slicer. Tap an object to pick it, drag to move it, turn it (15° or 90° steps), scale it, copy it or remove it. Arrange all packs everything neatly; Centre moves the group to the middle. Anything off the bed shows in red
- Multi-colour slicing with the QIDI Box: objects and parts keep their filament from the 3MF (Orca, QIDI Studio, Bambu Studio and PrusaSlicer), or pick a filament for any object. Each filament is matched to the Box slot with the closest type and colour, and you can tap to change it. Filament changes cut, flush and load just like QIDI Studio's prints
- Presets: save the settings you like ("PETG strong", "PLA quick") and use them in one tap. A dot marks presets for the filament in the chosen Box slot
- 3MF modifier and negative parts are no longer printed as solid objects
- Models made for other printers' beds are centred on the Q2C, or arranged if they don't fit

## 2.1.0-beta.5 · Stardate 202624.11
- Choose the symbol shown in notifications: Replicator, Engineering gear, LCARS elbow or Isolinear chip (Config → LCARS System). Notifications already showing switch straight away

## 2.1.0-beta.4 · Stardate 202624.11
- Status: tap the print's picture to see it large, then pinch to zoom
- Thermal log keeps an hour. Drag sideways to scroll back through it, pick 5, 15, 30 or 60 minutes to see more at once, and double-tap to jump back to now. Times are marked along the bottom
- Bed mesh profiles: see every mesh saved on the printer and tap one to view its map. Load it, remove it, save the mesh in use under a name, or measure a new named profile (e.g. one per bed temperature or plate)

## 2.1.0-beta.3 · Stardate 202624.11
- No more "Couldn't list files: timed out" after sending a print. The printer is slow to answer while it reads a file that has just arrived, so the app now waits, tries again and refreshes quietly. Only the Refresh button reports a real failure
- Less work for the printer: the app only asks it to re-read a file once, for a file it has just sent, instead of for every file without a preview

## 2.1.0-beta.2 · Stardate 202624.11
- Load pattern: the file name stays on one line. Long names shrink to fit instead of leaving a letter or two on a second line

## 2.1.0-beta.1 · Stardate 202624.11
- Ship's computer on the Slicer: it checks each model on the phone (no internet) and suggests how to print it stronger or with more detail. Each suggestion says why, with Apply and Dismiss buttons
- Tell it what the print is for (Display, Everyday or Strong) and it tailors the suggestions
- It spots overhangs, thin walls, a small footprint on the bed, flat tops and coarse curves. It can turn the model a better way up and smooth coarse curves, and both changes show in the viewscreen
- New settings: thicken thin parts (holes stay the same size), adaptive layers and fuzzy skin

## 2.0.1 · Stardate 202623.11
- The screen stays on while the camera is showing, in the Visual Sensors window and full screen
- Patterns sliced on the phone keep their preview picture, print time and filament in Files. If the printer hasn't read them from the file, the app asks it to look again, and otherwise uses the details it saved when it sliced the file

## 2.0.0 · Stardate 202623.11
- New Slicer tab: slice STL and 3MF files (MakerWorld, Printables…) right on the phone, offline, with CuraEngine, the engine inside Ultimaker Cura. Then send them straight to the printer
- 3MF projects keep their plates, objects and settings from OrcaSlicer, QIDI Studio or Bambu Studio: layer height, walls, infill, supports, temperatures, speeds, seam and ironing
- Adjust filament, temperatures, layer height, walls, infill pattern, seam, ironing, supports (normal or organic tree) and brim before slicing, with a 3D viewscreen you can turn and zoom
- Sliced files use QIDI's own Q2C start and end routine, and show print time, filament, a preview and the current layer on the printer's screen
- "Pattern requires slicing" now offers Slice it here
- Files uploaded from the app show their size and details straight away
- Needs a 64-bit phone for slicing (nearly every phone from the last few years)

## 1.1.0-beta.8 · Stardate 202623.11
- New slicing engine: CuraEngine (the engine inside Ultimaker Cura) now runs natively on the phone in place of Kiri:Moto. It's much faster (seconds rather than minutes) and doesn't run short of memory on big models
- New settings: seam position, ironing for smooth tops, organic tree supports, and Cura's infill patterns including lightning
- Every Cura setting is worked out the same way Cura does it, starting from your choices and QIDI's Q2C start and end G-code
- Files from the phone show print time, filament and a preview on the printer's screen and in Files, and the printer tracks the current layer

## 1.1.0-beta.7 · Stardate 202623.11
- Found the real cause of the slicer sticking at about 71%: one of Kiri:Moto's helper workers could hit an error (usually memory, on big models) and never answer, so the slice waited forever. That step now carries on by itself when it happens
- Phones use fewer helper workers, which uses less memory
- If the slicer ever stops responding for a minute, it automatically tries again in a low-memory mode. If that still fails you get a clear message instead of an endless progress bar

## 1.1.0-beta.6 · Stardate 202623.11
- Slicer no longer stalls at about 71% when you change settings and slice again: every slice now starts on a fresh slicing engine
- Cancel stops the slicer straight away
- Patterns sliced on the phone show their size, estimated time, filament and preview picture in Files as soon as they're sent, and the app keeps checking until the printer has read the file itself

## 1.1.0-beta.5 · Stardate 202623.11
- Viewscreen fixed: the 3D preview is now drawn by the app itself, so the model and the Q2C bed show on every phone (it was blank on some). Drag to turn and tilt, pinch to zoom, double-tap to centre
- The flashing "Awaiting pattern" / "Loading pattern" status is now part of the app, in the LCARS font
- Thumbnails for the printer's screen are drawn the same way, so they always show the model

## 1.1.0-beta.4 · Stardate 202623.11
- Viewscreen: "Awaiting pattern" now sits in the middle of the 3D preview and flashes like a starship display, in the LCARS font. "Loading pattern" flashes faster in blue
- Clear empties the viewscreen and shows "Awaiting pattern" again

## 1.1.0-beta.3 · Stardate 202623.11
- Slicer layout tidied: the 3D preview stays pinned at the top (on the left in landscape) while the settings scroll underneath
- Settings are grouped into fold-away sections, each with a one-line summary: Filament, Quality, Strength, Support & adhesion and Speed
- Smaller round − / + buttons, and the Slice / Send to printer bar stays at the bottom of the screen
- The preview always frames the model: centred and fitted when it loads, when you change plate and when the screen size changes. Double-tap to frame it again after zooming
- New settings: part fan, first layer height, infill and first-layer speeds, support overhang angle, 0.08 mm layers

## 1.1.0-beta.2 · Stardate 202623.11
- Slicer: shows the estimated print time and filament length after slicing

## 1.1.0-beta.1 · Stardate 202623.11
- Replicator Ops Beta: a separate app that installs next to the normal one
- New Slicer tab: slice STL and 3MF files (MakerWorld, Printables…) right on the phone, offline, with the Kiri:Moto engine
- 3MF projects keep their plates, objects and settings (layer height, walls, infill, supports, temperatures, speeds) from OrcaSlicer, QIDI Studio or Bambu Studio
- Tweak filament, temperatures, layer height, walls, infill, supports and brim before slicing; 3D preview you can turn and zoom
- Sliced files use QIDI's own Q2C start and end routine, include a thumbnail for the printer screen, and go straight to the printer with Send to printer
- "Pattern requires slicing" now offers Slice it here
- Starbase Uplink in the Beta follows beta releases

## 1.0.3 · Stardate 202623.11
- Filament check: pick from your spools. Tap Spools next to any filament to choose from Replicator stores, with grams left. Spools linked to a Box slot can be picked
- Filament check: use any filament you like. A different type or colour from the file is now just a note, not a warning. Only an empty slot stops you
- Each slot shows how many grams its spool has left, and single-filament prints warn if the spool may run out

## 1.0.2 · Stardate 202623.11
- Filament check before printing: tapping Replicate shows the filaments the file needs and lets you choose which QIDI Box slot feeds each one, like QIDI Studio. Empty or mismatched slots are flagged, so prints no longer stop with "Please load the filament to 1D first"
- The app suggests a slot for you: it keeps the printer's last choice if that slot is loaded with the right type, otherwise picks the closest colour of the same type
- Prints started from the replication queue choose their slots the same way

## 1.0.1 · Stardate 202623.11
- Printer messages: when the printer shows a pop-up (like "Please load the filament to 1D first"), the app shows it as a Red Alert in plain words ("Box 1 slot 4"), and Red Alert sends it to your phone
- Control: Bed ▲10 ▲1 ▼1 ▼10 buttons, like the printer's own screen
- Control: air system fans (auxiliary, chamber, exhaust) each get a slider
- "Motors off" is now called Unlock steppers, as on the printer

## 1.0.0 · Stardate 202623.11
- Replicator Ops 1.0: the first full release
- Now built as a proper release version instead of a test (debug) build: smaller, faster and less likely to be flagged by Play Protect. Your settings, spools and printers carry over
- In this release: live Status with camera, Control and QIDI Box, Ship systems with bed mesh and macros, Files with load/retrieve and the replication queue, Timelapse archive, Commands, Red Alert notifications with first-layer watch, Target lock, home screen widget, fleet registry, print costs, Sensor sweep and "Computer," voice commands
- Works on phones, foldables, tablets and Chromebooks, in portrait and landscape

## 0.8.4 · Stardate 202623.11
- Commands tab: the Speak and Type buttons now fit on small phones

## 0.8.3 · Stardate 202623.11
- New Commands tab: every "Computer," command with what to say. Tap one to run it (with a spoken reply); Abort asks first
- Speak a command or Type a command buttons at the top
- Your printer's macros (Subroutines) are listed there too, with favourites

## 0.8.2 · Stardate 202623.11
- Checked on nine screen sizes, from a 320 dp phone to a 10" tablet, foldable and Chromebook window
- Small phones now show two columns of files and timelapses
- The bed mesh map stays a sensible size on tablets and in landscape

## 0.8.1 · Stardate 202623.11
- "Computer," typed commands: on devices without a microphone or speech service (some Chromebooks and tablets), tapping the combadge opens a command box instead, with quick buttons for common commands. Long-press the combadge to type on any device

## 0.8.0 · Stardate 202623.11
- Fits every screen: the whole interface (LCARS frame, text and buttons) now scales to the screen. Small phones shrink slightly, tablets get a bigger frame and larger text, and turning a phone sideways keeps the same size
- Foldables, split screen and Chromebook/desktop windows: the app resizes live without restarting, so the camera and connections keep running when you fold, unfold or resize
- Can be installed on Chromebooks and tablets without a microphone or touchscreen

## 0.7.1 · Stardate 202623.11
- Landscape: the menu now scrolls (and its buttons shrink a little) when it doesn't fit, so every item can be reached
- The title is no longer cut off at the top with the new font
- Files and Timelapse show more columns when there's room (landscape and tablets)
- Long pop-ups (file details, timelapse player, Captain's Log and others) now scroll instead of running off the screen

## 0.7.0 · Stardate 202623.11
- Replication queue: Add to queue from any pattern's details, then reorder or remove in Files > Queue. When a print finishes, Red Alert says "clear the build plate" with a Next button, or tap Engage next on the Status screen
- Bed mesh: a 3D map of your bed's levelling on Ship systems (drag to turn and tilt), with variance and a Calibrate button
- Fleet registry: save several printers in Config, then tap the title bar on any screen to switch. Sensor sweep's Lock on adds the printer to the fleet
- Print costs: filament cost per print, in total and per print in the Mission log. Uses each spool's price (new Price field in Replicator stores) or a price per kg you set
- "Computer," voice commands: tap the combadge in the title bar and say "status report", "time remaining", "temperatures", "pause", "resume", "lights on" and more. Replies are spoken
- Launcher shortcuts (long-press the app icon): Status report, Computer and Pause
- New LCARS-style font (Antonio) throughout the app

## 0.6.1 · Stardate 202623.11
- Sensor sweep now finds printers on your Wi-Fi even while a VPN (Tailscale, Proton) is running on the phone
- Home screen widget: the 30-minute refresh now asks the printer instead of showing an old status
- Each menu item has its own colour (Timelapse and Config no longer repeat Status and Control)
- QIDI Box: the loaded slot is read more strictly, so "no slot loaded" can't show as slot 2
- Code tidy-up: unused code and old guesses at Box field names removed

## 0.6.0 · Stardate 202623.11
- Live camera: the Camera button now plays the printer's live video stream (falls back to snapshots if the stream isn't available). A LIVE marker shows which you're seeing
- Full screen camera with pinch to zoom
- Subroutines: your printer's Klipper macros on the Ship systems screen. Star favourites to keep them at the top; the full list folds away
- First-layer watch: Red Alert sends a camera snapshot when layer 2 starts, so you can check the first layer from anywhere (with a Pause button). Turn it on or off in Config > Red Alert

## 0.5.0 · Stardate 202623.11
- Home screen widget: status, progress bar, percentage, time left and file name. Stretch it to show more. Tap it to open the app. Live while Red Alert is on or the app is open, otherwise every 30 minutes
- Timelapse archive: a new menu item listing the printer's timelapse videos. Watch them in the app, save to your phone, share or delete
- Sensor sweep: finds printers on your Wi-Fi (QIDI's own discovery plus a network scan). Runs by itself on first launch, or tap Sensor sweep in Config, then Lock on

## 0.4.5 · Stardate 202623.11
- Config: Klipper restart and Firmware restart now sit one above the other, so their names fit
- Updated the About text

## 0.4.4 · Stardate 202623.11
- Target lock: lock on to several objects and cancel them all with one Fire
- Target lock: the bed map now draws each object's real shape, read from the first layers of the print file, instead of a dot
- Cleaner object names (no ".step" or ".stl" in the middle)
- Config: the QIDI Box raw data is now folded away behind a Show button

## 0.4.3 · Stardate 202623.11
- Load pattern: files retrieved from the printer can be loaded back. Some ".gcode.3mf" files on QIDI printers are plain G-code inside, and these were wrongly flagged "Pattern requires slicing"
- Sliced 3MF files are read more reliably

## 0.4.2 · Stardate 202623.11
- Filament bay: a slot's type now follows the printer. Setting it on the printer's screen or using Read tag replaces anything set in the app's Edit slot
- Fuller filament names (like "PLA Silk") are shown when the printer reports them

## 0.4.1 · Stardate 202623.11
- Klipper restart button in Config > Diagnostics, next to Firmware restart
- Both restarts ask before going ahead if a print is running

## 0.4.0 · Stardate 202623.11
- Red Alert: notifications when a print finishes, fails, is cancelled or pauses (filament runout), even with the app closed. Turn it on or off in Config > Red Alert
- Live progress notification while printing ("Replicating 42% · 51m left") with Pause and Resume buttons
- Red Alert restarts by itself after a reboot or a Starbase Uplink update
- Target lock: during a print, tap Target lock on the Status screen to cancel one object on the plate using a bed map or a list. The rest of the plate keeps printing
- New Ship systems screen in the menu: case light, spaghetti detection and its sensitivity, and the pre-flight foreign-object scan

## 0.3.8 · Stardate 202623.11
- Ship's chronometer: the bottom bar now shows the device time as "0811 hours" after the stardate, with a pulsing marker
- The stardate now rolls over at midnight without restarting the app
- Hint text (like the emergency stop note) is now easy to read in both LCARS styles

## 0.3.7 · Stardate 202623.11
- Retrieve pattern: download any file from the printer to your phone from File details
- Android's save screen lets you pick the folder (Downloads, Drive…) and the name

## 0.3.6 · Stardate 202623.11
- "Pattern requires slicing" now says where a file came from: PrusaSlicer (Printables), Bambu (MakerWorld), Cura or a plain model
- Long file names in Load pattern wrap onto several lines instead of sliding
- Safety: files sliced in Bambu Studio for Bambu printers (common on MakerWorld) are refused, with an explanation

## 0.3.5 · Stardate 202622.11
- Load pattern: send sliced .gcode and .gcode.3mf files to the printer from the Files screen
- Share → Replicator Ops (or Open with) from Files, Chrome, Drive, email and chat apps
- After uploading, the pattern's details open so you can Replicate it
- STL and unsliced 3MF files show "Pattern requires slicing" with what to do next

## 0.3.4 · Stardate 202622.11
- Pinch to zoom on model pictures in File details and on the camera view
- Drag to look around while zoomed; double-tap to zoom in on a spot or reset

## 0.3.3 · Stardate 202622.11
- Captain's Log now uses the same rounded panel as the camera view
- Text too long for its space slides across instead of being cut off
- Mission log counts your whole print history, not just the latest 500 jobs

## 0.3.2 · Stardate 202622.11
- Captain's Log: this "what's new" screen appears once after every upgrade
- Reopen it any time from Config → Starbase Uplink → Captain's log

## 0.3.1 · Stardate 202622.11
- IPv6 printer addresses: type them as they are, or as [address]:7125 with a port
- Clear message for link-local fe80:: addresses, which can't be used

## 0.3.0 · Stardate 202622.11
- Starbase Uplink: checks for upgrades on launch and from Config, then downloads and installs them
- Unload now clears the nozzle only (M603); the spool stays in its Box slot
- New Eject button runs a slot's filament all the way out of the Box
- Builds are signed with one fixed key so upgrades install over the top

## 0.2.1 · Stardate 202622.11
- Read tag warns when the selected Box slot is empty
- QIDI Box Load, Read tag and slot colours confirmed on a Q2C

## 0.2.0 · Stardate 202622.11
- First public build: Status, Control, QIDI Box filament bay, Replicator stores, Files, Mission log
- 24th and 25th Century LCARS styles with computer chirps
