# P41.09 · Time that waits

From this directory with Kotlin 2.x and a JDK, run

```sh
kotlinc ../P33.04/RealtimeRun.kt *.kt -include-runtime -d /tmp/time-policy.jar
java -jar /tmp/time-policy.jar
```

One serialized owner supplies the current app policy on open and after replacement.
TitleSession stands in for the engine session. On an edit take one foreground
sample, call change on the selected P33.04 host and setTimePolicy on each
independent countdown using active milliseconds since it opened or resumed.
Dispatch due intents once. Expiry wins a tie even on an edit.
Use original script durations. Keep the setting out of the save and world.

An evening owns all of its embedded questions. Preserve P33.04's entire Snapshot
across handoff including the rate history. Apply the current setting at the
new time origin. The selected host's passQuestion(nowMs, item) deliberately
chooses timeout for that question. Reserve letPass(nowMs) for advancing
the whole evening one group. A wrong item cannot skip another cue.
Only the selected host consumes the original decision once.

Independent deadlines, calls and dialogs use PlayerCountdown. Provide the
ordinary expiry intent and disable offersSilence where no silence is scripted.
After advancing to the pause instant use handoff with a trusted atomic slot
bound to the occurrence, expiry and revision. Publish or refuse, then claim
once with PlayerCountdown.resume. A refusal keeps the old clock usable.
An exception leaves the old clock retired until the storage owner reconciles.
Never recreate a clock from the displayed remainder. From 2 ms Extended,
spend 1 ms then switch to Standard. The rounded 2 ms would become 6 ms
on restoring Extended. The exact saved five thirds restore to 5 ms.
For whole-millisecond consumers nominalMs rounds up. Retain the fraction
on this side and feed only completed nominal milliseconds to the other timer.
At an input, call advanceTo(t), read nominalMs, then choose(t, input) only
if no expiry was due. Reading nominalMs after a choice gives zero because
the clock is finished. Treating that zero as elapsed time creates a false tie.

The synthetic JVM tests cover 9 standalone and 12 P33.04 replacements,
including DoubleTime as a previous director rate. They compare three
fixture outcomes under each policy. Production session, storage, atomic
delivery, mini title replay and world hashes remain open.
