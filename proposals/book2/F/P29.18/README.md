# Background arrival cues

P29.18 is an isolated JVM proposal for the simulated phone. Pass only verified title cue asset IDs to
`AppTones.create`. It checks decoded contact, app and stranger mappings against those IDs and `Sounds.all`
before installation. An explicit `none` suppresses sound. Use the fresh flag from the thread's first
reveal only. A defined stranger cue wins there. Other messages use contact, then app, then studio defaults.

| Background arrival | Default cue | Unlocked / locked haptic |
| --- | --- | --- |
| Chat direct | `ui.notify` | Soft / long soft |
| Chat group | `ui.receive.other` | Soft / long soft |
| Messages | `ui.receive` | Pair / pair |
| External | System app cell | System app cell |

Retain one owner on the UI thread across apps and interruptions. Call `resume(through, sound, haptic)`
on foreground entry with the last already revealed order, or -1 for a new session. Capture the returned
listener in the live subscription. Call its `interrupt()` on pause or restore. Supply a unique increasing
order per arrival, stable on retry, elapsed milliseconds and the corresponding background
`NotifyCues.resolve` cell with ringer policy applied. Focused ticks, calls and the single combined
return cue stay on their existing paths.

An interruption may lose a cue. An attempted sound consumes its slot in the shared rolling second.
Retired listeners cannot vibrate after resume. The host must supply the correct history boundary after
restore. Compiler reader changes for app and stranger fields, profile wiring, durable recovery and
physical playback remain open.

## JVM check

From the reference checkout at `5318a2bce38e7d2a08aaed51390d89613e977155`, run
`LIB=/path/to/jars bash proposals/book2/F/P29.18/check.sh` with JDK 21, Kotlin 2.5.0 compiler, runtime
and test jars, JUnit 4.13.2 and Hamcrest Core 1.3. Set `ROOT` for a separate kernel checkout, `PIN`
for the UI checkout and `BIRTH` for a separate P29.06 proposal directory. By default the check reads
kernel and UI from this checkout and P29.06 from the adjacent proposal.

The check compiles the real studio catalog, notification defaults, ringer policy and sound token adapter.
It omits Compose and the directed profile reader. A separate test under `check/` compiles the two drafts
together. It restores revealed history after an interrupted stranger cue, retries the same arrival and
checks the two-sound cap over five arrivals. The next message at the rolling window boundary uses the
normal Messages tone. All outputs use recording callbacks.
