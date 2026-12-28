# P46.02 • Consent per purpose

Isolated JVM proposal. P46.01 and P41.02 remain prerequisites. From the directory containing P46.02,
with KC set to the existing local Kotlin distribution, run

```sh
mkdir -p build/l2
"$KC/bin/kotlinc" P46.02/services/core/src -d build/l2/consent.jar &&
java -cp "build/l2/consent.jar:$KC/lib/kotlin-stdlib.jar" studio.services.core.ConsentTest
```

Use one app-wide settings object, one writer and a non-reentrant synchronous queue purge.
A missing adult statement refuses usage. An explicit under-18 answer calls `answerMinor()`.
Reopening the store on the same settings retries unfinished purges. Check the current grant
before every enqueue and final admission. Do not reuse a detached batch after withdrawal,
including when a player grants again the same day. A change of consent wording version
invalidates the old grant on its next read. Bump this version on any widening of terms.

The in-memory settings fixture models screen or store recreation only. The real SettingsV2
adapter must atomically persist decisions, the minor lock and pending purges outside saves,
then recover after process death before any work is admitted. P46.06 must discard queued work
for that purpose. P46.20 separately handles references for previously sent items. Real storage,
cross-module integration, process recovery and release gates remain open.
