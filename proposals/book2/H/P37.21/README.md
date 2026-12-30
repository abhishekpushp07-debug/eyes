# Objects through the interface

P37.21 is a synthetic JVM draft for `:app`. ObjectsUiTest runs three questions
in twenty modes for 60 cases. Compile the internal drafts together for this check only.

The test host drags the P37.06 handle to 90° azimuth and 8° elevation, saves
the pose and reloads it into a fresh strip. The lower object starts with a
different light. Both must take the restored key. Live pairs get a centre
drag that lowers the key to 5° without losing its azimuth. Two stills share
the same camera and state. Only the low-light still has the answer region.

For the state question, select the old state and scrub halfway back. Queue a miss,
a hit and a repeat before drawing the next frame. At the divider the old layer
must miss even though the incoming layer would hit. Resolve the upper taps
through StateSwitch and the lower taps through ObjectPair. Expect one exact
asset and hotspot per question.

Live, stills and fault runs use zero shared bytes. Loss and trim switch the
pair and both wipe layers to stills. Heat waits for gesture release. Two more
runs vary the shared byte count. A peak of 109,999,999 bytes admits both
32-byte slots and 8 bytes of staging. At 110,000,000 bytes the second load
is denied and the first slot is released before the next frame. Require
zero loads on a stills-only open and both slots back at baseline on close.

Two more modes start at the last admissible peak. With both slots live and
the taps queued, raise shared usage by 8 or 9 bytes. Staging is gone, so the
first case stays live at 109,999,999 bytes. In the second, the pair detects
110,000,000 bytes on the next draw and releases both slots. The host switches
the wipe to stills before dispatch. Require the first hit to answer before
its repeat, with no reload when shared usage returns to baseline. These are
synthetic counters. They exercise recovery after a breach, not peak prevention.

Four modes interrupt the shared byte counter after both slots open
and all three taps queue. The counter returns null, returns −1 or throws
an IllegalStateException or OutOfMemoryError. These faults are injected
without exhausting the heap. On the next draw both slots must be empty before
the first pick. Inspect their pixel arrays directly while the counter is down.
The queued hit must still answer exactly once. Restore the counter after
dispatch and check that the pair and wipe stay on stills with the same poses,
no additional loads and usage back at baseline before closing.

## Delayed tap after renderer loss

DELAYED_LOSS distinguishes a callback for an old draw from an input still
waiting for dispatch. In the state, light and pair runs, x=19, 49 and 79
respectively miss the live object but hit a region on its replacement still.
Draw the fallback first, then deliver the old callback. The upper control
checks its own frame. For the lower side the host checks the exact drawn
frame before calling ObjectPair, which otherwise picks the latest draw.

The late callback must leave the question open and the queued miss untouched.
Two fresh taps at the same coordinate then produce the exact answer once.
To reproduce the lower failure, remove `if (lower === drawnLower)` and its
`assertTrue(it === lower)` in a temporary copy. Run ObjectsUiTest below.
The old lower miss then answers the pair question on the new still.

## Delayed loss after returning to the same pin

REOPEN_LOSS closes a live visit with a renderer loss callback still queued.
The same card binder and thermal guard open the same pin again with a fresh
pair and wipe. Queue the miss, hit and repeat on the second visit, then
deliver the first renderer's callback. The wipe must be the same frame,
both 32-byte slots must remain live and the three taps must stay queued.
The second renderer's own loss switches both objects to stills on the next
draw. Only the first hit answers. Both visits must return to baseline.

These callbacks are specific to one renderer. Global heat observations
still go to the shared thermal guard. To reproduce the fault in a temporary
copy, replace `if (visit === ticket) showNearestStill()` with
`showNearestStill()` in the renderer callback and run ObjectsUiTest.
The stale callback then frees both new slots for all three questions.

## Mid replacement during replay

In MID_EXACT and MID_DENIED the host opens one live slot. Queue a miss on
the lower still ahead of the three question taps. Picking the displayed
still requests a swap. With 109,999,958 shared bytes, releasing the upper
slot leaves 41 bytes for the replacement. The lower slot needs 32 bytes
and initially quotes 8 bytes of staging. After release its new quote
requires 9 bytes in MID_EXACT or 10 in MID_DENIED. The exact fit loads the
lower slot. The extra byte leaves both sides on stills without a lower load.

The upper wipe must use stills before dispatch in both cases, even when the
lower side is live. The three queued taps must still produce one answer.
To reproduce the stale wipe, change the upper check in drawAndDispatch
to `if (frames.none { it.live }) upper.useStills()` and run the command below.
All three MID_EXACT cases then fail because the upper layer still claims
to be live after its slot was released.

## Worker reservation during a Mid swap

Fifteen cases hold a P37.14 `withSharedBytes` reservation on a worker from
before the first lower miss through the last queued tap. Two latches order
the overlap without sleeps. At 109,999,955 shared bytes the viewer has 44
bytes available. The initial 40-byte lower quote fits after releasing the
upper slot. The new quote needs 32 retained bytes and 9 staging bytes.

| Mode | Worker bytes | Result on the next draw |
| --- | ---: | --- |
| MID_BUSY_EXACT | 3 | Lower live at an exact peak of 109,999,999 bytes |
| MID_BUSY_DENIED | 4 | Lower load skipped before exceeding the ceiling by one byte |
| MID_BUSY_FAILED | 3 | Lower loader writes one byte and reports failure, both slots empty |
| MID_BUSY_VETO_SLOT | 3 | Host refuses the lower retained array before staging |
| MID_BUSY_VETO_STAGING | 3 | Host refuses the lower staging array before loading |

At the exact peak a further byte must be refused. The four fallback cases
keep the worker charged while the retired viewer rejects new work.
Every case checks the three queued taps against the displayed layers,
one exact answer, matching poses, worker refund and final baseline.
The worker reserves synthetic bytes. Only the viewer arrays allocate
their declared payloads. No device peak or scheduling latency is measured.

For a negative control, compile a temporary copy of P37.14 with the
`- reserved` term removed from `Usage.free` in place of its main source.
The extra one-byte request reaches its forbidden block in MID_BUSY_EXACT
and MID_BUSY_FAILED, giving six failures across the three questions.
MID_BUSY_DENIED still skips the loader because the viewer also checks
the shared baseline against reservations before staging. The loader
count alone cannot prove that no temporary allocation was attempted.

## Allocation attempts before loading

`SwapAllocationTest` replays the seven Mid modes for each question. These
21 checks use P37.14's `allowAllocation` callback before each payload array
request in the unchanged viewer source. Each recorded pair gives the requested size
and total reserved bytes, including the worker. Neither slot may be visible
at either request. The upper requests are always (32, 40) then (8, 40).

| Mode | Lower requests in order |
| --- | --- |
| MID_EXACT | (32, 41), (9, 41) |
| MID_DENIED | None |
| MID_BUSY_EXACT, MID_BUSY_FAILED and MID_BUSY_VETO_STAGING | (32, 44), (9, 44) |
| MID_BUSY_VETO_SLOT | (32, 44) |
| MID_BUSY_DENIED | None |

The failed loader still needs both arrays. A budget denial must reach neither
request. A host veto stops at the refused array. Removing `- reserved` in the temporary source also exposes a
(32, 45) attempt in MID_BUSY_DENIED before the second guard stops staging.
This check observes requests at the payload allocation site. It does not
measure physical memory or include the observer's own storage.

Real controls, app input delivery and fault callbacks, frame timing, mini title,
engine hashes and full accounting remain open. Preserve CAST-01, level zero,
2D fallback and all holds. No integration or gate result is claimed.

## Reproduce

Run in Bash from the proposal checkout root with JDK 21 and LIB pointing to the existing Kotlin 2.5.0 compiler, runtime and JUnit jars.

```bash
set -eu
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
p=proposals/book2/H
java -XX:-UsePerfData -XX:TieredStopAtLevel=1 -XX:ActiveProcessorCount=2 -cp "$LIB/*" \
  org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -Werror \
  -classpath "$cp" -d "$out" "$p"/P37.{05,06,13,14,16,18}/src/main "$p/P37.21/src/test"
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.app.ObjectsUiTest
LIB="$LIB" bash "$p/P37.21/checks/allocations.sh"
```

For the separate allocation negative control, set `PAIR_SOURCE` to the path
of the mutated P37.14 Kotlin copy when running `allocations.sh`.
