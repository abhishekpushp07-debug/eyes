# Simulated phone decoration

P29.13 is an isolated game UI draft. A title supplies an appearance and a condition. The visual selector receives an evaluated boolean and switches the drawn keyboard label and the status indicator together. A clean app always shows the plain drawing. There is no input capture or device monitoring.

Keep one `WatchSurface` on the UI thread. Give it the plain key label. On each committed shell
change, foreground entry or profile replacement, call `bind` with the current `PhoneUiState`,
appearance, evaluated Boolean (false while unknown), and the existing profile label as `legacyLabel`.
Only a missing table uses the legacy label. Read both fields from the same current `frame` when
drawing. Keyboard visibility and other status icons stay with the host.

A lock, scene, covering modal or home screen clears both decorations and returns no visit.
A pinned overlay leaves the app visible. Capture the returned visit for ordered Boolean updates.
Interrupt it when the host loses foreground. Rebind on return, including to the same app.
Late updates and disposal from old visits have no effect.

## Reproduce the isolated JVM check

Run `bash proposals/book2/F/P29.13/check.sh` at the reference root with JDK 21. Set LIB to an
absolute directory containing Kotlin 2.5.0 embeddable and its runtime, kotlin-stdlib-2.5.0.jar,
junit-4.13.2.jar and hamcrest-core-1.3.jar. Set SHOTS to an output directory to retain the images.

The JVM 17 target uses the actual shell reducer and state, omitting the Compose annotation and
using a copy-on-write list stand-in. Headless tests compare pixels on one synthetic phone surface.
Manifest parsing, engine selectors, host lifecycle wiring and official screenshots remain open.
