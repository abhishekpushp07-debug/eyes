# P38.23 · Debug sound desk model

Supply one episode of resolved rows in sound-map order. Preserve tied sites and repeated
IDs. P38.12 sorts inventory by site, so use it for lookup only. Each row identifies the
selected layer and all sounds active at that point. Call `next()` from the start or
`audition(index, band, solo)` for a zero-based selection. Read `current.cell` for the
context mix, including speech ducking. Solo sends only the selected ID in `audible`.
The host replaces its preview and returns true on acceptance. A refusal keeps the cursor.

From checkout root run `bash proposals/book2/H/P38.23/check.sh` with JDK 21 and the
existing Kotlin 2.5.0 compiler and runtime, coroutines 1.11.0, JUnit 4.13.2 and Hamcrest
1.3 jars under `lib` or `LIB`. Put D at `0bda00b4d7e63c5ae561252f86f982dadd887ef0`
under `pinned` or set `CALL_AUDIO` to its P28.12 CallAudio.kt.

The debug model compiles against the standard library alone. The joint JVM fixture
uses P38.09 with P38.21's band and focus stand-ins. Only tests see media internals.
The rows and playback sink are synthetic. The P38.12 and P38.18 data connection,
mini route, real media adapter, UI, P13.13 internal variant wiring and proof of
release class absence remain open. Keep this proposal out of main sources.
