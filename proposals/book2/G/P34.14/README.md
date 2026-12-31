Run `bash check.sh LIB` with Kotlin 2.5 compiler libraries, JUnit 4.13.2 and Hamcrest 1.3.
For each episode supply resolved stage anchors with block::get and span facts at the post-item boundary.
The schedule gives minimum dark milliseconds per anchor. Use elapsed monotonic time and a fresh wake.
StageSleep is an isolated engine consumer. Supply a successful schedule only. Use one instance per
playback. Check canReveal before every reveal, including hurry and resume. Call afterItem synchronously
after each reveal. For a returned opening, start sleep without a new notice and pass the same opening
to dark on the first fully dark frame. Call wake only for a fresh press, using the event timestamp
on the same nonnegative monotonic clock. Only success permits the next reveal. Rebuild on replay.
The JVM harness compiles the two drafts together to exercise the boundary without introducing a
compiler dependency in the engine. Real director wiring, default reader support, motion, sound, notifications,
module integration and original fixture verification remain open.

Run `bash linked.sh LIB BASE` with the same jars plus Tomlj 2.2.0,
kotlinx serialization core and JSON JVM 1.13.0 and the technical checkout
5318a2bce38e7d2a08aaed51390d89613e977155. The runner patches a temporary
copy only. A stage with `lock = true` and `settle = 1.2501` fails in the
default reader. The opt-in readWithStageLocks accepts these TOML types,
rejects quoted lookalikes and leaves ordinary readers unchanged. Pass all
resolved blocks through episode before using the schedule. The test supplies
a synthetic outcome, starts darkness at 90 ms and requires a fresh wake at
1341 ms or later. Seconds use the parsed TOML number, subject to its floating
point precision. This patch targets the reference alone. Combining reader
extensions and resolving live stage anchors remain separate work.
