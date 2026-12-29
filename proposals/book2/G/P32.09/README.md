# Waiting for a visible target

Run `bash check.sh LIB` with JDK 21, Kotlin 2.5.0 compiler/runtime jars, JUnit 4.13.2 and Hamcrest 1.3 in LIB.

Install one wait on the staged queue head. Match the visible pin detail or picture by the same pin key.
Before each focus or lifecycle change advance by the preceding active interval. Pause before background focus loss.
Resume with current visibility. Reschedule after every event using delayMs, with null meaning paused.
If canReveal succeeds, consume the head and discard its wait in the same director turn, presenting the arrival
without switching context. Pass INSTANT as true. Ignore callbacks from retired waits by object identity.
Persist Saved with the queue and session identity. Reconstruct the cue from the verified stage on restore.

This is a virtual-time reducer. Director wiring, journal codec, actual focus reporting and rendering remain open.

ViewWait owns one mailbox entry for an Int item sequence. Use a monotonic millisecond clock.
Start with the current view and pump immediately. After each view or pace change pump with the
new values. Pause before focus loss, resume with a fresh view and pump. Cancel the previous
sleeper on pause, replacement or pump. Schedule the returned Wake, then post it back to its
originating entry. Pump on that callback only when accept returns true. Retire on queue discard.
Checkpoint under the same lock as the queue. Restored entries start paused. The reveal callback
must consume the checked head synchronously. It may safely reenter after retirement.
