# Background arrival cues

P29.18 is an isolated JVM proposal for the simulated phone. Pass only verified title cue asset IDs to `AppTones.create`. It checks all decoded contact, app and stranger mappings against those IDs and `Sounds.all` before installation. An explicit `none` suppresses sound. Mark only the thread's first arrival fresh. A defined stranger cue wins there. Other messages use contact, then app, then studio defaults. External arrivals keep the system app cell.

Retain one owner on the UI thread across apps and interruptions. Call `resume(through, sound, haptic)` on foreground entry with the last already revealed order, or -1 for a new session. Capture the returned listener in the live subscription. Call its `interrupt()` on pause or restore. Supply a unique increasing order per arrival, stable on retry, elapsed milliseconds and the corresponding background `NotifyCues.resolve` cell with ringer policy applied. Focused ticks, calls and the single combined return cue stay on their existing paths.

An interrupted request may lose a cue. It cannot repeat an attempted sound or issue a stale vibration after resuming. A shared rolling second limits sounds and leaves haptics available. The host must supply the correct history boundary after restore. Compiler reader changes for app and stranger fields, profile wiring, durable recovery and physical playback remain open.

## JVM check

Run `bash proposals/book2/F/P29.18/check.sh` from the repository root with JDK 21 and LIB set to the cached Kotlin 2.5.0 compiler, Kotlin test and JUnit 4.13.2 jar directory. ROOT and PIN default to the repository root for kernel and UI sources. The check compiles the real studio catalog, notice type declarations and sound token adapter. Tests supply resolved notice cells and recording callbacks.
