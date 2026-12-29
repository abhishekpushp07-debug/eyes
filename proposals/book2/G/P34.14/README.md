Run `bash check.sh LIB` with Kotlin 2.5 compiler libraries, JUnit 4.13.2 and Hamcrest 1.3.
For each episode supply resolved stage anchors with block::get and span facts at the post-item boundary.
The schedule gives minimum dark milliseconds per anchor. Use elapsed monotonic time and a fresh wake.
StageSleep is an isolated engine consumer. Supply a successful schedule only. Use one instance per
playback. Check canReveal before every reveal, including hurry and resume. Call afterItem synchronously
after each reveal. For a returned opening, start sleep without a new notice and pass the same opening
to dark on the first fully dark frame. Call wake only for a fresh press, using the event timestamp
on the same nonnegative monotonic clock. Only success permits the next reveal. Rebuild on replay.
The JVM harness compiles the two drafts together to exercise the boundary without introducing a
compiler dependency in the engine. Real director wiring, schema, motion, sound, notifications,
module integration and original fixture verification remain open.
