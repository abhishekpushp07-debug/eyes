# P33.04 · Foreground director

Run in this directory with Kotlin/JVM 2.x and a JDK.

```sh
kotlinc *.kt -include-runtime -d /tmp/realtime-run.jar
java -jar /tmp/realtime-run.jar
```

Keep one active RealtimeRun per visit. Read entered once, then select a host via
restore(checkpoint(), nowMs). Feed monotonic samples. At a handoff, call pause
at the last foreground sample and restore its checkpoint on the next host's time base.
An active replacement resumes at the last sampled instant and loses any unsampled interval.
The lifecycle coordinator alone may obtain checkpoints. Each selection invalidates the
previous host and checkpoint, including when the time values are identical.

On the serialized UI path use current(host) before acting. For a queued update
use current(host, checkpoint) to also reject a superseded sample from that host.
Neither call advances time or issues a checkpoint. A pause invalidates both checks.

Offsets are unscaled positive milliseconds after the entry items. The schedule fixes tie order.
A deadline follows all reveals at the same instant and precedes input or a rate edit.
A batched wake records each due instant. In untimed mode, the displayed remainder is
nominal and the caller hides the clock. Natural typing and speech still run.
letPass advances through one tied group.

Open a prompt with its duration and number of options. The three-argument form
preserves a single option. On the selected host, prompt(nowMs, item) samples
expiry first and exposes foreground age, the original capped presentation length
and the rate-adjusted remainder. Untimed uses nominal milliseconds.

For a visible line call fuse(nowMs, item) once. It returns the same prompt plus
remainingUnits and durationUnits, both in sixths of a nominal millisecond.
Use that pair directly in FuseChoice.Sample. For example, change a 1,000 ms
prompt to Extended after 200 ms. The announcement stays 1,000 ms, the new
wall budget is 2,400 ms, and the line stays at 4,800 / 6,000. The denominator
includes the span cap even when a fraction of a millisecond remains.

Pass the same nowMs and item to
choose with a zero-based index. Explicit null takes the timeout branch at the
current instant, without fast-forwarding a cue. The old two-argument choose
selects zero. A natural timeout wins a tie. Consume only the original receipt.

Only the selected host may consume the next original decision, once. An independent
history cannot supply a matching receipt by value. The tests cover both 18,000 ms and
18,002 ms winners with the other as a conflicting input.

For a fresh director, call handoff(checkpoint, slot) using the latest pause or
active sample. A refusal leaves that director current. Success retires it.
Call RealtimeRun.resume(slot) once, then attach a host on its own time base.
Use the new journal for pending receipts. A consumed prefix stays consumed.

The storage owner supplies one atomic Handoff slot per occurrence and revision.
Publish must commit the entire Snapshot or refuse. Claim must exclude competing
readers and stale revisions. Reconcile any unknown write before continuing.
Persist exact progressUnits, history and epochMinute as part of that same record.
Reconstructing from rounded milliseconds can shift a 1 ms deadline by 1 ms
after a speed edit. Never run a second timer for the same question.

The JVM test uses a trusted in-memory slot. Durable storage, decoding, crash
recovery and external effects remain open. StoryInstant and replay are synthetic.
The test compares value equality and JVM hashCode. Actual kernel types, product
world hashes, clock switching and gate checks remain open.
