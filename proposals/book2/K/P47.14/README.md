# P47.14 · No wake locks, no stalls

Run `bash K/P47.14/run.sh lib build-watchdog "$REF/build-logic/convention/src/main/kotlin/CheckPurityTask.kt"`
from the extracted checkpoint with a fresh output path, JDK 17+, existing Kotlin 2.5.0, coroutines
1.11.0 and JUnit 4.13.2 jars. REF is Book 1 at 5318a2bce38e7d2a08aaed51390d89613e977155.

## Watchdog and receiver timing

Launch one foreground watch with the injected P02.12 main and independent worker dispatchers, no
replacement jobs, the actual UI thread and a monotonic uptime clock. Cancel and join on teardown.
Enable in debug and every interface run. A single outstanding ping is sampled every 10 ms.
At 100 ms or more report once, sampling the blocked thread while the ping is still pending.
A delayed worker can recover the elapsed time of a completed ping, with an empty stack.
Short stalls between samples can escape this probe. Keep sinks fast, thread-safe and nonthrowing.

Wrap each receiver's complete work in timeReceiver, including the asynchronous body through finish
when using goAsync. Keep P47.08's pre-frame guard and P13.17's foreground window flag with the
two-minute idle rule. No wake permission or additional service. The JVM tests block a real test
thread in a synthetic decode and advance the watchdog clock by 150 ms without a wall-clock claim.
Receiver registration, Android lifecycle, debug-only variant wiring and P35.21 remain open.
The requested main-source path needs explicit release exclusion under the P13.13 debug rule.

## Source policy

The proposed root verification task inspects Kotlin, script and Java under each project's src.
It rejects explicit wake-lock types, factories, platform helper names and known indirect enablement
calls. Ordinary lease acquisition remains legal. This lexical check can reject unrelated names.
Opaque libraries, reflection, inferred handles from external APIs and native code need separate
review. Three JVM policy tests use synthetic module paths, including a scratch acquisition.

The runner extracts only the task policy and the pinned lexer. It changes KotlinCode and lineAt
from private to internal in a temporary file. Integration requires those two visibility changes,
registering and applying StudioNoWakeLocksPlugin, and running real checkNoWakeLocks on the clean
tree and scratch change. Gradle and the gate have not run. Preserve P25.25, Book 1 GO, immutable
approved P26.01, P42.25 GO, CAST-01, LOG_ROW, level 0 and 2D fallback. No acceptance claim.
