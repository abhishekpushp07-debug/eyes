# Two objects under one light

P37.14 is an isolated JVM draft. Feed the same longest-side span in pixels to frames and pick. The first frame is upper. Use the declared spans to draw at one scale and hit-test the supplied frame before a Mid swap.

The pair accepts only usable still poses in the bound state. Like P37.13 it ranks them by camera direction, zoom distance, light direction and finally stable ID. Both directions account for wraparound and ignore yaw at the poles. A light change affects the next frame. A tap before that frame uses the still the player saw. If no suitable still exists, that side cannot submit a pick.

## Viewer contract

Give one serialized session a single lazy `Viewer` for both sides. The host supplies a measured `Usage` before each visible refresh, after opening either slot and after releasing a slot. Exclude unrelated pre-pair memory. Charge stills and the rig once in `shared` and report each live slot's exclusive positive bytes separately. Empty slots report zero. Each side's `liveBytes` is a preflight estimate. A still-only side leaves it null.

The strict decimal ceiling is **109,999,999 added bytes**. Before allocating, the host must supply `peakGrowth(side, asset)` for the current rig. Include every increase in retained bytes, including new shared allocations, and the maximum overlapping temporary bytes for opening that slot. Unknown, malformed or oversized bounds skip admission. A Mid swap checks feasibility first, releases and verifies the old slot, then asks again because the rig may have changed.

`open` receives only the approved total. The host must enforce that limit before each allocation or reject the open. Staging must be gone when it returns. Reconcile the measured increases in each pool against the retained bound, without netting off refunds elsewhere. The next admission uses measured usage. An invalid post-release quote, failed or partial open, stale release, missing measurement or budget breach retires the entire rig. `useStills()` handles loss or trim and keeps poses and picks available. `close()` ends the session. Viewer close must release partial allocations without throwing. Host calls are synchronous. The host may reenter the session on its owning thread only to call `useStills()` or `close()`.

Seventy-six synthetic tests cover cameras, tiers, scale, picking, still selection, admission, reuse, swap, trim, concurrent reservations, partial failure, malformed peers and teardown. With 65,000,000 and 40,000,000 live bytes and 1,000,000 staging bytes for the second open, both views fit at 3,999,999 shared bytes. At 4,000,000 the second open never runs. A test also shrinks the shared pool by a byte while a slot exceeds its quote by a byte. Fake counters exercise policy only. Detecting a post-open breach cannot undo a transient peak.

If the viewer reports `OutOfMemoryError` during live refresh or admission, the pair retires the rig and
keeps the nearest stills for the rest of the session. Tests inject this error while reading usage with
both slots live and while loading the second slot. They check slot release, pose retention and lower
still picking. An unrelated `AssertionError` still propagates. These tests leave the heap intact.
Recovery still needs enough memory to show the fallback frames.

## JVM buffer viewer

`ObjectPair.BufferViewer` owns one retained pixel array per live slot. Give it the measured shared-byte callback, a side and asset layout in bytes and a synchronous loader. The loader fills the supplied arrays in place. Only the retained array becomes visible after success. Borrow it with `pixels(side)` during a draw. Neither caller may retain array references or allocate outside the declared budget. The viewer consumes one exact side and asset quote per open. A release, new quote or close invalidates the previous quote. Both allocation sites recheck the full overlapping cost against available bytes. Array allocation failure returns false and the session retires the rig.

With 109,999,900 declared shared bytes and 40 retained bytes per side, a 19-byte staging array fits the second open exactly. The JVM tests use real small arrays and a synthetic shared baseline. Raising the baseline by one byte before either allocation prevents loading. A failed Mid replacement leaves both slots empty and the lower still pickable. Reported array lengths count payload bytes only. GC timing, object overhead, platform resources and native or GPU memory require separate measurement and headroom.

The optional `allowAllocation(bytes, reserved)` callback can veto either array just before its
allocation. It receives the request size and a synchronized snapshot of all reservations,
including the full opening peak and concurrent scratch bytes. The callback runs outside the lock
and must be immediate, allocation-free and non-reentrant. The three-argument constructor keeps
the original behavior. A veto or injected allocation failure consumes the quote and returns
the opening reservation without touching a worker's charge. Tests deny each array independently,
check that the loader never sees incomplete buffers and pick the lower still on Reference and Mid.

Six Mid swap tests delegate to the JVM buffer viewer and inject faults at the host boundary.
If release returns without freeing the upper slot, throws before freeing it or runs out of memory,
the host still counts its eight bytes at entry to close. If release throws after freeing it,
the slot already counts zero. In all four cases the rig closes once, the 12 shared bytes remain,
the replacement never loads and the lower still answers at the linked pose. Loss of measurement
after release stops the swap before a second quote. In the reverse swap, an eight-byte slot
with four staging bytes fits at 109,999,987 shared bytes after release. One byte more blocks it.

## Comparing retained bytes with the benchmark

`Usage.retainedBytes` sums the shared pool and committed slots once, excluding reservations.
It returns null on negative pools or overflow. It preserves a valid over-budget total for diagnosis.
Admission separately charges all reservations and rejects totals at or above 110,000,000 bytes.

The isolated `checks/PairMemoryTest.kt` replay models a process counter by adding a 2,000,000-byte
baseline to the viewer's retained count. P37.24 subtracts that same baseline from each snapshot.
The synthetic shared pool is 109,999,926 bytes. The JVM buffers commit 32 bytes each.
One live slot adds 109,999,958 bytes and two add 109,999,990. The second open also reserves
9 staging bytes. The closed delta reaches zero once the host drops its shared pool.

For the P37.21 Mid swap, a 3-byte worker reservation overlaps the 32-byte replacement and
9-byte staging request. A veto of either request leaves 109,999,955 shared bytes retained,
zero live slots and both stills visible. The worker's 3 bytes stay reserved until it finishes.
This fallback cannot stand in for a two-live-slot sample. Use independent device counter
readings for P37.24. These JVM totals cannot establish physical memory or peak usage.

## Concurrent scratch space

A worker could allocate and release scratch space during the second load, between counter reads.
Use `withSharedBytes(bytes) { … }` on the same buffer viewer before any concurrent scratch allocation.
It returns false without calling the block if the request cannot fit. The block runs outside the lock
and must free its storage by the time it returns or throws. A worker may use this entry point concurrently with the serialized session.
A terminal close of the buffer viewer may also interrupt its loader as described below.
The shared baseline callback must be safe on the worker thread and exclude reservations. Uncoordinated allocations remain outside this guarantee.

The viewer charges each in-flight open's full peak and worker reservations in `Usage.reserved`.
It transfers a successful open to the retained slot atomically. Close rejects new work and leaves
outstanding workers charged until they finish. A worker still active after an open counts against
available space without inflating the retained growth for that slot.

After each quote, measure again before releasing a peer or opening its replacement. With 23 bytes
available before either slot, a worker taking 11 during the quote leaves exactly 8 retained plus 4
staging bytes after the old slot is released. A 12-byte claim keeps the old slot live on Mid and
Reference until the worker finishes. If that claim arrives during the Mid quote after release,
both sides fall back to stills and the worker keeps its reservation until it finishes.

A worker can also take space just after the post-quote measurement. Before evicting the current
slot, the buffer viewer now checks the estimate and the quoted peak again under the same lock
that admits workers. It holds that lock through the synchronous release. Hosts with concurrent
reservations must implement `withStableReservations` on their admission lock. Measurement and
release must return immediately without waiting for workers. The lock is gone before the new
quote or load. Pressure after eviction can still force both sides onto stills. The host remains
responsible for platform permits and refunds.

The eviction regression in `ObjectPairTest` uses 109,999,980 shared bytes and an eight-byte
upper slot. A worker starts just after the last unlocked read on Mid and Reference. A seven-byte
claim leaves exactly 12 bytes for the lower slot after eviction. An eight-byte claim leaves 11,
so the same upper buffer stays live and the lower still remains pickable. The swap succeeds
on the next refresh after the worker finishes.

A refund can also make eviction unnecessary. With 109,999,979 shared bytes, the upper slot
holds eight bytes and a worker holds seven. Returning those seven just before the lock raises
free space from five bytes to twelve. Reference keeps the original upper buffer and opens
the lower slot using the same quote. Mid still releases the upper slot and requests a new
quote. The load order is upper then lower, once each. With one more shared byte,
Reference still needs eviction. The host must keep any outstanding draw charges until
their owners finish, even if the viewer has released the slot.

To reproduce, run `ObjectPairTest` below. With 109,999,976 baseline bytes, one 8-byte live slot and
8 retained plus 4 staging bytes for the other, a concurrent 3-byte request fits. A 4-byte request
is denied. If the worker holds 4 first, the lower still stays visible until the next refresh after
release. Failure during loading keeps the lower pick available.

Book 1 compare binding, Android renderer and memory counters, device checks and the linked and Mid SHOT checks remain open. P37.13 supplies the temporary P37.02 ViewPose declaration. Omit that fixture with the shared API.

## Reproduce

Run from the repository root with JDK 21 and LIB pointing to the Kotlin 2.5.0 embeddable compiler, its runtime and the test jars.

```bash
set -eu
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
src=proposals/book2/H/P37.14/src
pose=proposals/book2/H/P37.13/src/main/kotlin/studio/render/scene3d/api/ViewPose.kt
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 \
    -Werror -classpath "$cp" -d "$out" "$src" "$pose"
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.apps.evidence.ObjectPairTest
```

To check the replay together with the viewer, P37.21 veto cases and P37.24 reducer,
compile their synthetic fixtures together in a temporary directory. Keep `checks/`
outside the evidence module. In the same Bash session, run

```bash
p=proposals/book2/H
java -XX:TieredStopAtLevel=1 -XX:ActiveProcessorCount=2 -cp "$LIB/*" \
    org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 \
    -Werror -classpath "$cp" -d "$out/joint" "$p"/P37.{05,06,13,16,18}/src/main "$p"/P37.14/{src,checks} \
    "$p"/P37.21/{src/test,checks/SwapAllocationTest.kt} "$p"/P37.24/src
java -cp "$out/joint:$cp" org.junit.runner.JUnitCore studio.apps.evidence.ObjectPairTest \
    studio.apps.evidence.PairMemoryTest studio.app.ObjectsUiTest studio.app.SwapAllocationTest \
    studio.benchmark.ObjectsBenchmarkTest
```

## Closing Reference with independent owners

The last Reference frame holds two eight-byte slots. A real JVM worker borrows the last
seven bytes of viewer capacity. Closing twice empties the slots, blocks picks and rejects
new work. Only the end of the worker block returns those seven bytes.

The isolated platform replay also charges the budget before each open. An upper draw
shares the retained slot's reservation. A separate P37.17 session requests a 36-byte upload
peak and keeps 32 bytes. The draw and the preload own their handles independently of the pair.

| Available platform bytes | When the preload starts | Expected result |
| ---: | --- | --- |
| 59 | Before close | Both slots, worker and preload fit. Close leaves 47 bytes charged. |
| 51 | After scratch returns, before the worker callback | The draw and worker still hold 15 bytes. The 36-byte peak fits exactly. |
| 50 | Same delay | Stills until the seven-byte callback refund. A new session then peaks at 44 bytes. |

Two more cases fail the meter read on the worker's final refund after scratch returns.
The cancelled worker still owes seven bytes and rejects growth, retention and sharing.
At 51, a fresh upload fits. Its draw keeps 32 bytes through session close and refund retry.
At 50, the refused session stays on stills. Retrying the refund leaves the original draw's
eight bytes and a fresh session can upload. In both cases a new worker reserves the returned
seven bytes before the delayed duplicate arrives. Both draws and the new worker still hold
47 bytes after that callback. Releasing them in order leaves 39, 32 and zero above baseline.
The host, upload and counters are synthetic. Draws hold budget handles only, never borrowed
pixel arrays. This makes no device or SHOT claim.

Eight cases fail the last release of the replacement draw while the worker refund is
also pending. The original draw, worker and retiring draw still hold 8 + 7 + 32 = 47 bytes.
A new session tries a 36-byte upload at rest or behind a wipe. At 83 bytes it fits exactly.
At 82 the refused session stays on stills. A fresh session can upload after either refund.

| Available platform bytes | First refund | Bytes held after upload and first refund | Peak above baseline |
| ---: | --- | ---: | ---: |
| 83 | Retiring draw | 47 | 83 |
| 83 | Worker | 72 | 83 |
| 82 | Retiring draw | 47 | 51 |
| 82 | Worker | 72 | 76 |

After both refunds, the original draw and the new visible draw hold 40 bytes. The next frame
reacquires the visible draw before its previous handle closes. A new worker takes seven bytes.
With the meter unreadable, the cancelled worker cannot deliver, grow or share. Duplicate
releases of the old handles leave all 47 bytes charged through critical pressure. A request
one byte above the remaining capacity fails. Releasing the new worker, original draw and
current frame leaves 40, 32 and zero bytes in turn.

## Close during an upload

A terminal `BufferViewer.close()` may interrupt the loader after admission. Keep all other
session calls serialized. Close drops the slots immediately. The in-flight open keeps its
peak charged until the loader returns. Under the same lock that returns those bytes, open
checks for closure and rejects a late success. No pixels become visible. The standalone
test closes from another thread with 36 opening bytes and seven worker bytes reserved.
The total falls from 43 to seven when open returns and to zero when the worker finishes.

Two joint cases interrupt an idle or covered upload with three older charges still present.
The live draw owns eight bytes. The worker and retiring draw still owe refunds of seven
and 32 bytes. The upload takes the last 36 bytes before closing. A failed terminal meter
read leaves all 83 charged. The live draw passes to another handle without a second charge.
The cancelled upload is refunded first. Its 36 bytes fund a fresh 32-byte draw and four
bytes of scratch. Returning the worker and retiring draw leaves 76 then 44. Duplicate
callbacks with an unreadable meter leave both draws intact. Releasing the scratch and
each draw leaves 40, 32 and zero. The draws represent budget ownership only. Actual
renderer teardown and visible output still require device and SHOT checks.

## Meter failure at retention

After the loader returns success, the buffer viewer checks the full peak once more before
publishing pixels. To reproduce, run `ObjectPairTest` above. With 109,999,948 shared bytes,
eight live upper bytes and seven worker bytes, the lower slot can reserve exactly 32 + 4.
Make the shared reading unavailable or raise it by one byte during loading. Previously the
viewer accepted the lower pixels. It now rejects the open, consumes the quote and returns
only the 36 opening bytes. The upper pixels and worker reservation stay intact until their
owners finish. An enclosing pair still falls back to both stills after a failed open.

Two joint cases interrupt the platform meter during the 36-to-32-byte transfer at rest
and behind a wipe. The decoder reports success while the shared reading remains unavailable.
The viewer exposes no pixels. The eight-byte draw, seven-byte worker and retiring 32-byte
draw keep their charges. The failed transfer still costs 36 bytes through a failed refund.
Even a late one-byte result is denied. Returning the 36 bytes funds a fresh upload and
four bytes of scratch. The same refund sequence as the close cases reaches zero.
The host must reject a failed platform retention even if the meter recovers immediately.
Return false from the loader on that failure. A valid shared reading alone cannot prove
ownership of a platform reservation.

A terminal close can arrive inside the shared-byte callback. Recheck closure after that
read before granting scratch, allocating the next array or calling the loader. The standalone
test closes at scratch admission and at each of the three open readings. It checks the exact
allocation and load order and verifies that closing returns every opening byte.

Two more cases restore the meter before the loader returns. The host returns the failed
retention result, so neither the idle nor the covered preload publishes pixels. The failed
refund keeps all 83 bytes charged. Retrying just that refund leaves 47. A rival takes four,
leaving room for the 32-byte draw but no staging. The refused session stays on stills after
the rival releases. A fresh session can then load. The original eight-byte draw survives
the handoff. The platform charge above baseline follows 83 → 47 → 51 → 47 → 79 → 83 →
76 → 44 → 40 → 32 → 0. The counters model synthetic reservations only.

## Terminal close during a frame or tap

A final meter read can close the entire pair and then throw while the lower slot is
opening. The upper slot was already visible to the viewer. Recheck closure before
returning either frame. This also protects the first tap, which may refresh the frames
before trying a hit. If the hit itself closes the pair, discard any hotspot it returns.
The three standalone cases expect no frame or submission after terminal close.
Ordinary meter loss on an open pair still allows the player to use both stills.

Six more cases interrupt admission. A host can close the pair from a successful
measurement, an accepted or refused quote, a successful open or a Mid release.
Stop before calling the retired viewer again. A buffer layout that closes the viewer
cannot issue a quote. If a different thread closes the viewer during staging approval,
the loader never starts. The opening reservation returns 36 bytes while the worker
keeps its seven until it finishes.

A trim can retire the viewer while leaving the question open. Four cases repeat the
measurement, open, quote and Mid release interruptions with `useStills()`. Even a valid
meter reading or successful open must stop admission. The host receives one close and
no further calls. The player still sees both stills and can pick the lower one. Closing
the session afterward returns no more frames and leaves the release count unchanged.

In `ObjectPairTest`, close the buffer viewer during the first shared-byte reading,
either layout or the reading after a quote. A closed viewer can still report valid usage
for refund accounting. The pair checks `Viewer.retired` to avoid pricing the peer,
opening a dead slot or retrying after a worker finishes. The host closes once before
the stills appear, even if the upper slot was already live. The worker's seven
bytes remain charged until it finishes. The lower still stays pickable. A new
session can open both slots.

Two joint cases cover idle and covered uploads. The loader retains 32 of 36 bytes.
The last meter read closes the viewer, a rival takes the four staging bytes and the
read throws. No pixels appear. A failed terminal refund leaves 83 bytes charged.
The retry returns only 32, leaving 51. With the rival still present a new 36-byte
upload must wait. Returning its four bytes leaves 47, so a fresh upload can fit.
Old callbacks must spare both live draws. Final releases return to baseline.

The platform replay also retries the terminal refund after releasing the retiring draw
first. The 32-byte interrupted upload stays charged through a second failed refund.
At rest and behind a wipe, a late duplicate cannot release the new visible draw or the
rival's four bytes of staging.

## A tap while the renderer retires

A live frame may lose its pixels between display and a tap. If the viewer has retired,
discard that tap before hit testing. If it retires inside the hit callback, discard the
returned hotspot. A trim inside the status read also invalidates the live frame.
An exception or memory error reading live status takes the same fallback. An unrelated
assertion still propagates. No tap redirects to an unseen still. Once the player sees
the fallback, the lower still answers normally. A visible Mid still needs no live pixels.

Two standalone cases keep seven scratch bytes charged through this transition. The joint
test also fails the worker's platform refund after scratch returns. With 50 bytes of room,
the eight-byte draw and seven-byte worker leave only 35 bytes. The 36-byte preload stays
on stills while the lower still remains pickable. After the worker refund, a fresh preload
fits. A duplicate callback leaves the replacement worker and both draws intact.
Final releases return to baseline.

For the 223-case joint replay (136 H and 87 K), set LIB as above and run in Bash
from the H checkout.
Set K_ROOT to a checkout of book2/work-k at `d75041b3ab81053e1c4c683bdcfeca211927b2eb`
and BASE to the Book 1 checkout at `5318a2bce38e7d2a08aaed51390d89613e977155`.
Both are read-only inputs. Use the same tier fixture as K's visible.sh.

```bash
set -eu
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
p=proposals/book2/H
k="$K_ROOT/proposals/book2/K/P47.05"
texture="$BASE/render/scene3d/src/main/kotlin/studio/render/scene3d/filament/TextureChoice.kt"
printf '%s  %s\n' d18f4b46280b971ded1c9cceb086d17c918a3d4ce2dbaf3be4b3d8af9516c9a3 "$texture" | sha256sum -c -
printf '%s\n' 'package studio.platform.device' \
    'public enum class DeviceTier { Lite, Floor, Mid, Reference }' > "$out/DeviceTier.kt"
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
java -XX:TieredStopAtLevel=1 -XX:ActiveProcessorCount=2 -cp "$LIB/*" \
    org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -Werror -jvm-target 17 \
    -classpath "$cp" -d "$out/classes" "$out/DeviceTier.kt" "$texture" \
    "$k"/platform/src "$k"/harness/{PairAllocation,PairPressure,ClosingViewer,ClosingPreload,PreloadRefund,VisiblePin}Test.kt \
    "$p"/P37.{04,17}/src "$p"/P37.17/checks "$p"/P37.16/src/main \
    "$p"/P37.13/src/main/kotlin/studio/render/scene3d/api/ViewPose.kt "$p"/P37.14/{src,k34}
java -cp "$out/classes:$cp" org.junit.runner.JUnitCore \
    studio.apps.evidence.{ObjectPair,ReferenceClose}Test studio.platform.MemoryBudgetTest \
    studio.render.scene3d.{ObjectStates,StatePreload,PreloadPressure}Test \
    PairAllocationTest PairPressureTest ClosingViewerTest ClosingPreloadTest PreloadRefundTest VisiblePinTest
```
